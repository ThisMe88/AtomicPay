package com.atomicpay.payment.kafka.consumer;

import com.atomicpay.payment.acquirer.AcquirerResponse;
import com.atomicpay.payment.acquirer.MockAcquirerService;
import com.atomicpay.payment.entity.PaymentOrder;
import com.atomicpay.payment.kafka.config.KafkaTopics;
import com.atomicpay.payment.kafka.event.PaymentCreatedEvent;
import com.atomicpay.payment.kafka.event.PaymentProcessedEvent;
import com.atomicpay.payment.kafka.producer.PaymentKafkaPublisher;
import com.atomicpay.payment.repository.PaymentEventRepository;
import com.atomicpay.payment.repository.PaymentOrderRepository;
import com.atomicpay.payment.subscription.entity.Invoice;
import com.atomicpay.payment.subscription.event.SubscriptionChargedEvent;
import com.atomicpay.payment.subscription.repository.InvoiceRepository;
import com.atomicpay.payment.webhook.event.WebhookDeliveryRequestedEvent;
import com.atomicpay.common.util.UlidGenerator;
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
public class PaymentEventConsumer {

    private final PaymentOrderRepository  paymentOrderRepository;
    private final PaymentEventRepository  paymentEventRepository;
    private final MockAcquirerService     acquirerService;
    private final PaymentKafkaPublisher   publisher;
    private final InvoiceRepository       invoiceRepository;

    /**
     * Consumes "payment.created" events and drives the payment through the acquirer.
     *
     * Exactly-once guarantee:
     *   1. INSERT INTO payment_events ON CONFLICT DO NOTHING — returns 0 on duplicate.
     *   2. If 0 rows inserted → already processed → skip.
     *   3. All DB updates + Kafka publish happen inside a single @Transactional boundary.
     *
     * isolation.level=read_committed on the consumer means we only see
     * messages committed by the transactional producer.
     */
    @KafkaListener(
            topics          = KafkaTopics.PAYMENT_CREATED,
            groupId         = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void handlePaymentCreated(@Payload PaymentCreatedEvent event) {
        log.info("Received PaymentCreatedEvent paymentId={}", event.paymentId());

        // ── Idempotency guard ────────────────────────────────────────────────
        int inserted = paymentEventRepository.insertIfAbsent(
                event.eventId(), event.paymentId(), "PAYMENT_CREATED", "PROCESSING");

        if (inserted == 0) {
            log.warn("Duplicate PaymentCreatedEvent paymentId={} — skipping", event.paymentId());
            return;
        }

        // ── Fetch order ──────────────────────────────────────────────────────
        PaymentOrder order = paymentOrderRepository.findById(event.paymentId())
                .orElseThrow(() -> new IllegalStateException(
                        "Payment not found: " + event.paymentId()));

        // ── Mark as PROCESSING ───────────────────────────────────────────────
        order.setStatus(PaymentOrder.Status.PROCESSING);
        paymentOrderRepository.save(order);

        // ── Call mock acquirer (blocking, simulates network round-trip) ──────
        AcquirerResponse acquirerResponse = acquirerService.process(
                order.getId(), order.getAmount(), order.getCurrency());

        // ── Update order with acquirer result ────────────────────────────────
        Instant now = Instant.now();
        if (acquirerResponse.approved()) {
            order.setStatus(PaymentOrder.Status.CAPTURED);
            order.setExternalReference(acquirerResponse.referenceId());
        } else {
            order.setStatus(PaymentOrder.Status.FAILED);
        }
        order.setProcessedAt(now);
        paymentOrderRepository.save(order);

        log.info("Payment {} processed — status={} ref={}",
                order.getId(), order.getStatus(), order.getExternalReference());

        // ── Publish payment.processed event ──────────────────────────────────
        PaymentProcessedEvent processedEvent = new PaymentProcessedEvent(
                UlidGenerator.generate(),
                order.getId(),
                order.getMerchantId(),
                order.getStatus().name(),
                order.getExternalReference(),
                acquirerResponse.failureReason(),
                now
        );
        publisher.publishPaymentProcessed(processedEvent);

        // ── If subscription-linked, publish subscription.charged ─────────────
        if (order.getSubscriptionId() != null && order.getInvoiceId() != null) {
            SubscriptionChargedEvent chargedEvent = new SubscriptionChargedEvent(
                    UlidGenerator.generate(),
                    order.getSubscriptionId(),
                    order.getInvoiceId(),
                    order.getId(),
                    order.getMerchantId(),
                    acquirerResponse.approved() ? "PAID" : "FAILED",
                    order.getAmount(),
                    order.getCurrency(),
                    0,
                    now
            );
            publisher.publishSubscriptionCharged(chargedEvent);
        }
    }

    /**
     * Consumes "payment.processed" events and enqueues webhook delivery.
     * Publishes to webhook.dispatch so the WebhookDispatcher handles HTTP delivery
     * with its own retry/DLQ logic independently from payment processing.
     */
    @KafkaListener(
            topics          = KafkaTopics.PAYMENT_PROCESSED,
            groupId         = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void handlePaymentProcessed(@Payload PaymentProcessedEvent event) {
        log.info("PaymentProcessed received — paymentId={} status={} ref={}",
                event.paymentId(), event.status(), event.externalReference());

        WebhookDeliveryRequestedEvent webhookEvent = new WebhookDeliveryRequestedEvent(
                UlidGenerator.generate(),
                event.paymentId(),
                event.merchantId(),
                event.status(),
                event.externalReference(),
                event.failureReason(),
                event.processedAt()
        );
        publisher.publishWebhookDeliveryRequested(webhookEvent);
        log.info("Webhook dispatch enqueued for paymentId={}", event.paymentId());
    }
}
