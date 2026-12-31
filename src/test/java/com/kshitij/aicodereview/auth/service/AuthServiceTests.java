package com.kshitij.aicodereview.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kshitij.aicodereview.auth.dto.LoginRequest;
import com.kshitij.aicodereview.auth.dto.RegisterRequest;
import com.kshitij.aicodereview.auth.security.AuthenticatedUser;
import com.kshitij.aicodereview.auth.security.JwtService;
import com.kshitij.aicodereview.auth.security.RevokedTokenRepository;
import com.kshitij.aicodereview.common.exception.EmailAlreadyExistsException;
import com.kshitij.aicodereview.common.exception.InvalidCredentialsException;
import com.kshitij.aicodereview.user.entity.User;
import com.kshitij.aicodereview.user.repository.UserRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTests {

    @Mock
    private UserRepository users;
    @Mock
    private RevokedTokenRepository revokedTokens;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @InjectMocks
    private AuthService authService;

    @Test
    void registerNormalizesEmailAndStoresEncodedPassword() {
        when(users.existsByEmail("person@example.com")).thenReturn(false);
        when(passwordEncoder.encode("LongPassword123")).thenReturn("bcrypt-hash");
        when(jwtService.issue(any(UUID.class), eq("USER")))
                .thenReturn(new JwtService.IssuedToken("signed-token", UUID.randomUUID(), Instant.now().plusSeconds(3600)));
        when(jwtService.getExpirationMs()).thenReturn(3_600_000L);

        authService.register(new RegisterRequest(" Person ", " Person@Example.com ", "LongPassword123"));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(userCaptor.capture());
        assertEquals("person@example.com", userCaptor.getValue().getEmail());
        assertEquals("Person", userCaptor.getValue().getName());
        assertEquals("bcrypt-hash", userCaptor.getValue().getPasswordHash());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(users.existsByEmail("person@example.com")).thenReturn(true);

        assertThrows(EmailAlreadyExistsException.class,
                () -> authService.register(new RegisterRequest("Person", "Person@example.com", "LongPassword123")));
    }

    @Test
    void loginRejectsIncorrectPassword() {
        User user = new User("Person", "person@example.com", "bcrypt-hash");
        when(users.findByEmail("person@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("incorrect", "bcrypt-hash")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(new LoginRequest("person@example.com", "incorrect")));
    }

    @Test
    void logoutPersistsRevocationForCurrentToken() {
        UUID userId = UUID.randomUUID();
        UUID tokenId = UUID.randomUUID();
        Instant expiry = Instant.now().plusSeconds(900);

        authService.logout(new AuthenticatedUser(userId, tokenId, "USER", expiry));

        verify(revokedTokens).save(any());
    }
}

