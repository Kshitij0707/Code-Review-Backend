package com.kshitij.aicodereview.auth.controller;

import com.kshitij.aicodereview.auth.dto.AuthResponse;
import com.kshitij.aicodereview.auth.dto.ForgotPasswordRequest;
import com.kshitij.aicodereview.auth.dto.LoginRequest;
import com.kshitij.aicodereview.auth.dto.MessageResponse;
import com.kshitij.aicodereview.auth.dto.RegisterRequest;
import com.kshitij.aicodereview.auth.dto.ResetPasswordRequest;
import com.kshitij.aicodereview.auth.security.AuthenticatedUser;
import com.kshitij.aicodereview.auth.service.AuthService;
import com.kshitij.aicodereview.auth.service.PasswordResetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication")
public class AuthController {

    private final AuthService authService;
    private final PasswordResetService passwordResetService;

    public AuthController(AuthService authService, PasswordResetService passwordResetService) {
        this.authService = authService;
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a user and issue an access token")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Account registered"),
            @ApiResponse(responseCode = "400", description = "Invalid registration input"),
            @ApiResponse(responseCode = "409", description = "Email is already registered")
    })
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate a user and issue an access token")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Login succeeded"),
            @ApiResponse(responseCode = "400", description = "Invalid login input"),
            @ApiResponse(responseCode = "401", description = "Email or password is invalid")
    })
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Request password-reset instructions without disclosing account existence")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Request accepted; response does not confirm account existence"),
            @ApiResponse(responseCode = "400", description = "Invalid email input"),
            @ApiResponse(responseCode = "503", description = "Password-reset email delivery is not configured")
    })
    public MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.requestReset(request);
        return new MessageResponse("If an account exists and email delivery is available, password reset instructions will be sent.");
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Set a new password using a valid, single-use reset token")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Password was reset"),
            @ApiResponse(responseCode = "400", description = "Invalid input or reset token")
    })
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(request);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revoke the current access token", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "204", description = "Access token revoked")
    public void logout(@AuthenticationPrincipal AuthenticatedUser principal) {
        authService.logout(principal);
    }
}

