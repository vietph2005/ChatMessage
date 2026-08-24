package com.chatmessage.application.auth;

import com.chatmessage.domain.auth.EmailVerificationToken;
import com.chatmessage.domain.auth.User;
import com.chatmessage.infrastructure.email.TransactionalEmailService;
import com.chatmessage.infrastructure.persistence.MongoAuthUserRepository;
import com.chatmessage.infrastructure.persistence.MongoEmailVerificationTokenRepository;
import com.chatmessage.infrastructure.ratelimit.RedisRateLimiter;
import com.chatmessage.presentation.auth.AuthException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

/**
 * Service managing email verification token generation, validation, and rate-limited resend.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private static final int TOKEN_BYTE_LENGTH = 32;
    private static final long TOKEN_VALIDITY_SECONDS = 24 * 3600L; // 24 hours (FR-013)
    private static final long RESEND_WINDOW_SECONDS = 10 * 60L; // 10 minutes (FR-014)
    private static final int MAX_RESEND_COUNT = 3; // 3 requests per 10 min (FR-014)

    private final MongoEmailVerificationTokenRepository tokenRepository;
    private final MongoAuthUserRepository userRepository;
    private final TransactionalEmailService emailService;
    private final RedisRateLimiter rateLimiter;
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Generates a new verification token and triggers async email delivery.
     */
    public String generateAndSendVerificationEmail(String userId, String email) {
        String tokenValue = generateSecureToken();
        Instant now = Instant.now();

        EmailVerificationToken token = EmailVerificationToken.builder()
                .tokenValue(tokenValue)
                .userId(userId)
                .email(email.toLowerCase())
                .expiresAt(now.plusSeconds(TOKEN_VALIDITY_SECONDS))
                .consumed(false)
                .createdAt(now)
                .build();

        tokenRepository.save(token);
        emailService.sendVerificationEmail(email, tokenValue);
        log.info("Generated verification token for email: {}", email);
        return tokenValue;
    }

    /**
     * Activates the user's account using the verification token.
     */
    public User verifyToken(String tokenValue) {
        if (tokenValue == null || tokenValue.isBlank()) {
            throw AuthException.verificationTokenNotFound();
        }

        EmailVerificationToken token = tokenRepository.findByTokenValue(tokenValue)
                .orElseThrow(AuthException::verificationTokenNotFound);

        if (token.isConsumed()) {
            throw AuthException.verificationTokenConsumed();
        }

        if (Instant.now().isAfter(token.getExpiresAt())) {
            throw AuthException.verificationTokenExpired();
        }

        // Activate user
        User user = userRepository.findByUserId(token.getUserId())
                .orElseThrow(AuthException::verificationTokenNotFound);

        user.setEmailVerified(true);
        user.setUpdatedAt(Instant.now());
        User savedUser = userRepository.save(user);

        // Mark token consumed
        token.setConsumed(true);
        tokenRepository.save(token);

        log.info("Email verified successfully for userId={}", user.getUserId());
        return savedUser;
    }

    /**
     * Resends the verification email, enforcing the 3 requests / 10 min rate limit.
     */
    public void resendVerificationEmail(String email) {
        String normalizedEmail = email != null ? email.trim().toLowerCase() : "";
        if (normalizedEmail.isBlank()) {
            throw AuthException.verificationTokenNotFound();
        }

        // Rate limit check (FR-014)
        String rateLimitKey = "ratelimit:resend:" + normalizedEmail;
        boolean allowed = rateLimiter.isAllowed(rateLimitKey, RESEND_WINDOW_SECONDS, MAX_RESEND_COUNT);
        if (!allowed) {
            log.warn("Resend rate limit exceeded for email: {}", normalizedEmail);
            throw AuthException.resendRateLimitExceeded();
        }

        Optional<User> userOpt = userRepository.findByEmail(normalizedEmail);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            if (!user.isEmailVerified()) {
                generateAndSendVerificationEmail(user.getUserId(), user.getEmail());
            }
        }
    }

    private String generateSecureToken() {
        byte[] bytes = new byte[TOKEN_BYTE_LENGTH];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
