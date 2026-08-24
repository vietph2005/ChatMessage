package com.chatmessage.infrastructure.email;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Transactional email delivery service for authentication flows.
 *
 * <p>All sends are performed asynchronously ({@code @Async}) to avoid blocking
 * the HTTP request thread. On transient provider failures, Spring Retry will
 * automatically retry up to 3 times with exponential backoff (1 s → 2 s → 4 s)
 * within a 5-minute window (FR-022).</p>
 *
 * <p>If all retry attempts fail, the exception is propagated to the caller
 * (the {@link AsyncEmailFailureHandler} logs it and pushes to the error queue).</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionalEmailService {

    private final JavaMailSender mailSender;

    @Value("${chatmessage.mail.from:noreply@chatmessage.app}")
    private String fromAddress;

    @Value("${chatmessage.app.base-url:http://localhost:5173}")
    private String appBaseUrl;

    /**
     * Sends an email verification link to a newly registered user.
     * Retried up to 3 times with exponential backoff on provider failure (FR-022).
     *
     * @param toEmail           the recipient's email address
     * @param verificationToken the single-use verification token
     */
    @Async
    @Retryable(
            retryFor = MailException.class,
            maxAttempts = 3,
            backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 300_000)
    )
    public void sendVerificationEmail(String toEmail, String verificationToken) {
        String verificationLink = appBaseUrl + "/verify-email?token=" + verificationToken;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(toEmail);
        message.setSubject("Verify your ChatMessage account");
        message.setText("""
                Welcome to ChatMessage!
                
                Please verify your email address by clicking the link below:
                %s
                
                This link expires in 24 hours. If you did not create an account, please ignore this email.
                """.formatted(verificationLink));

        mailSender.send(message);
        log.info("Verification email sent to: {}", toEmail);
    }

    /**
     * Sends a password reset link to a registered user.
     * Retried up to 3 times with exponential backoff on provider failure (FR-022).
     *
     * @param toEmail      the recipient's email address
     * @param resetToken   the single-use, time-limited reset token (valid 1 hour)
     */
    @Async
    @Retryable(
            retryFor = MailException.class,
            maxAttempts = 3,
            backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 300_000)
    )
    public void sendPasswordResetEmail(String toEmail, String resetToken) {
        String resetLink = appBaseUrl + "/reset-password?token=" + resetToken;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(toEmail);
        message.setSubject("Reset your ChatMessage password");
        message.setText("""
                You requested a password reset for your ChatMessage account.
                
                Click the link below to set a new password:
                %s
                
                This link expires in 1 hour and can only be used once.
                If you did not request a password reset, please ignore this email.
                """.formatted(resetLink));

        mailSender.send(message);
        log.info("Password reset email sent to: {}", toEmail);
    }
}
