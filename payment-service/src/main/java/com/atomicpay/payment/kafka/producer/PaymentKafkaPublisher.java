package com.atomicpay.payment.kafka.producer;

import com.atomicpay.payment.kafka.config.KafkaTopics;
import com.atomicpay.payment.kafka.event.PaymentCreatedApplicationEvent;
import com.atomicpay.payment.kafka.event.PaymentCreatedEvent;
import com.atomicpay.payment.kafka.event.PaymentProcessedEvent;
import com.atomicpay.payment.refund.event.RefundProcessedEvent;
import com.atomicpay.payment.refund.event.RefundRequestedEvent;
import com.atomicpay.payment.subscription.event.SubscriptionChargedEvent;
import com.atomicpay.payment.subscription.event.SubscriptionDueEvent;
import com.atomicpay.payment.webhook.event.WebhookDeliveryRequestedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Listens for PaymentCreatedApplicationEvent AFTER the DB transaction commits,
 * then publishes the Kafka message.
 *
 * This avoids the deadlock of calling KafkaTemplate inside a DB @Transactional.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentKafkaPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPaymentCreated(PaymentCreatedApplicationEvent appEvent) {
        PaymentCreatedEvent event = appEvent.getKafkaEvent();
        kafkaTemplate.send(KafkaTopics.PAYMENT_CREATED, event.paymentId(), event);
        log.info("Kafka: published PaymentCreatedEvent paymentId={}", event.paymentId());
    }

    public void publishPaymentProcessed(PaymentProcessedEvent event) {
        kafkaTemplate.send(KafkaTopics.PAYMENT_PROCESSED, event.paymentId(), event);
        log.info("Kafka: published PaymentProcessedEvent paymentId={} status={}",
                event.paymentId(), event.status());
    }

    public void publishWebhookDeliveryRequested(WebhookDeliveryRequestedEvent event) {
        kafkaTemplate.send(KafkaTopics.WEBHOOK_DISPATCH, event.merchantId(), event);
        log.info("Kafka: published WebhookDeliveryRequestedEvent paymentId={}", event.paymentId());
    }

    public void publishRefundRequested(RefundRequestedEvent event) {
        kafkaTemplate.send(KafkaTopics.REFUND_REQUESTED, event.paymentOrderId(), event);
        log.info("Kafka: published RefundRequestedEvent refundId={}", event.refundId());
    }

    public void publishRefundProcessed(RefundProcessedEvent event) {
        kafkaTemplate.send(KafkaTopics.REFUND_PROCESSED, event.paymentOrderId(), event);
        log.info("Kafka: published RefundProcessedEvent refundId={} status={}", event.refundId(), event.status());
    }

    public void publishSubscriptionDue(SubscriptionDueEvent event) {
        kafkaTemplate.send(KafkaTopics.SUBSCRIPTION_DUE, event.subscriptionId(), event);
        log.info("Kafka: published SubscriptionDueEvent subscriptionId={}", event.subscriptionId());
    }

    public void publishSubscriptionCharged(SubscriptionChargedEvent event) {
        kafkaTemplate.send(KafkaTopics.SUBSCRIPTION_CHARGED, event.subscriptionId(), event);
        log.info("Kafka: published SubscriptionChargedEvent subscriptionId={} status={}", event.subscriptionId(), event.status());
    }
}
