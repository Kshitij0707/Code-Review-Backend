package com.kshitij.aicodereview.auth.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JwtServiceTests {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService("test-only-signing-key-that-is-at-least-32-bytes-long", 60_000);
        jwtService.initialize();
    }

    @Test
    void issuedTokenParsesIntoAuthenticatedIdentity() {
        UUID userId = UUID.randomUUID();
        JwtService.IssuedToken issued = jwtService.issue(userId, "USER");

        AuthenticatedUser parsed = jwtService.parse(issued.value()).orElseThrow();

        assertEquals(userId, parsed.userId());
        assertEquals(issued.tokenId(), parsed.tokenId());
        assertEquals("USER", parsed.role());
        assertEquals(issued.expiresAt(), parsed.expiresAt());
    }

    @Test
    void rejectsTamperedToken() {
        JwtService.IssuedToken issued = jwtService.issue(UUID.randomUUID(), "USER");

        assertFalse(jwtService.parse(issued.value() + "tampered").isPresent());
    }

    @Test
    void rejectsTokenSignedWithDifferentKey() {
        JwtService.IssuedToken issued = jwtService.issue(UUID.randomUUID(), "USER");
        JwtService otherService = new JwtService("different-signing-key-that-is-also-32-bytes-long", 60_000);
        otherService.initialize();

        assertTrue(otherService.parse(issued.value()).isEmpty());
    }
}
