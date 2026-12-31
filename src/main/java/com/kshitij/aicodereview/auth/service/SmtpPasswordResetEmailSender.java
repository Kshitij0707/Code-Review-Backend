package com.kshitij.aicodereview.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class SmtpPasswordResetEmailSender implements PasswordResetEmailSender {

    private final JavaMailSender mailSender;
    private final String smtpHost;
    private final String fromAddress;
    private final String resetPageUrl;

    public SmtpPasswordResetEmailSender(
            JavaMailSender mailSender,
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${app.mail.from:}") String fromAddress,
            @Value("${app.password-reset.frontend-url}") String resetPageUrl) {
        this.mailSender = mailSender;
        this.smtpHost = smtpHost;
        this.fromAddress = fromAddress;
        this.resetPageUrl = resetPageUrl;
    }

    @Override
    public boolean isConfigured() {
        return !smtpHost.isBlank() && !fromAddress.isBlank();
    }

    @Override
    public void sendResetLink(String email, String rawToken) {
        String resetUrl = UriComponentsBuilder.fromUriString(resetPageUrl)
                .queryParam("token", rawToken)
                .build()
                .encode()
                .toUriString();
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(email);
        message.setSubject("Reset your AI Code Review password");
        message.setText("Use the following time-limited link to reset your password. It can be used once:\n\n"
                + resetUrl + "\n\nIf you did not request this, you can ignore this email.");
        mailSender.send(message);
    }
}

