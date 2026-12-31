package com.kshitij.aicodereview.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kshitij.aicodereview.auth.dto.ForgotPasswordRequest;
import com.kshitij.aicodereview.auth.dto.ResetPasswordRequest;
import com.kshitij.aicodereview.auth.entity.PasswordResetToken;
import com.kshitij.aicodereview.auth.repository.PasswordResetTokenRepository;
import com.kshitij.aicodereview.common.exception.InvalidPasswordResetTokenException;
import com.kshitij.aicodereview.common.exception.PasswordResetUnavailableException;
import com.kshitij.aicodereview.user.entity.User;
import com.kshitij.aicodereview.user.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTests {

    @Mock
    private UserRepository users;
    @Mock
    private PasswordResetTokenRepository resetTokens;
    @Mock
    private PasswordResetEmailSender emailSender;
    @Mock
    private PasswordEncoder passwordEncoder;
    private PasswordResetService passwordResetService;

    @BeforeEach
    void setUp() {
        passwordResetService = new PasswordResetService(users, resetTokens, emailSender, passwordEncoder,
                Duration.ofMinutes(15));
    }

    @Test
    void resetRequestPersistsOnlyTokenHashAndSendsRawTokenViaDeliveryBoundary() {
        User user = new User("Person", "person@example.com", "old-hash");
        when(emailSender.isConfigured()).thenReturn(true);
        when(users.findByEmailForUpdate("person@example.com")).thenReturn(Optional.of(user));
        when(resetTokens.save(any(PasswordResetToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        passwordResetService.requestReset(new ForgotPasswordRequest("Person@Example.com"));

        ArgumentCaptor<PasswordResetToken> savedToken = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(resetTokens).save(savedToken.capture());
        String hashedToken = savedToken.getValue().getTokenHash();
        assertEquals(64, hashedToken.length());
        ArgumentCaptor<String> rawToken = ArgumentCaptor.forClass(String.class);
        verify(emailSender).sendResetLink(eq(user.getEmail()), rawToken.capture());
        assertNotEquals(rawToken.getValue(), hashedToken);
        assertEquals(Instant.now().plus(Duration.ofMinutes(15)).getEpochSecond(),
                savedToken.getValue().getExpiresAt().getEpochSecond(), 1);
    }

    @Test
    void unknownEmailDoesNotCreateOrSendResetToken() {
        when(emailSender.isConfigured()).thenReturn(true);
        when(users.findByEmailForUpdate("missing@example.com")).thenReturn(Optional.empty());

        passwordResetService.requestReset(new ForgotPasswordRequest("missing@example.com"));

        verify(resetTokens, never()).save(any(PasswordResetToken.class));
        verify(emailSender, never()).sendResetLink(any(String.class), any(String.class));
    }

    @Test
    void resetRequestFailsClearlyWhenEmailDeliveryIsNotConfigured() {
        when(emailSender.isConfigured()).thenReturn(false);

        assertThrows(PasswordResetUnavailableException.class,
                () -> passwordResetService.requestReset(new ForgotPasswordRequest("person@example.com")));
        verify(users, never()).findByEmailForUpdate(any(String.class));
    }

    @Test
    void failedEmailDeliveryInvalidatesTheNewResetToken() {
        User user = new User("Person", "person@example.com", "old-hash");
        when(emailSender.isConfigured()).thenReturn(true);
        when(users.findByEmailForUpdate("person@example.com")).thenReturn(Optional.of(user));
        when(resetTokens.save(any(PasswordResetToken.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(new IllegalStateException("SMTP connection timed out"))
                .when(emailSender).sendResetLink(eq(user.getEmail()), any(String.class));

        passwordResetService.requestReset(new ForgotPasswordRequest("person@example.com"));

        ArgumentCaptor<PasswordResetToken> savedToken = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(resetTokens).save(savedToken.capture());
        verify(resetTokens).consumeIfValid(eq(savedToken.getValue().getId()), any(Instant.class));
    }

    @Test
    void validTokenChangesPasswordAndConsumesTokenAtomically() {
        User user = new User("Person", "person@example.com", "old-hash");
        String rawToken = "one-time-token";
        PasswordResetToken token = new PasswordResetToken(
                user, PasswordResetService.hashToken(rawToken), Instant.now().plusSeconds(900));
        when(resetTokens.findByTokenHashAndUsedAtIsNullAndExpiresAtAfter(eq(token.getTokenHash()), any(Instant.class)))
                .thenReturn(Optional.of(token));
        when(resetTokens.consumeIfValid(eq(token.getId()), any(Instant.class))).thenReturn(1);
        when(passwordEncoder.encode("NewPassword123")).thenReturn("new-password-hash");

        passwordResetService.resetPassword(new ResetPasswordRequest(rawToken, "NewPassword123"));

        assertEquals("new-password-hash", user.getPasswordHash());
        verify(resetTokens).consumeIfValid(eq(token.getId()), any(Instant.class));
        verify(resetTokens).invalidateUnusedForUser(eq(user.getId()), any(Instant.class));
    }

    @Test
    void expiredOrUnknownTokenIsRejectedWithoutChangingPassword() {
        when(resetTokens.findByTokenHashAndUsedAtIsNullAndExpiresAtAfter(any(String.class), any(Instant.class)))
                .thenReturn(Optional.empty());

        assertThrows(InvalidPasswordResetTokenException.class,
                () -> passwordResetService.resetPassword(new ResetPasswordRequest("expired", "NewPassword123")));
        verify(passwordEncoder, never()).encode(any(String.class));
    }
}



