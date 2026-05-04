package com.atomicpay.payment.webhook.repository;

import com.atomicpay.payment.webhook.entity.WebhookSubscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WebhookSubscriptionRepository extends JpaRepository<WebhookSubscription, String> {

    Optional<WebhookSubscription> findByMerchantId(String merchantId);

    boolean existsByMerchantId(String merchantId);
}
