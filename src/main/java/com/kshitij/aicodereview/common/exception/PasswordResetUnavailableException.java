package com.kshitij.aicodereview.common.exception;

public class PasswordResetUnavailableException extends RuntimeException {

    public PasswordResetUnavailableException() {
        super("Password reset email delivery is not configured");
    }
}
