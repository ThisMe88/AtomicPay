package com.atomicpay.payment.kafka.producer;

import com.atomicpay.payment.kafka.config.KafkaTopics;
import com.atomicpay.payment.kafka.event.PaymentCreatedEvent;
import com.atomicpay.payment.kafka.event.PaymentProcessedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    /**
     * Publishes a PaymentCreatedEvent.
     * Uses paymentId as the Kafka message key so all events for the same
     * payment land on the same partition (ordering guarantee).
     */
    public void publishPaymentCreated(PaymentCreatedEvent event) {
        kafkaTemplate.executeInTransaction(ops -> {
            ops.send(KafkaTopics.PAYMENT_CREATED, event.paymentId(), event);
            log.info("Published PaymentCreatedEvent paymentId={} to topic={}",
                    event.paymentId(), KafkaTopics.PAYMENT_CREATED);
            return null;
        });
    }

    /**
     * Publishes a PaymentProcessedEvent after acquirer processing completes.
     */
    public void publishPaymentProcessed(PaymentProcessedEvent event) {
        kafkaTemplate.executeInTransaction(ops -> {
            ops.send(KafkaTopics.PAYMENT_PROCESSED, event.paymentId(), event);
            log.info("Published PaymentProcessedEvent paymentId={} status={} to topic={}",
                    event.paymentId(), event.status(), KafkaTopics.PAYMENT_PROCESSED);
            return null;
        });
    }
}
