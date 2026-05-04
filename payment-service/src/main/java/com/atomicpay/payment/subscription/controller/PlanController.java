package com.atomicpay.payment.subscription.controller;

import com.atomicpay.payment.subscription.dto.CreatePlanRequest;
import com.atomicpay.payment.subscription.dto.PlanResponse;
import com.atomicpay.payment.subscription.service.PlanService;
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
@RequestMapping("/v1/plans")
@RequiredArgsConstructor
public class PlanController {

    private final PlanService planService;

    @PostMapping
    public ResponseEntity<PlanResponse> create(
            @Valid @RequestBody CreatePlanRequest request, Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(planService.create(extractMerchantId(principal), request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PlanResponse> getById(@PathVariable String id, Principal principal) {
        return ResponseEntity.ok(planService.getById(id, extractMerchantId(principal)));
    }

    @GetMapping
    public ResponseEntity<Page<PlanResponse>> list(
            @PageableDefault(size = 20) Pageable pageable, Principal principal) {
        return ResponseEntity.ok(planService.list(extractMerchantId(principal), pageable));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<PlanResponse> deactivate(@PathVariable String id, Principal principal) {
        return ResponseEntity.ok(planService.deactivate(id, extractMerchantId(principal)));
    }

    private String extractMerchantId(Principal principal) {
        if (principal instanceof UsernamePasswordAuthenticationToken auth) {
            return (String) auth.getCredentials();
        }
        throw new IllegalStateException("Could not extract merchant context from token");
    }
}
