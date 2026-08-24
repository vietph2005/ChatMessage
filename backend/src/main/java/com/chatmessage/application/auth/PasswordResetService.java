package com.chatmessage.application.auth;

import com.chatmessage.domain.auth.AuthMethod;
import com.chatmessage.domain.auth.PasswordCredential;
import com.chatmessage.domain.auth.PasswordResetToken;
import com.chatmessage.domain.auth.User;
import com.chatmessage.infrastructure.email.TransactionalEmailService;
import com.chatmessage.infrastructure.persistence.MongoAuthUserRepository;
import com.chatmessage.infrastructure.persistence.MongoPasswordCredentialRepository;
import com.chatmessage.infrastructure.persistence.MongoPasswordResetTokenRepository;
import com.chatmessage.presentation.auth.AuthException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Service managing the Forgot Password & Reset Password flows (FR-016, FR-017, FR-018, FR-019).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final int TOKEN_BYTE_LENGTH = 32;
    private static final long RESET_TOKEN_VALIDITY_SECONDS = 3600L; // 1 hour (FR-018)
    private static final int BCRYPT_WORK_FACTOR = 12;

    private static final Pattern PASSWORD_PATTERN =
            Pattern.compile("^(?=.*[0-9!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>\\/?]).{8,}$");

    private final MongoPasswordResetTokenRepository tokenRepository;
    private final MongoAuthUserRepository userRepository;
    private final MongoPasswordCredentialRepository credentialRepository;
    private final TransactionalEmailService emailService;
    private final SessionService sessionService;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(BCRYPT_WORK_FACTOR);
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Initiates a password reset request. Anti-enumeration: returns identical response (FR-017).
     */
    public void initiateReset(String email) {
        String normalizedEmail = email != null ? email.trim().toLowerCase() : "";
        if (normalizedEmail.isBlank()) {
            return;
        }

        Optional<User> userOpt = userRepository.findByEmail(normalizedEmail);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            if (user.getAuthMethod() == AuthMethod.EMAIL) {
                String tokenValue = generateSecureToken();
                Instant now = Instant.now();

                PasswordResetToken token = PasswordResetToken.builder()
                        .tokenValue(tokenValue)
                        .userId(user.getUserId())
                        .expiresAt(now.plusSeconds(RESET_TOKEN_VALIDITY_SECONDS))
                        .consumed(false)
                        .createdAt(now)
                        .build();

                tokenRepository.save(token);
                emailService.sendPasswordResetEmail(user.getEmail(), tokenValue);
                log.info("Dispatched password reset token for userId={}", user.getUserId());
            }
        }
    }

    /**
     * Resets the password using a single-use token and invalidates all existing sessions (FR-018).
     */
    public void resetPassword(String tokenValue, String newPassword) {
        if (tokenValue == null || tokenValue.isBlank()) {
            throw AuthException.resetTokenNotFound();
        }

        // Validate password complexity
        if (newPassword == null || !PASSWORD_PATTERN.matcher(newPassword).matches()) {
            throw AuthException.passwordTooWeak();
        }

        PasswordResetToken token = tokenRepository.findByTokenValue(tokenValue)
                .orElseThrow(AuthException::resetTokenNotFound);

        if (token.isConsumed()) {
            throw AuthException.resetTokenConsumed();
        }

        if (Instant.now().isAfter(token.getExpiresAt())) {
            throw AuthException.resetTokenExpired();
        }

        // Update password credential
        String newHash = passwordEncoder.encode(newPassword);
        PasswordCredential credential = credentialRepository.findByUserId(token.getUserId())
                .orElseGet(() -> PasswordCredential.builder()
                        .userId(token.getUserId())
                        .hashAlgorithm("BCRYPT")
                        .build());

        credential.setPasswordHash(newHash);
        credential.setUpdatedAt(Instant.now());
        credentialRepository.save(credential);

        // Mark token consumed (FR-018)
        token.setConsumed(true);
        tokenRepository.save(token);

        // Invalidate all active sessions for this user (FR-018)
        sessionService.invalidateAllSessions(token.getUserId());

        log.info("Password successfully reset and sessions cleared for userId={}", token.getUserId());
    }

    private String generateSecureToken() {
        byte[] bytes = new byte[TOKEN_BYTE_LENGTH];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
