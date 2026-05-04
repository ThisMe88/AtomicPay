package com.atomicpay.payment.controller;

import com.atomicpay.payment.dto.CreatePaymentRequest;
import com.atomicpay.payment.dto.PaymentResponse;
import com.atomicpay.payment.refund.dto.RefundRequest;
import com.atomicpay.payment.refund.dto.RefundResponse;
import com.atomicpay.payment.refund.service.RefundService;
import com.atomicpay.payment.refund.service.RefundService.IdempotentRefundException;
import com.atomicpay.payment.service.PaymentService;
import com.atomicpay.payment.service.PaymentService.IdempotentResponseException;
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
import java.util.List;

@RestController
@RequestMapping("/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final RefundService  refundService;

    @PostMapping
    public ResponseEntity<PaymentResponse> create(
            @Valid @RequestBody CreatePaymentRequest request,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            Principal principal) {

        String merchantId = extractMerchantId(principal);
        try {
            PaymentResponse response = paymentService.create(request, merchantId, idempotencyKey);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (IdempotentResponseException ex) {
            // Duplicate idempotency key — return 200 with the original response
            return ResponseEntity.ok(ex.getCached());
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponse> getById(@PathVariable String id, Principal principal) {
        String merchantId = extractMerchantId(principal);
        return ResponseEntity.ok(paymentService.getById(id, merchantId));
    }

    @GetMapping
    public ResponseEntity<Page<PaymentResponse>> list(
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable,
            Principal principal) {
        String merchantId = extractMerchantId(principal);
        return ResponseEntity.ok(paymentService.list(merchantId, pageable));
    }

    @PostMapping("/{id}/refund")
    public ResponseEntity<RefundResponse> refund(
            @PathVariable String id,
            @Valid @RequestBody RefundRequest request,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            Principal principal) {

        String merchantId = extractMerchantId(principal);
        try {
            RefundResponse response = refundService.refund(id, merchantId, request, idempotencyKey);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (IdempotentRefundException ex) {
            return ResponseEntity.ok(ex.getCached());
        }
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<RefundResponse> cancel(
            @PathVariable String id,
            Principal principal) {
        String merchantId = extractMerchantId(principal);
        return ResponseEntity.ok(refundService.cancel(id, merchantId));
    }

    @GetMapping("/{id}/refunds")
    public ResponseEntity<List<RefundResponse>> listRefunds(
            @PathVariable String id,
            Principal principal) {
        String merchantId = extractMerchantId(principal);
        return ResponseEntity.ok(refundService.listRefunds(id, merchantId));
    }

    /**
     * Extracts the merchantId stored as the credentials field in the JWT auth token.
     */
    private String extractMerchantId(Principal principal) {
        if (principal instanceof UsernamePasswordAuthenticationToken auth) {
            return (String) auth.getCredentials();
        }
        throw new IllegalStateException("Could not extract merchant context from token");
    }
}
