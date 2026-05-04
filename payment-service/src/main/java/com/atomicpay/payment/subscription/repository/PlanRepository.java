package com.atomicpay.payment.subscription.repository;

import com.atomicpay.payment.subscription.entity.Plan;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PlanRepository extends JpaRepository<Plan, String> {

    Page<Plan> findByMerchantIdAndActive(String merchantId, boolean active, Pageable pageable);

    Optional<Plan> findByIdAndMerchantId(String id, String merchantId);
}
