package com.atomicpay.payment.repository;

import com.atomicpay.payment.entity.IdempotencyCache;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;

public interface IdempotencyCacheRepository extends JpaRepository<IdempotencyCache, String> {

    @Modifying
    @Query("DELETE FROM IdempotencyCache c WHERE c.expiresAt < :now")
    void deleteExpired(Instant now);
}
