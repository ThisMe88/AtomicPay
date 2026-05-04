package com.atomicpay.payment.webhook.dispatcher;

import com.atomicpay.common.util.UlidGenerator;
import com.atomicpay.payment.kafka.config.KafkaTopics;
import com.atomicpay.payment.webhook.entity.WebhookDeliveryLog;
import com.atomicpay.payment.webhook.entity.WebhookSubscription;
import com.atomicpay.payment.webhook.event.WebhookDeliveryRequestedEvent;
import com.atomicpay.payment.webhook.repository.WebhookDeliveryLogRepository;
import com.atomicpay.payment.webhook.repository.WebhookSubscriptionRepository;
import com.atomicpay.payment.webhook.security.HmacSigner;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class WebhookDispatcher {

    private final WebhookSubscriptionRepository subscriptionRepository;
    private final WebhookDeliveryLogRepository  deliveryLogRepository;
    private final WebClient                     webClient;
    private final ObjectMapper                  objectMapper;

    @KafkaListener(
            topics           = KafkaTopics.WEBHOOK_DISPATCH,
            groupId          = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void handleWebhookDelivery(@Payload WebhookDeliveryRequestedEvent event) {
        log.info("WebhookDispatch received paymentId={} merchantId={}", event.paymentId(), event.merchantId());

        Optional<WebhookSubscription> optSub =
                subscriptionRepository.findByMerchantId(event.merchantId());

        if (optSub.isEmpty() || !optSub.get().isActive()) {
            log.info("No active webhook for merchantId={} — skipping", event.merchantId());
            return;
        }

        WebhookSubscription subscription = optSub.get();
        String payload = buildPayload(event);
        String signature = HmacSigner.sign(subscription.getSecretToken(), payload);

        try {
            Integer httpStatus = webClient.post()
                    .uri(subscription.getUrl())
                    .header("Content-Type", "application/json")
                    .header("X-AtomicPay-Signature", signature)
                    .header("X-AtomicPay-Event", "payment." + event.status().toLowerCase())
                    .bodyValue(payload)
                    .retrieve()
                    .toBodilessEntity()
                    .timeout(Duration.ofSeconds(10))
                    .map(resp -> resp.getStatusCode().value())
                    .block();

            saveLog(subscription.getId(), event, payload, "DELIVERED", httpStatus, null);
            log.info("Webhook delivered paymentId={} url={} status={}", event.paymentId(), subscription.getUrl(), httpStatus);

        } catch (WebClientResponseException ex) {
            String error = "HTTP " + ex.getStatusCode().value() + ": " + ex.getResponseBodyAsString();
            saveLog(subscription.getId(), event, payload, "FAILED", ex.getStatusCode().value(), error);
            log.error("Webhook HTTP error paymentId={} status={}", event.paymentId(), ex.getStatusCode().value());
            // Re-throw so DefaultErrorHandler retries (3x with 2s backoff) then sends to DLQ
            throw new WebhookDeliveryException("Webhook delivery failed: " + error, ex);

        } catch (Exception ex) {
            saveLog(subscription.getId(), event, payload, "FAILED", null, ex.getMessage());
            log.error("Webhook delivery error paymentId={}", event.paymentId(), ex);
            throw new WebhookDeliveryException("Webhook delivery failed: " + ex.getMessage(), ex);
        }
    }

    private String buildPayload(WebhookDeliveryRequestedEvent event) {
        try {
            Map<String, Object> body = Map.of(
                    "eventId",           event.eventId(),
                    "paymentId",         event.paymentId(),
                    "status",            event.status(),
                    "externalReference", event.externalReference() != null ? event.externalReference() : "",
                    "failureReason",     event.failureReason() != null ? event.failureReason() : "",
                    "processedAt",       event.processedAt().toString()
            );
            return objectMapper.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize webhook payload", e);
        }
    }

    private void saveLog(String subscriptionId, WebhookDeliveryRequestedEvent event,
                         String payload, String status, Integer httpStatus, String errorMessage) {
        deliveryLogRepository.save(WebhookDeliveryLog.builder()
                .id(UlidGenerator.generate())
                .subscriptionId(subscriptionId)
                .paymentId(event.paymentId())
                .eventType("payment." + event.status().toLowerCase())
                .payload(payload)
                .status(status)
                .httpStatus(httpStatus)
                .errorMessage(errorMessage)
                .attemptAt(Instant.now())
                .build());
    }

    public static class WebhookDeliveryException extends RuntimeException {
        public WebhookDeliveryException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
