package com.atomicpay.auth.repository;

import com.atomicpay.auth.entity.Merchant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MerchantRepository extends JpaRepository<Merchant, String> {

    Optional<Merchant> findByUser_Id(String userId);

    /**
     * Finds candidates by prefix for API key lookup.
     * Caller must BCrypt.checkpw(fullKey, candidate.apiKeyHash) to confirm.
     */
    @Query("SELECT m FROM Merchant m WHERE m.apiKeyPrefix = :prefix")
    List<Merchant> findByApiKeyPrefix(@Param("prefix") String prefix);
}
