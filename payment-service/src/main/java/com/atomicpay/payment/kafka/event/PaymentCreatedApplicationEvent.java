package com.atomicpay.payment.kafka.event;

import org.springframework.context.ApplicationEvent;

/**
 * Spring ApplicationEvent wrapper for PaymentCreatedEvent.
 * Published inside the DB transaction, but Kafka publish fires
 * only AFTER_COMMIT via @TransactionalEventListener.
 */
public class PaymentCreatedApplicationEvent extends ApplicationEvent {

    private final PaymentCreatedEvent kafkaEvent;

    public PaymentCreatedApplicationEvent(Object source, PaymentCreatedEvent kafkaEvent) {
        super(source);
        this.kafkaEvent = kafkaEvent;
    }

    public PaymentCreatedEvent getKafkaEvent() {
        return kafkaEvent;
    }
}
