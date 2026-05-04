package com.atomicpay.payment.subscription.service;

import com.atomicpay.common.exception.ResourceNotFoundException;
import com.atomicpay.common.util.UlidGenerator;
import com.atomicpay.payment.subscription.dto.CreatePlanRequest;
import com.atomicpay.payment.subscription.dto.PlanResponse;
import com.atomicpay.payment.subscription.entity.Plan;
import com.atomicpay.payment.subscription.repository.PlanRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlanService {

    private final PlanRepository planRepository;

    @Transactional
    public PlanResponse create(String merchantId, CreatePlanRequest request) {
        Plan plan = Plan.builder()
                .id(UlidGenerator.generate())
                .merchantId(merchantId)
                .name(request.name())
                .description(request.description())
                .amount(request.amount())
                .currency(request.currency().toUpperCase())
                .interval(request.interval())
                .trialDays(request.trialDays())
                .build();

        planRepository.save(plan);
        log.info("Plan created id={} merchantId={}", plan.getId(), merchantId);
        return PlanResponse.from(plan);
    }

    @Transactional(readOnly = true)
    public PlanResponse getById(String planId, String merchantId) {
        return PlanResponse.from(findOrThrow(planId, merchantId));
    }

    @Transactional(readOnly = true)
    public Page<PlanResponse> list(String merchantId, Pageable pageable) {
        return planRepository.findByMerchantIdAndActive(merchantId, true, pageable)
                .map(PlanResponse::from);
    }

    @Transactional
    public PlanResponse deactivate(String planId, String merchantId) {
        Plan plan = findOrThrow(planId, merchantId);
        plan.setActive(false);
        planRepository.save(plan);
        log.info("Plan deactivated id={}", planId);
        return PlanResponse.from(plan);
    }

    private Plan findOrThrow(String planId, String merchantId) {
        return planRepository.findByIdAndMerchantId(planId, merchantId)
                .orElseThrow(() -> new ResourceNotFoundException("Plan", planId));
    }
}
