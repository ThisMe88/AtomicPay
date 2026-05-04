package com.atomicpay.payment.repository;

import com.atomicpay.payment.entity.PaymentOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentOrderRepository extends JpaRepository<PaymentOrder, String> {

    Page<PaymentOrder> findByMerchantId(String merchantId, Pageable pageable);

    Optional<PaymentOrder> findByIdAndMerchantId(String id, String merchantId);
}
