package com.atomicpay.payment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;

@Entity
@Table(name = "payment_orders", schema = "payments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentOrder {

    @Id
    @Column(nullable = false, updatable = false)
    private String id;

    @Column(name = "merchant_id", nullable = false)
    private String merchantId;

    @Column(nullable = false)
    private Long amount;

    @Column(nullable = false, length = 3, columnDefinition = "varchar(3)")
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private Status status = Status.PENDING;

    @Column
    private String description;

    @Column(name = "customer_email")
    private String customerEmail;

    @Column(name = "customer_phone")
    private String customerPhone;

    @Column(name = "customer_name")
    private String customerName;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> metadata;

    @Column(name = "idempotency_key", unique = true)
    private String idempotencyKey;

    // Phase 2: acquirer reference returned by mock/real payment provider
    @Column(name = "external_reference")
    private String externalReference;

    // Phase 2: timestamp when the acquirer responded
    @Column(name = "processed_at")
    private Instant processedAt;

    // Phase 4: total amount refunded so far (used to guard against over-refunding)
    @Column(name = "amount_refunded", nullable = false)
    @Builder.Default
    private Long amountRefunded = 0L;

    // Phase 4: set when payment is cancelled
    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    // Phase 5: set for subscription-driven payment orders
    @Column(name = "subscription_id")
    private String subscriptionId;

    @Column(name = "invoice_id")
    private String invoiceId;

    @Version
    @Column(nullable = false)
    private int version;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public enum Status {
        PENDING, PROCESSING, AUTHORIZED, CAPTURED, FAILED, REFUNDED, CANCELLED
    }
}
