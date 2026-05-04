package com.atomicpay.payment.subscription.consumer;

import com.atomicpay.common.util.UlidGenerator;
import com.atomicpay.payment.entity.PaymentOrder;
import com.atomicpay.payment.kafka.config.KafkaTopics;
import com.atomicpay.payment.kafka.event.PaymentCreatedApplicationEvent;
import com.atomicpay.payment.kafka.event.PaymentCreatedEvent;
import com.atomicpay.payment.kafka.producer.PaymentKafkaPublisher;
import com.atomicpay.payment.repository.PaymentOrderRepository;
import com.atomicpay.payment.subscription.entity.Invoice;
import com.atomicpay.payment.subscription.entity.Subscription;
import com.atomicpay.payment.subscription.event.SubscriptionChargedEvent;
import com.atomicpay.payment.subscription.event.SubscriptionDueEvent;
import com.atomicpay.payment.subscription.repository.InvoiceRepository;
import com.atomicpay.payment.subscription.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Consumes "subscription.due" events.
 *
 * For each event:
 *  1. Creates a PaymentOrder linked to the subscription + invoice
 *  2. Fires the PaymentCreatedApplicationEvent so the existing payment pipeline runs
 *  3. Advances next_billing_date on the subscription (optimistic — payment outcome
 *     is handled by SubscriptionChargedEvent consumer below)
 *
 * Dunning logic:
 *  - On PAST_DUE, the scheduler retries up to MAX_DUNNING_ATTEMPTS times.
 *  - If max retries exceeded the subscription moves to EXPIRED.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SubscriptionBillingConsumer {

    private static final int MAX_DUNNING_ATTEMPTS = 3;

    private final SubscriptionRepository subscriptionRepository;
    private final InvoiceRepository      invoiceRepository;
    private final PaymentOrderRepository paymentOrderRepository;
    private final ApplicationEventPublisher springEventPublisher;
    private final PaymentKafkaPublisher  publisher;

    @KafkaListener(
            topics           = KafkaTopics.SUBSCRIPTION_DUE,
            groupId          = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void handleSubscriptionDue(@Payload SubscriptionDueEvent event) {
        log.info("SubscriptionDue received subscriptionId={} invoiceId={}", event.subscriptionId(), event.invoiceId());

        Subscription sub = subscriptionRepository.findById(event.subscriptionId())
                .orElseThrow(() -> new IllegalStateException("Subscription not found: " + event.subscriptionId()));

        // Skip if already cancelled/expired
        if (sub.getStatus() == Subscription.Status.CANCELLED
                || sub.getStatus() == Subscription.Status.EXPIRED) {
            log.warn("Skipping billing for subscriptionId={} status={}", sub.getId(), sub.getStatus());
            return;
        }

        // Dunning guard
        if (sub.getDunningAttempt() >= MAX_DUNNING_ATTEMPTS) {
            sub.setStatus(Subscription.Status.EXPIRED);
            subscriptionRepository.save(sub);
            log.warn("Subscription expired after max dunning attempts subscriptionId={}", sub.getId());
            return;
        }

        Invoice invoice = invoiceRepository.findById(event.invoiceId())
                .orElseThrow(() -> new IllegalStateException("Invoice not found: " + event.invoiceId()));

        // Create a payment order for this billing cycle
        String paymentId = UlidGenerator.forPayment();
        PaymentOrder order = PaymentOrder.builder()
                .id(paymentId)
                .merchantId(event.merchantId())
                .amount(event.amount())
                .currency(event.currency())
                .status(PaymentOrder.Status.PENDING)
                .description("Subscription billing — " + event.subscriptionId())
                .customerEmail(event.customerEmail())
                .customerName(event.customerName())
                .customerPhone(event.customerPhone())
                .subscriptionId(event.subscriptionId())
                .invoiceId(event.invoiceId())
                .build();

        paymentOrderRepository.save(order);

        // Link payment order back to invoice
        invoice.setPaymentOrderId(paymentId);
        invoice.setAttemptCount(event.dunningAttempt() + 1);
        invoiceRepository.save(invoice);

        // Advance next billing date optimistically
        long intervalDays = computeIntervalDays(sub, event);
        Instant newPeriodStart = sub.getCurrentPeriodEnd();
        Instant newPeriodEnd   = newPeriodStart.plus(intervalDays, ChronoUnit.DAYS);
        sub.setCurrentPeriodStart(newPeriodStart);
        sub.setCurrentPeriodEnd(newPeriodEnd);
        sub.setNextBillingDate(newPeriodEnd);
        sub.setStatus(Subscription.Status.ACTIVE);
        sub.setDunningAttempt(0);
        subscriptionRepository.save(sub);

        // Fire through the existing payment pipeline (PaymentEventConsumer processes it)
        PaymentCreatedEvent kafkaEvent = new PaymentCreatedEvent(
                paymentId, paymentId,
                event.merchantId(), event.amount(), event.currency(),
                "Subscription billing",
                order.getCreatedAt()
        );
        springEventPublisher.publishEvent(new PaymentCreatedApplicationEvent(this, kafkaEvent));

        log.info("Subscription billing order created paymentId={} subscriptionId={}",
                paymentId, event.subscriptionId());
    }

    /**
     * Consumes "subscription.charged" events.
     * Updates subscription status based on payment outcome.
     * Implements dunning: on failure, keeps PAST_DUE and increments dunning_attempt.
     */
    @KafkaListener(
            topics           = KafkaTopics.SUBSCRIPTION_CHARGED,
            groupId          = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void handleSubscriptionCharged(@Payload SubscriptionChargedEvent event) {
        log.info("SubscriptionCharged received subscriptionId={} status={}", event.subscriptionId(), event.status());

        Subscription sub = subscriptionRepository.findById(event.subscriptionId()).orElse(null);
        Invoice invoice   = invoiceRepository.findById(event.invoiceId()).orElse(null);

        if (sub == null || invoice == null) return;

        if ("PAID".equals(event.status())) {
            invoice.setStatus(Invoice.Status.PAID);
            sub.setStatus(Subscription.Status.ACTIVE);
            sub.setDunningAttempt(0);
        } else {
            invoice.setStatus(Invoice.Status.FAILED);
            sub.setDunningAttempt(sub.getDunningAttempt() + 1);
            if (sub.getDunningAttempt() >= MAX_DUNNING_ATTEMPTS) {
                sub.setStatus(Subscription.Status.EXPIRED);
                log.warn("Subscription expired after dunning subscriptionId={}", sub.getId());
            } else {
                sub.setStatus(Subscription.Status.PAST_DUE);
                // Retry in 3 days
                sub.setNextBillingDate(Instant.now().plus(3, ChronoUnit.DAYS));
                log.info("Subscription PAST_DUE attempt={} retry in 3d subscriptionId={}",
                        sub.getDunningAttempt(), sub.getId());
            }
        }

        invoiceRepository.save(invoice);
        subscriptionRepository.save(sub);
    }

    private long computeIntervalDays(Subscription sub, SubscriptionDueEvent event) {
        // Approximate from period length; falls back to 30 for monthly
        long days = ChronoUnit.DAYS.between(sub.getCurrentPeriodStart(), sub.getCurrentPeriodEnd());
        return days > 0 ? days : 30;
    }
}
