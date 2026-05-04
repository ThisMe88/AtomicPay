package com.atomicpay.payment.subscription.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "plans", schema = "payments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Plan {

    @Id
    @Column(nullable = false, updatable = false)
    private String id;

    @Column(name = "merchant_id", nullable = false)
    private String merchantId;

    @Column(nullable = false)
    private String name;

    @Column
    private String description;

    @Column(nullable = false)
    private Long amount;

    @Column(nullable = false, length = 3, columnDefinition = "varchar(3)")
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Interval interval;

    @Column(name = "trial_days", nullable = false)
    @Builder.Default
    private int trialDays = 0;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public enum Interval {
        DAILY, WEEKLY, MONTHLY, YEARLY;

        /** Returns the number of days in this billing interval. */
        public long toDays() {
            return switch (this) {
                case DAILY   -> 1;
                case WEEKLY  -> 7;
                case MONTHLY -> 30;
                case YEARLY  -> 365;
            };
        }
    }
}
