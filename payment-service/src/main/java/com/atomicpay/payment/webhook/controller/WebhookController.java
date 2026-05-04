package com.atomicpay.payment.webhook.controller;

import com.atomicpay.payment.webhook.entity.WebhookSubscription;
import com.atomicpay.payment.webhook.service.WebhookService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.Instant;

@RestController
@RequestMapping("/v1/webhooks")
@RequiredArgsConstructor
public class WebhookController {

    private final WebhookService webhookService;

    record RegisterWebhookRequest(
            @NotBlank(message = "url is required")
            @Pattern(regexp = "https?://.+", message = "url must start with http:// or https://")
            String url
    ) {}

    record WebhookResponse(
            String id,
            String merchantId,
            String url,
            String secretToken,
            boolean active,
            Instant createdAt,
            Instant updatedAt
    ) {
        static WebhookResponse from(WebhookSubscription s) {
            return new WebhookResponse(
                    s.getId(), s.getMerchantId(), s.getUrl(),
                    s.getSecretToken(), s.isActive(), s.getCreatedAt(), s.getUpdatedAt());
        }
    }

    @PostMapping
    public ResponseEntity<WebhookResponse> register(
            @Valid @RequestBody RegisterWebhookRequest request,
            Principal principal) {
        String merchantId = extractMerchantId(principal);
        WebhookSubscription subscription = webhookService.register(merchantId, request.url());
        return ResponseEntity.status(HttpStatus.CREATED).body(WebhookResponse.from(subscription));
    }

    @PutMapping
    public ResponseEntity<WebhookResponse> update(
            @Valid @RequestBody RegisterWebhookRequest request,
            Principal principal) {
        String merchantId = extractMerchantId(principal);
        WebhookSubscription subscription = webhookService.update(merchantId, request.url());
        return ResponseEntity.ok(WebhookResponse.from(subscription));
    }

    @GetMapping
    public ResponseEntity<WebhookResponse> get(Principal principal) {
        String merchantId = extractMerchantId(principal);
        return ResponseEntity.ok(WebhookResponse.from(webhookService.get(merchantId)));
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(Principal principal) {
        String merchantId = extractMerchantId(principal);
        webhookService.delete(merchantId);
        return ResponseEntity.noContent().build();
    }

    private String extractMerchantId(Principal principal) {
        if (principal instanceof UsernamePasswordAuthenticationToken auth) {
            return (String) auth.getCredentials();
        }
        throw new IllegalStateException("Could not extract merchant context from token");
    }
}
