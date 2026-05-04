package com.atomicpay.payment.webhook.repository;

import com.atomicpay.payment.webhook.entity.WebhookDeliveryLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WebhookDeliveryLogRepository extends JpaRepository<WebhookDeliveryLog, String> {

    List<WebhookDeliveryLog> findByPaymentIdOrderByAttemptAtDesc(String paymentId);
}
