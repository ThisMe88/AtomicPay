package com.atomicpay.payment.reporting.repository;

import com.atomicpay.payment.subscription.entity.Subscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubscriptionReportingRepository extends JpaRepository<Subscription, String> {

    @Query("SELECT COUNT(s) FROM Subscription s WHERE s.merchantId = :merchantId " +
           "AND s.status = com.atomicpay.payment.subscription.entity.Subscription.Status.ACTIVE")
    long countActive(@Param("merchantId") String merchantId);

    @Query("SELECT COUNT(s) FROM Subscription s WHERE s.merchantId = :merchantId " +
           "AND s.status = com.atomicpay.payment.subscription.entity.Subscription.Status.PAST_DUE")
    long countPastDue(@Param("merchantId") String merchantId);

    @Query("SELECT COUNT(s) FROM Subscription s WHERE s.merchantId = :merchantId " +
           "AND s.status = com.atomicpay.payment.subscription.entity.Subscription.Status.CANCELLED")
    long countCancelled(@Param("merchantId") String merchantId);
}
