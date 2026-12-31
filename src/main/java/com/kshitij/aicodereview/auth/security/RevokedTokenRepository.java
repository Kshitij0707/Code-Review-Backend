package com.kshitij.aicodereview.auth.security;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevokedTokenRepository extends JpaRepository<RevokedToken, UUID> {

    boolean existsByTokenId(UUID tokenId);

    long deleteByExpiresAtBefore(Instant timestamp);
}
