package com.kshitij.aicodereview.auth.service;

import com.kshitij.aicodereview.auth.dto.AuthResponse;
import com.kshitij.aicodereview.auth.dto.LoginRequest;
import com.kshitij.aicodereview.auth.dto.RegisterRequest;
import com.kshitij.aicodereview.auth.security.AuthenticatedUser;
import com.kshitij.aicodereview.auth.security.JwtService;
import com.kshitij.aicodereview.auth.security.RevokedToken;
import com.kshitij.aicodereview.auth.security.RevokedTokenRepository;
import com.kshitij.aicodereview.common.exception.EmailAlreadyExistsException;
import com.kshitij.aicodereview.common.exception.InvalidCredentialsException;
import com.kshitij.aicodereview.user.entity.User;
import com.kshitij.aicodereview.user.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final RevokedTokenRepository revokedTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository users, RevokedTokenRepository revokedTokens,
            PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.revokedTokens = revokedTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password must not exceed 72 UTF-8 bytes");
        }
        String email = normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyExistsException();
        }
        User user = new User(request.name().strip(), email, passwordEncoder.encode(request.password()));
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new EmailAlreadyExistsException();
        }
        return issueFor(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidCredentialsException();
        }
        User user = users.findByEmail(normalizeEmail(request.email()))
                .orElseThrow(InvalidCredentialsException::new);
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        return issueFor(user);
    }

    @Transactional
    public void logout(AuthenticatedUser principal) {
        revokedTokens.deleteByExpiresAtBefore(Instant.now());
        revokedTokens.save(new RevokedToken(principal.tokenId(), principal.expiresAt()));
    }

    private AuthResponse issueFor(User user) {
        JwtService.IssuedToken token = jwtService.issue(user.getId(), user.getRole().name());
        return new AuthResponse(token.value(), "Bearer", jwtService.getExpirationMs() / 1000);
    }

    public static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}

