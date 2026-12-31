package com.kshitij.aicodereview.auth.security;

import java.util.UUID;
import java.time.Instant;

public record AuthenticatedUser(UUID userId, UUID tokenId, String role, Instant expiresAt) {
}

