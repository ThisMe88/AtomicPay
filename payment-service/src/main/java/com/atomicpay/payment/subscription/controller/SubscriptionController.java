package com.atomicpay.payment.subscription.controller;

import com.atomicpay.payment.subscription.dto.CreateSubscriptionRequest;
import com.atomicpay.payment.subscription.dto.SubscriptionResponse;
import com.atomicpay.payment.subscription.service.SubscriptionService;
import com.atomicpay.payment.subscription.service.SubscriptionService.IdempotentSubscriptionException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/v1/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    @PostMapping
    public ResponseEntity<SubscriptionResponse> create(
            @Valid @RequestBody CreateSubscriptionRequest request,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            Principal principal) {
        try {
            SubscriptionResponse response = subscriptionService.create(
                    extractMerchantId(principal), request, idempotencyKey);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (IdempotentSubscriptionException ex) {
            return ResponseEntity.ok(ex.getCached());
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<SubscriptionResponse> getById(
            @PathVariable String id, Principal principal) {
        return ResponseEntity.ok(subscriptionService.getById(id, extractMerchantId(principal)));
    }

    @GetMapping
    public ResponseEntity<Page<SubscriptionResponse>> list(
            @PageableDefault(size = 20) Pageable pageable, Principal principal) {
        return ResponseEntity.ok(subscriptionService.list(extractMerchantId(principal), pageable));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<SubscriptionResponse> cancel(
            @PathVariable String id, Principal principal) {
        return ResponseEntity.ok(subscriptionService.cancel(id, extractMerchantId(principal)));
    }

    private String extractMerchantId(Principal principal) {
        if (principal instanceof UsernamePasswordAuthenticationToken auth) {
            return (String) auth.getCredentials();
        }
        throw new IllegalStateException("Could not extract merchant context from token");
    }
}
