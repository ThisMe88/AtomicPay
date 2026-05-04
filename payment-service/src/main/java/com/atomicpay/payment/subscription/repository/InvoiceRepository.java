package com.atomicpay.payment.subscription.repository;

import com.atomicpay.payment.subscription.entity.Invoice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, String> {

    Page<Invoice> findBySubscriptionIdOrderByCreatedAtDesc(String subscriptionId, Pageable pageable);

    Optional<Invoice> findByIdAndMerchantId(String id, String merchantId);

    List<Invoice> findByPaymentOrderId(String paymentOrderId);
}
