package com.atomicpay.payment.refund.service;

import com.atomicpay.common.exception.ConflictException;
import com.atomicpay.common.exception.ResourceNotFoundException;
import com.atomicpay.common.util.UlidGenerator;
import com.atomicpay.payment.entity.PaymentOrder;
import com.atomicpay.payment.kafka.producer.PaymentKafkaPublisher;
import com.atomicpay.payment.refund.dto.RefundRequest;
import com.atomicpay.payment.refund.dto.RefundResponse;
import com.atomicpay.payment.refund.entity.Refund;
import com.atomicpay.payment.refund.event.RefundRequestedEvent;
import com.atomicpay.payment.refund.repository.RefundRepository;
import com.atomicpay.payment.repository.PaymentOrderRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefundService {

    private final PaymentOrderRepository paymentOrderRepository;
    private final RefundRepository       refundRepository;
    private final PaymentKafkaPublisher  publisher;
    private final EntityManager          entityManager;

    /**
     * Initiates a refund for a CAPTURED payment.
     *
     * Guards:
     *  - Payment must be CAPTURED (or already partially REFUNDED)
     *  - refund amount must not exceed (original amount - already refunded)
     *  - Idempotency key deduplication
     *
     * Uses SELECT FOR UPDATE (pessimistic lock) on payment_orders to prevent
     * two concurrent refund requests from both passing the over-refund check.
     */
    @Transactional
    public RefundResponse refund(String paymentId, String merchantId,
                                 RefundRequest request, String idempotencyKey) {

        // Idempotency: return existing refund if same key was used before
        if (idempotencyKey != null) {
            refundRepository.findByIdempotencyKey(idempotencyKey)
                    .ifPresent(existing -> {
                        throw new IdempotentRefundException(RefundResponse.from(existing));
                    });
        }

        // Pessimistic lock — prevents concurrent over-refund race condition
        PaymentOrder order = entityManager.find(
                PaymentOrder.class, paymentId, LockModeType.PESSIMISTIC_WRITE);

        if (order == null || !order.getMerchantId().equals(merchantId)) {
            throw new ResourceNotFoundException("Payment", paymentId);
        }

        validateRefundEligibility(order, request.amount());

        Refund refund = Refund.builder()
                .id(UlidGenerator.generate())
                .paymentOrderId(paymentId)
                .merchantId(merchantId)
                .amount(request.amount())
                .reason(request.reason())
                .idempotencyKey(idempotencyKey)
                .status(Refund.Status.PENDING)
                .build();

        refundRepository.save(refund);
        log.info("Refund created refundId={} paymentId={} amount={}", refund.getId(), paymentId, request.amount());

        // Publish after DB commit via AFTER_COMMIT listener
        RefundRequestedEvent event = new RefundRequestedEvent(
                UlidGenerator.generate(),
                refund.getId(),
                paymentId,
                merchantId,
                request.amount(),
                order.getCurrency(),
                request.reason(),
                refund.getRequestedAt()
        );
        publisher.publishRefundRequested(event);

        return RefundResponse.from(refund);
    }

    /**
     * Cancels a PENDING payment before it is processed by the acquirer.
     * If the payment is already PROCESSING or beyond, cancellation is rejected.
     */
    @Transactional
    public RefundResponse cancel(String paymentId, String merchantId) {
        PaymentOrder order = entityManager.find(
                PaymentOrder.class, paymentId, LockModeType.PESSIMISTIC_WRITE);

        if (order == null || !order.getMerchantId().equals(merchantId)) {
            throw new ResourceNotFoundException("Payment", paymentId);
        }

        if (order.getStatus() != PaymentOrder.Status.PENDING) {
            throw new ConflictException(
                    "Payment cannot be cancelled in status: " + order.getStatus() +
                    ". Only PENDING payments can be cancelled.");
        }

        order.setStatus(PaymentOrder.Status.CANCELLED);
        order.setCancelledAt(Instant.now());
        paymentOrderRepository.save(order);

        log.info("Payment cancelled paymentId={} merchantId={}", paymentId, merchantId);

        // Return a synthetic RefundResponse to represent the cancellation
        Refund cancellationRecord = Refund.builder()
                .id(UlidGenerator.generate())
                .paymentOrderId(paymentId)
                .merchantId(merchantId)
                .amount(0L)
                .reason("CANCELLED_BY_MERCHANT")
                .status(Refund.Status.SUCCEEDED)
                .processedAt(Instant.now())
                .build();
        refundRepository.save(cancellationRecord);

        return RefundResponse.from(cancellationRecord);
    }

    @Transactional(readOnly = true)
    public List<RefundResponse> listRefunds(String paymentId, String merchantId) {
        paymentOrderRepository.findByIdAndMerchantId(paymentId, merchantId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));
        return refundRepository.findByPaymentOrderIdOrderByRequestedAtDesc(paymentId)
                .stream().map(RefundResponse::from).toList();
    }

    private void validateRefundEligibility(PaymentOrder order, Long refundAmount) {
        if (order.getStatus() != PaymentOrder.Status.CAPTURED
                && order.getStatus() != PaymentOrder.Status.REFUNDED) {
            throw new ConflictException(
                    "Refunds are only allowed for CAPTURED payments. Current status: " + order.getStatus());
        }

        long available = order.getAmount() - order.getAmountRefunded();
        if (refundAmount > available) {
            throw new ConflictException(
                    "Refund amount " + refundAmount + " exceeds refundable balance " + available);
        }
    }

    // ── Idempotency helper ───────────────────────────────────────────────────

    public static class IdempotentRefundException extends RuntimeException {
        private final RefundResponse cached;

        public IdempotentRefundException(RefundResponse cached) {
            super("Idempotent duplicate refund");
            this.cached = cached;
        }

        public RefundResponse getCached() { return cached; }
    }
}
