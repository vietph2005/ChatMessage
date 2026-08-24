package com.chatmessage.application.auth;

import com.chatmessage.domain.auth.AuthMethod;
import com.chatmessage.domain.auth.PasswordCredential;
import com.chatmessage.domain.auth.Session;
import com.chatmessage.domain.auth.User;
import com.chatmessage.infrastructure.persistence.MongoAuthUserRepository;
import com.chatmessage.infrastructure.persistence.MongoPasswordCredentialRepository;
import com.chatmessage.infrastructure.ratelimit.RedisRateLimiter;
import com.chatmessage.presentation.auth.AuthException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Service managing Email/Password registration, password validation, and authentication.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailAuthService {

    private static final int BCRYPT_WORK_FACTOR = 12;
    private static final long LOCKOUT_WINDOW_SECONDS = 15 * 60L; // 15 minutes (FR-015)
    private static final int MAX_FAILED_ATTEMPTS = 5; // 5 failed attempts before lockout

    // Password must be >= 8 chars and contain at least one digit or symbol (FR-011)
    private static final Pattern PASSWORD_PATTERN =
            Pattern.compile("^(?=.*[0-9!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>\\/?]).{8,}$");

    private final MongoAuthUserRepository userRepository;
    private final MongoPasswordCredentialRepository credentialRepository;
    private final EmailVerificationService verificationService;
    private final SessionService sessionService;
    private final RedisRateLimiter rateLimiter;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(BCRYPT_WORK_FACTOR);

    /**
     * Registers a new user account with email and password.
     */
    public User register(String email, String password) {
        String normalizedEmail = email != null ? email.trim().toLowerCase() : "";
        if (normalizedEmail.isBlank() || !normalizedEmail.contains("@")) {
            throw new IllegalArgumentException("Invalid email format");
        }

        // Validate password complexity (FR-011)
        if (password == null || !PASSWORD_PATTERN.matcher(password).matches()) {
            throw AuthException.passwordTooWeak();
        }

        // Check if email already exists (FR-020)
        Optional<User> existingUser = userRepository.findByEmail(normalizedEmail);
        if (existingUser.isPresent()) {
            if (existingUser.get().getAuthMethod() == AuthMethod.GOOGLE) {
                log.warn("Registration rejected: email {} is linked to Google", normalizedEmail);
                throw AuthException.emailLinkedToGoogle();
            } else {
                log.warn("Registration rejected: email {} already exists", normalizedEmail);
                throw AuthException.emailAlreadyExists();
            }
        }

        Instant now = Instant.now();
        String userId = UUID.randomUUID().toString();
        String defaultDisplayName = normalizedEmail.split("@")[0];

        // 1. Create unverified User
        User user = User.builder()
                .userId(userId)
                .authMethod(AuthMethod.EMAIL)
                .email(normalizedEmail)
                .displayName(defaultDisplayName)
                .emailVerified(false) // Must verify via email (FR-013)
                .createdAt(now)
                .updatedAt(now)
                .build();

        User savedUser = userRepository.save(user);

        // 2. Hash & store password credential (FR-012)
        String hashedPassword = passwordEncoder.encode(password);
        PasswordCredential credential = PasswordCredential.builder()
                .userId(userId)
                .passwordHash(hashedPassword)
                .hashAlgorithm("BCRYPT")
                .createdAt(now)
                .updatedAt(now)
                .build();

        credentialRepository.save(credential);

        // 3. Send verification email (FR-013)
        verificationService.generateAndSendVerificationEmail(userId, normalizedEmail);

        log.info("Registered new EMAIL user: userId={}, email={}", userId, normalizedEmail);
        return savedUser;
    }

    /**
     * Authenticates an email/password user and issues a new session.
     */
    public SessionService.SessionCreationResult login(String email, String password, String deviceHint) {
        String normalizedEmail = email != null ? email.trim().toLowerCase() : "";
        String lockoutKey = "ratelimit:login:" + normalizedEmail;

        // Check account lockout (FR-015)
        long failedAttempts = rateLimiter.currentCount(lockoutKey, LOCKOUT_WINDOW_SECONDS);
        if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
            log.warn("Sign-in blocked: account is locked for email={}", normalizedEmail);
            throw AuthException.accountLocked();
        }

        Optional<User> userOpt = userRepository.findByEmail(normalizedEmail);
        if (userOpt.isEmpty()) {
            rateLimiter.recordFailure(lockoutKey, LOCKOUT_WINDOW_SECONDS);
            throw AuthException.invalidCredentials();
        }

        User user = userOpt.get();
        if (user.getAuthMethod() != AuthMethod.EMAIL) {
            rateLimiter.recordFailure(lockoutKey, LOCKOUT_WINDOW_SECONDS);
            throw AuthException.emailLinkedToGoogle();
        }

        // Check email verification status (FR-014)
        if (!user.isEmailVerified()) {
            throw AuthException.emailNotVerified();
        }

        Optional<PasswordCredential> credentialOpt = credentialRepository.findByUserId(user.getUserId());
        if (credentialOpt.isEmpty() || !passwordEncoder.matches(password, credentialOpt.get().getPasswordHash())) {
            rateLimiter.recordFailure(lockoutKey, LOCKOUT_WINDOW_SECONDS);
            throw AuthException.invalidCredentials();
        }

        // Successful authentication: clear failure count & create session
        rateLimiter.reset(lockoutKey);
        return sessionService.createSession(user.getUserId(), deviceHint);
    }
}
