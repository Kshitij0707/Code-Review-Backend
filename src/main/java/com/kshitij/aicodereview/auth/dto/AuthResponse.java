package com.kshitij.aicodereview.auth.dto;

public record AuthResponse(String accessToken, String tokenType, long expiresIn) {
}
