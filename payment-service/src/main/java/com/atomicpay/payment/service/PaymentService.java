package com.atomicpay.payment.service;

import com.atomicpay.common.exception.ResourceNotFoundException;
import com.atomicpay.common.util.UlidGenerator;
import com.atomicpay.payment.dto.CreatePaymentRequest;
import com.atomicpay.payment.dto.PaymentResponse;
import com.atomicpay.payment.entity.PaymentOrder;
import com.atomicpay.payment.kafka.event.PaymentCreatedApplicationEvent;
import com.atomicpay.payment.kafka.event.PaymentCreatedEvent;
import com.atomicpay.payment.repository.PaymentOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentOrderRepository paymentOrderRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public PaymentResponse create(CreatePaymentRequest request, String merchantId,
                                  String idempotencyKey) {
        // Idempotency check: if same key was used before, return the existing order
        if (idempotencyKey != null) {
            paymentOrderRepository
                    .findAll()
                    .stream()
                    .filter(p -> idempotencyKey.equals(p.getIdempotencyKey()))
                    .findFirst()
                    .ifPresent(existing -> {
                        throw new IdempotentResponseException(PaymentResponse.from(existing));
                    });
        }

        PaymentOrder order = PaymentOrder.builder()
                .id(UlidGenerator.forPayment())
                .merchantId(merchantId)
                .amount(request.amount())
                .currency(request.currency().toUpperCase())
                .description(request.description())
                .customerEmail(request.customer() != null ? request.customer().email() : null)
                .customerPhone(request.customer() != null ? request.customer().phone() : null)
                .customerName(request.customer() != null ? request.customer().name() : null)
                .metadata(request.metadata())
                .idempotencyKey(idempotencyKey)
                .build();

        paymentOrderRepository.save(order);
        log.info("Payment order created id={} merchantId={}", order.getId(), merchantId);

        // Publish event AFTER the DB row is committed so the consumer always
        // finds the row when it processes the message.
        publishCreatedEvent(order);

        return PaymentResponse.from(order);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getById(String paymentId, String merchantId) {
        PaymentOrder order = paymentOrderRepository
                .findByIdAndMerchantId(paymentId, merchantId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));
        return PaymentResponse.from(order);
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> list(String merchantId, Pageable pageable) {
        return paymentOrderRepository
                .findByMerchantId(merchantId, pageable)
                .map(PaymentResponse::from);
    }

    private void publishCreatedEvent(PaymentOrder order) {
        PaymentCreatedEvent kafkaEvent = new PaymentCreatedEvent(
                order.getId(),
                order.getId(),
                order.getMerchantId(),
                order.getAmount(),
                order.getCurrency(),
                order.getDescription(),
                order.getCreatedAt()
        );
        // Publish a Spring application event — Kafka send fires AFTER DB tx commits
        eventPublisher.publishEvent(new PaymentCreatedApplicationEvent(this, kafkaEvent));
    }

    // ── Idempotency helper ────────────────────────────────────────────────────

    public static class IdempotentResponseException extends RuntimeException {
        private final PaymentResponse cached;

        public IdempotentResponseException(PaymentResponse cached) {
            super("Idempotent duplicate");
            this.cached = cached;
        }

        public PaymentResponse getCached() { return cached; }
    }
}
