package com.kshitij.aicodereview.auth.service;

public interface PasswordResetEmailSender {

    boolean isConfigured();

    void sendResetLink(String email, String rawToken);
}
