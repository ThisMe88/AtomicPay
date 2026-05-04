package com.atomicpay.payment.refund.consumer;

import com.atomicpay.common.util.UlidGenerator;
import com.atomicpay.payment.acquirer.AcquirerResponse;
import com.atomicpay.payment.acquirer.MockAcquirerService;
import com.atomicpay.payment.entity.PaymentOrder;
import com.atomicpay.payment.kafka.config.KafkaTopics;
import com.atomicpay.payment.kafka.producer.PaymentKafkaPublisher;
import com.atomicpay.payment.refund.entity.Refund;
import com.atomicpay.payment.refund.event.RefundProcessedEvent;
import com.atomicpay.payment.refund.event.RefundRequestedEvent;
import com.atomicpay.payment.refund.repository.RefundRepository;
import com.atomicpay.payment.repository.PaymentOrderRepository;
import com.atomicpay.payment.webhook.event.WebhookDeliveryRequestedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class RefundEventConsumer {

    private final RefundRepository       refundRepository;
    private final PaymentOrderRepository paymentOrderRepository;
    private final MockAcquirerService    acquirerService;
    private final PaymentKafkaPublisher  publisher;

    /**
     * Consumes "refund.requested" events.
     *
     * Exactly-once guarantee: checks if refund status is still PENDING before
     * processing — duplicate deliveries are safely ignored.
     *
     * Flow:
     *  1. Load refund, skip if already past PENDING (duplicate delivery)
     *  2. Mark PROCESSING
     *  3. Call mock acquirer
     *  4. Update refund + payment_order.amount_refunded atomically
     *  5. Set payment status to REFUNDED if fully refunded
     *  6. Publish refund.processed
     *  7. Enqueue webhook dispatch
     */
    @KafkaListener(
            topics           = KafkaTopics.REFUND_REQUESTED,
            groupId          = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void handleRefundRequested(@Payload RefundRequestedEvent event) {
        log.info("Received RefundRequestedEvent refundId={} paymentId={}",
                event.refundId(), event.paymentOrderId());

        Refund refund = refundRepository.findById(event.refundId())
                .orElseThrow(() -> new IllegalStateException("Refund not found: " + event.refundId()));

        // Idempotency: skip if already processed
        if (refund.getStatus() != Refund.Status.PENDING) {
            log.warn("Duplicate RefundRequestedEvent refundId={} status={} — skipping",
                    event.refundId(), refund.getStatus());
            return;
        }

        // Mark PROCESSING
        refund.setStatus(Refund.Status.PROCESSING);
        refundRepository.save(refund);

        // Call mock acquirer
        AcquirerResponse acquirerResponse = acquirerService.processRefund(
                refund.getId(), refund.getAmount(), event.currency());

        Instant now = Instant.now();
        if (acquirerResponse.approved()) {
            refund.setStatus(Refund.Status.SUCCEEDED);
            refund.setExternalReference(acquirerResponse.referenceId());
        } else {
            refund.setStatus(Refund.Status.FAILED);
            refund.setFailureReason(acquirerResponse.failureReason());
        }
        refund.setProcessedAt(now);
        refundRepository.save(refund);

        // Update payment order's amount_refunded and status
        if (acquirerResponse.approved()) {
            PaymentOrder order = paymentOrderRepository.findById(event.paymentOrderId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Payment not found: " + event.paymentOrderId()));

            long newAmountRefunded = order.getAmountRefunded() + refund.getAmount();
            order.setAmountRefunded(newAmountRefunded);

            if (newAmountRefunded >= order.getAmount()) {
                order.setStatus(PaymentOrder.Status.REFUNDED);
            }
            paymentOrderRepository.save(order);
        }

        log.info("Refund {} processed — status={}", refund.getId(), refund.getStatus());

        // Publish refund.processed
        RefundProcessedEvent processedEvent = new RefundProcessedEvent(
                UlidGenerator.generate(),
                refund.getId(),
                event.paymentOrderId(),
                event.merchantId(),
                refund.getAmount(),
                refund.getStatus().name(),
                refund.getExternalReference(),
                refund.getFailureReason(),
                now
        );
        publisher.publishRefundProcessed(processedEvent);
    }

    /**
     * Consumes "refund.processed" events and enqueues webhook delivery.
     */
    @KafkaListener(
            topics           = KafkaTopics.REFUND_PROCESSED,
            groupId          = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void handleRefundProcessed(@Payload RefundProcessedEvent event) {
        log.info("RefundProcessed received — refundId={} status={}", event.refundId(), event.status());

        WebhookDeliveryRequestedEvent webhookEvent = new WebhookDeliveryRequestedEvent(
                UlidGenerator.generate(),
                event.paymentOrderId(),
                event.merchantId(),
                "REFUND_" + event.status(),
                event.externalReference(),
                event.failureReason(),
                event.processedAt()
        );
        publisher.publishWebhookDeliveryRequested(webhookEvent);
        log.info("Webhook dispatch enqueued for refundId={}", event.refundId());
    }
}
