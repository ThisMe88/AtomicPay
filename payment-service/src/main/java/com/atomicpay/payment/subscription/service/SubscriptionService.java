package com.atomicpay.payment.subscription.service;

import com.atomicpay.common.exception.ConflictException;
import com.atomicpay.common.exception.ResourceNotFoundException;
import com.atomicpay.common.util.UlidGenerator;
import com.atomicpay.payment.subscription.dto.CreateSubscriptionRequest;
import com.atomicpay.payment.subscription.dto.SubscriptionResponse;
import com.atomicpay.payment.subscription.entity.Plan;
import com.atomicpay.payment.subscription.entity.Subscription;
import com.atomicpay.payment.subscription.repository.PlanRepository;
import com.atomicpay.payment.subscription.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private static final int MAX_DUNNING_ATTEMPTS = 3;

    private final SubscriptionRepository subscriptionRepository;
    private final PlanRepository         planRepository;

    @Transactional
    public SubscriptionResponse create(String merchantId, CreateSubscriptionRequest request,
                                       String idempotencyKey) {
        // Idempotency
        if (idempotencyKey != null) {
            subscriptionRepository.findByIdempotencyKey(idempotencyKey)
                    .ifPresent(existing -> {
                        throw new IdempotentSubscriptionException(SubscriptionResponse.from(existing));
                    });
        }

        Plan plan = planRepository.findByIdAndMerchantId(request.planId(), merchantId)
                .orElseThrow(() -> new ResourceNotFoundException("Plan", request.planId()));

        if (!plan.isActive()) {
            throw new ConflictException("Plan " + plan.getId() + " is not active");
        }

        Instant now = Instant.now();
        Instant trialEndsAt  = plan.getTrialDays() > 0
                ? now.plus(plan.getTrialDays(), ChronoUnit.DAYS) : null;

        // First billing starts after trial (or immediately if no trial)
        Instant firstBilling = trialEndsAt != null ? trialEndsAt : now;
        Instant periodEnd    = firstBilling.plus(plan.getInterval().toDays(), ChronoUnit.DAYS);

        Subscription sub = Subscription.builder()
                .id(UlidGenerator.generate())
                .merchantId(merchantId)
                .planId(plan.getId())
                .customerEmail(request.customerEmail())
                .customerName(request.customerName())
                .customerPhone(request.customerPhone())
                .status(plan.getTrialDays() > 0 ? Subscription.Status.TRIAL : Subscription.Status.ACTIVE)
                .currentPeriodStart(now)
                .currentPeriodEnd(periodEnd)
                .nextBillingDate(firstBilling)
                .trialEndsAt(trialEndsAt)
                .idempotencyKey(idempotencyKey)
                .build();

        subscriptionRepository.save(sub);
        log.info("Subscription created id={} planId={} customer={}", sub.getId(), plan.getId(), request.customerEmail());
        return SubscriptionResponse.from(sub);
    }

    @Transactional(readOnly = true)
    public SubscriptionResponse getById(String subscriptionId, String merchantId) {
        return SubscriptionResponse.from(findOrThrow(subscriptionId, merchantId));
    }

    @Transactional(readOnly = true)
    public Page<SubscriptionResponse> list(String merchantId, Pageable pageable) {
        return subscriptionRepository.findByMerchantId(merchantId, pageable)
                .map(SubscriptionResponse::from);
    }

    @Transactional
    public SubscriptionResponse cancel(String subscriptionId, String merchantId) {
        Subscription sub = findOrThrow(subscriptionId, merchantId);

        if (sub.getStatus() == Subscription.Status.CANCELLED
                || sub.getStatus() == Subscription.Status.EXPIRED) {
            throw new ConflictException("Subscription is already " + sub.getStatus());
        }

        sub.setStatus(Subscription.Status.CANCELLED);
        sub.setCancelledAt(Instant.now());
        subscriptionRepository.save(sub);
        log.info("Subscription cancelled id={}", subscriptionId);
        return SubscriptionResponse.from(sub);
    }

    private Subscription findOrThrow(String id, String merchantId) {
        return subscriptionRepository.findByIdAndMerchantId(id, merchantId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription", id));
    }

    // ── Idempotency helper ──────────────────────────────────────────────────

    public static class IdempotentSubscriptionException extends RuntimeException {
        private final SubscriptionResponse cached;
        public IdempotentSubscriptionException(SubscriptionResponse cached) {
            super("Idempotent duplicate subscription");
            this.cached = cached;
        }
        public SubscriptionResponse getCached() { return cached; }
    }
}
