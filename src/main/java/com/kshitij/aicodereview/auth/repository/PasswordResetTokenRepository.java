package com.kshitij.aicodereview.auth.repository;

import com.kshitij.aicodereview.auth.entity.PasswordResetToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {

    Optional<PasswordResetToken> findByTokenHashAndUsedAtIsNullAndExpiresAtAfter(String tokenHash, Instant now);

    @Modifying
    @Query("update PasswordResetToken token set token.usedAt = :now "
            + "where token.user.id = :userId and token.usedAt is null")
    int invalidateUnusedForUser(@Param("userId") UUID userId, @Param("now") Instant now);

    @Modifying
    @Query("update PasswordResetToken token set token.usedAt = :now "
            + "where token.id = :id and token.usedAt is null and token.expiresAt > :now")
    int consumeIfValid(@Param("id") UUID id, @Param("now") Instant now);
}
