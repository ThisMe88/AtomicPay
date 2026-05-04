package com.atomicpay.payment.acquirer;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Simulates an external payment acquirer / provider.
 *
 * Behaviour (configurable via application.properties):
 *   - acquirer.success-rate   : 0.0–1.0, probability of approval (default 0.8 = 80%)
 *   - acquirer.processing-delay-ms : artificial network latency (default 500ms)
 *
 * In a real system this would be an HTTP client calling Stripe, Razorpay, etc.
 */
@Slf4j
@Service
public class MockAcquirerService {

    private static final List<String> FAILURE_REASONS = List.of(
            "INSUFFICIENT_FUNDS",
            "CARD_DECLINED",
            "DO_NOT_HONOR",
            "EXPIRED_CARD",
            "INVALID_CVV"
    );

    private final double successRate;
    private final long   processingDelayMs;
    private final Random random = new Random();

    public MockAcquirerService(
            @Value("${acquirer.success-rate:0.8}") double successRate,
            @Value("${acquirer.processing-delay-ms:500}") long processingDelayMs) {
        this.successRate       = successRate;
        this.processingDelayMs = processingDelayMs;
    }

    /**
     * Submits a payment to the mock acquirer and blocks until a response arrives.
     */
    public AcquirerResponse process(String paymentId, Long amount, String currency) {
        log.info("MockAcquirer: processing paymentId={} amount={} {}",
                paymentId, amount, currency);

        simulateNetworkDelay();

        boolean approved = random.nextDouble() < successRate;

        if (approved) {
            String ref = "ACQ-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            log.info("MockAcquirer: APPROVED paymentId={} ref={}", paymentId, ref);
            return new AcquirerResponse(true, ref, null);
        } else {
            String reason = FAILURE_REASONS.get(random.nextInt(FAILURE_REASONS.size()));
            log.info("MockAcquirer: DECLINED paymentId={} reason={}", paymentId, reason);
            return new AcquirerResponse(false, null, reason);
        }
    }

    /**
     * Submits a refund to the mock acquirer.
     * Uses the same success rate as payments for simplicity.
     */
    public AcquirerResponse processRefund(String refundId, Long amount, String currency) {
        log.info("MockAcquirer: processing refund refundId={} amount={} {}", refundId, amount, currency);

        simulateNetworkDelay();

        boolean approved = random.nextDouble() < successRate;

        if (approved) {
            String ref = "REFUND-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            log.info("MockAcquirer: refund APPROVED refundId={} ref={}", refundId, ref);
            return new AcquirerResponse(true, ref, null);
        } else {
            String reason = FAILURE_REASONS.get(random.nextInt(FAILURE_REASONS.size()));
            log.info("MockAcquirer: refund DECLINED refundId={} reason={}", refundId, reason);
            return new AcquirerResponse(false, null, reason);
        }
    }

    private void simulateNetworkDelay() {
        try {
            Thread.sleep(processingDelayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
