package com.atomicpay.payment.webhook.service;

import com.atomicpay.common.exception.ConflictException;
import com.atomicpay.common.exception.ResourceNotFoundException;
import com.atomicpay.common.util.UlidGenerator;
import com.atomicpay.payment.webhook.entity.WebhookSubscription;
import com.atomicpay.payment.webhook.repository.WebhookSubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;

@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookService {

    private final WebhookSubscriptionRepository subscriptionRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public WebhookSubscription register(String merchantId, String url) {
        if (subscriptionRepository.existsByMerchantId(merchantId)) {
            throw new ConflictException("Webhook subscription already exists for this merchant. Use PUT to update.");
        }

        String secretToken = generateSecret();
        WebhookSubscription subscription = WebhookSubscription.builder()
                .id(UlidGenerator.generate())
                .merchantId(merchantId)
                .url(url)
                .secretToken(secretToken)
                .active(true)
                .build();

        WebhookSubscription saved = subscriptionRepository.save(subscription);
        log.info("Webhook registered merchantId={} url={}", merchantId, url);
        return saved;
    }

    @Transactional
    public WebhookSubscription update(String merchantId, String url) {
        WebhookSubscription subscription = getSubscription(merchantId);
        subscription.setUrl(url);
        subscription.setSecretToken(generateSecret());
        log.info("Webhook updated merchantId={} url={}", merchantId, url);
        return subscriptionRepository.save(subscription);
    }

    @Transactional(readOnly = true)
    public WebhookSubscription get(String merchantId) {
        return getSubscription(merchantId);
    }

    @Transactional
    public void delete(String merchantId) {
        WebhookSubscription subscription = getSubscription(merchantId);
        subscriptionRepository.delete(subscription);
        log.info("Webhook deleted merchantId={}", merchantId);
    }

    private WebhookSubscription getSubscription(String merchantId) {
        return subscriptionRepository.findByMerchantId(merchantId)
                .orElseThrow(() -> new ResourceNotFoundException("WebhookSubscription", merchantId));
    }

    private String generateSecret() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
