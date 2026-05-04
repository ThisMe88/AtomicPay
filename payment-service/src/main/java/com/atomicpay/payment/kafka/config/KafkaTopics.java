package com.atomicpay.payment.kafka.config;

public final class KafkaTopics {

    private KafkaTopics() {}

    public static final String PAYMENT_CREATED    = "payment.created";
    public static final String PAYMENT_PROCESSED  = "payment.processed";
    public static final String PAYMENT_DLQ        = "payment.dlq";
    public static final String WEBHOOK_DISPATCH   = "webhook.dispatch";
    public static final String REFUND_REQUESTED      = "refund.requested";
    public static final String REFUND_PROCESSED      = "refund.processed";
    public static final String SUBSCRIPTION_DUE      = "subscription.due";
    public static final String SUBSCRIPTION_CHARGED  = "subscription.charged";
}
