package com.rra.auth.repository;

import java.time.Instant;
import java.util.Optional;

import com.rra.auth.model.OtpToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface OtpTokenRepository extends JpaRepository<OtpToken, String> {
    Optional<OtpToken> findFirstByEmailOrderByExpiresAtDesc(String email);

    void deleteByEmail(String email);

    @Modifying
    @Query("DELETE FROM OtpToken o WHERE o.expiresAt < :now")
    int deleteExpired(@Param("now") Instant now);
}