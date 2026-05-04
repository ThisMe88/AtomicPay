package com.atomicpay.payment.subscription.repository;

import com.atomicpay.payment.subscription.entity.Subscription;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SubscriptionRepository extends JpaRepository<Subscription, String> {

    Page<Subscription> findByMerchantId(String merchantId, Pageable pageable);

    Optional<Subscription> findByIdAndMerchantId(String id, String merchantId);

    Optional<Subscription> findByIdempotencyKey(String idempotencyKey);

    /**
     * Finds all ACTIVE or PAST_DUE subscriptions whose next billing date is on or before now.
     * Used by the daily scheduler to produce subscription.due events.
     */
    @Query("SELECT s FROM Subscription s WHERE s.nextBillingDate <= :now " +
           "AND s.status IN (com.atomicpay.payment.subscription.entity.Subscription.Status.ACTIVE, " +
           "com.atomicpay.payment.subscription.entity.Subscription.Status.PAST_DUE)")
    List<Subscription> findDueForBilling(@Param("now") Instant now);
}
