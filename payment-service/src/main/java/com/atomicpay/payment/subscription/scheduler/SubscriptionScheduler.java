package com.atomicpay.payment.subscription.scheduler;

import com.atomicpay.common.util.UlidGenerator;
import com.atomicpay.payment.kafka.producer.PaymentKafkaPublisher;
import com.atomicpay.payment.subscription.entity.Invoice;
import com.atomicpay.payment.subscription.entity.Plan;
import com.atomicpay.payment.subscription.entity.Subscription;
import com.atomicpay.payment.subscription.event.SubscriptionDueEvent;
import com.atomicpay.payment.subscription.repository.InvoiceRepository;
import com.atomicpay.payment.subscription.repository.PlanRepository;
import com.atomicpay.payment.subscription.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Runs daily and publishes a subscription.due event for every subscription
 * whose next_billing_date is now or in the past.
 *
 * Each event creates (or reuses) an Invoice row so the billing consumer
 * can track attempt counts for dunning.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SubscriptionScheduler {

    private final SubscriptionRepository subscriptionRepository;
    private final PlanRepository         planRepository;
    private final InvoiceRepository      invoiceRepository;
    private final PaymentKafkaPublisher  publisher;

    /**
     * Runs every day at 00:05 UTC.
     * Cron: second minute hour day month weekday
     */
    @Scheduled(cron = "${subscription.billing.cron:0 5 0 * * *}", zone = "UTC")
    @Transactional
    public void triggerDueBilling() {
        Instant now = Instant.now();
        List<Subscription> dueSubscriptions = subscriptionRepository.findDueForBilling(now);

        log.info("SubscriptionScheduler: found {} subscriptions due for billing", dueSubscriptions.size());

        for (Subscription sub : dueSubscriptions) {
            try {
                processOneDue(sub, now);
            } catch (Exception ex) {
                log.error("Failed to enqueue billing for subscriptionId={}", sub.getId(), ex);
            }
        }
    }

    private void processOneDue(Subscription sub, Instant now) {
        Plan plan = planRepository.findById(sub.getPlanId())
                .orElseThrow(() -> new IllegalStateException("Plan not found: " + sub.getPlanId()));

        // Create an invoice for this billing cycle
        Invoice invoice = Invoice.builder()
                .id(UlidGenerator.generate())
                .subscriptionId(sub.getId())
                .merchantId(sub.getMerchantId())
                .amount(plan.getAmount())
                .currency(plan.getCurrency())
                .status(Invoice.Status.PENDING)
                .billingPeriodStart(sub.getCurrentPeriodStart())
                .billingPeriodEnd(sub.getCurrentPeriodEnd())
                .attemptCount(sub.getDunningAttempt() + 1)
                .build();

        invoiceRepository.save(invoice);

        // Publish subscription.due — billing consumer handles payment order creation
        SubscriptionDueEvent event = new SubscriptionDueEvent(
                UlidGenerator.generate(),
                sub.getId(),
                invoice.getId(),
                sub.getMerchantId(),
                sub.getPlanId(),
                plan.getAmount(),
                plan.getCurrency(),
                sub.getCustomerEmail(),
                sub.getCustomerName(),
                sub.getCustomerPhone(),
                sub.getDunningAttempt(),
                sub.getCurrentPeriodStart(),
                sub.getCurrentPeriodEnd()
        );

        publisher.publishSubscriptionDue(event);
        log.info("SubscriptionDue enqueued subscriptionId={} invoiceId={}", sub.getId(), invoice.getId());
    }
}
