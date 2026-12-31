package com.kshitij.aicodereview.auth.service;

import com.kshitij.aicodereview.auth.dto.ForgotPasswordRequest;
import com.kshitij.aicodereview.auth.dto.ResetPasswordRequest;
import com.kshitij.aicodereview.auth.entity.PasswordResetToken;
import com.kshitij.aicodereview.auth.repository.PasswordResetTokenRepository;
import com.kshitij.aicodereview.common.exception.InvalidPasswordResetTokenException;
import com.kshitij.aicodereview.common.exception.PasswordResetUnavailableException;
import com.kshitij.aicodereview.user.entity.User;
import com.kshitij.aicodereview.user.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordResetService {

    private static final Logger logger = LoggerFactory.getLogger(PasswordResetService.class);
    private static final int PASSWORD_MAX_UTF8_BYTES = 72;

    private final UserRepository users;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordResetEmailSender emailSender;
    private final PasswordEncoder passwordEncoder;
    private final Duration tokenTtl;
    private final SecureRandom secureRandom = new SecureRandom();

    public PasswordResetService(
            UserRepository users,
            PasswordResetTokenRepository resetTokens,
            PasswordResetEmailSender emailSender,
            PasswordEncoder passwordEncoder,
            @Value("${app.password-reset.token-ttl:15m}") Duration tokenTtl) {
        if (tokenTtl.isZero() || tokenTtl.isNegative()) {
            throw new IllegalArgumentException("Password reset token lifetime must be positive");
        }
        this.users = users;
        this.resetTokens = resetTokens;
        this.emailSender = emailSender;
        this.passwordEncoder = passwordEncoder;
        this.tokenTtl = tokenTtl;
    }

    @Transactional
    public void requestReset(ForgotPasswordRequest request) {
        if (!emailSender.isConfigured()) {
            throw new PasswordResetUnavailableException();
        }

        Optional<User> matchingUser = users.findByEmailForUpdate(AuthService.normalizeEmail(request.email()));
        if (matchingUser.isEmpty()) {
            return;
        }

        User user = matchingUser.get();
        Instant now = Instant.now();
        resetTokens.invalidateUnusedForUser(user.getId(), now);

        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        PasswordResetToken resetToken = resetTokens.save(new PasswordResetToken(
                user, hashToken(rawToken), now.plus(tokenTtl)));

        long deliveryStartedAt = System.nanoTime();
        try {
            emailSender.sendResetLink(user.getEmail(), rawToken);
        } catch (RuntimeException exception) {
            resetTokens.consumeIfValid(resetToken.getId(), Instant.now());
            long deliveryElapsedMs = (System.nanoTime() - deliveryStartedAt) / 1_000_000;
            logger.warn("Password reset email delivery failed after {} ms; reset token was invalidated",
                    deliveryElapsedMs, exception);
        }
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        if (request.newPassword().getBytes(StandardCharsets.UTF_8).length > PASSWORD_MAX_UTF8_BYTES) {
            throw new IllegalArgumentException("Password must not exceed 72 UTF-8 bytes");
        }

        Instant now = Instant.now();
        PasswordResetToken resetToken = resetTokens
                .findByTokenHashAndUsedAtIsNullAndExpiresAtAfter(hashToken(request.token()), now)
                .orElseThrow(InvalidPasswordResetTokenException::new);
        if (resetTokens.consumeIfValid(resetToken.getId(), now) != 1) {
            throw new InvalidPasswordResetTokenException();
        }

        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        resetTokens.invalidateUnusedForUser(user.getId(), now);
    }

    static String hashToken(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}

