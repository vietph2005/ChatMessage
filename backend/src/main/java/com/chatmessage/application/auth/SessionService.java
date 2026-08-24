package com.chatmessage.application.auth;

import com.chatmessage.domain.auth.Session;
import com.chatmessage.infrastructure.session.RedisSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/**
 * Application service managing the full lifecycle of authentication sessions.
 *
 * <p>Responsibilities:</p>
 * <ul>
 *   <li>Issue new sessions (with LRU eviction when limit reached — FR-021)</li>
 *   <li>Validate incoming session tokens</li>
 *   <li>Touch (extend) sessions on active use</li>
 *   <li>Invalidate single or all sessions for a user</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionService {

    private final RedisSessionRepository sessionRepository;

    /**
     * Creates a new session for the given user and persists it to Redis.
     * If the user already has 5 active sessions, the least-recently-active session
     * is evicted (FR-021). The evicted token is returned so callers can notify
     * the affected device.
     *
     * @param userId     the application-level user UUID
     * @param deviceHint optional hint about the originating device
     * @return the newly created session
     */
    public SessionCreationResult createSession(String userId, String deviceHint) {
        Instant now = Instant.now();
        String token = generateToken();

        Session session = Session.builder()
                .token(token)
                .userId(userId)
                .createdAt(now)
                .lastActiveAt(now)
                .deviceHint(deviceHint)
                .build();

        String evictedToken = sessionRepository.save(session);
        log.info("Session created: userId={}, hasEviction={}", userId, !evictedToken.isBlank());

        return new SessionCreationResult(session, evictedToken.isBlank() ? null : evictedToken);
    }

    /**
     * Validates a session token and returns the associated session if valid.
     * Also touches the session to update its last-active timestamp.
     *
     * @param token the opaque session token from the request cookie
     * @return the valid session, or empty if the token is unknown or expired
     */
    public Optional<Session> validateAndTouch(String token) {
        Optional<Session> sessionOpt = sessionRepository.findByToken(token);
        sessionOpt.ifPresent(session -> {
            Instant now = Instant.now();
            sessionRepository.touch(token, session.getUserId(), now);
        });
        return sessionOpt;
    }

    /**
     * Validates a session token without updating the last-active timestamp.
     * Useful for read-only checks (e.g. session status endpoints).
     *
     * @param token the opaque session token
     * @return the session if valid, otherwise empty
     */
    public Optional<Session> validate(String token) {
        return sessionRepository.findByToken(token);
    }

    /**
     * Explicitly invalidates a single session (e.g. user signs out — FR-006).
     *
     * @param token  the session token to invalidate
     * @param userId the owning user's ID
     */
    public void invalidateSession(String token, String userId) {
        sessionRepository.delete(token, userId);
        log.info("Session invalidated: userId={}", userId);
    }

    /**
     * Invalidates all active sessions for a user (e.g. after password reset — FR-018).
     *
     * @param userId the user whose sessions should all be invalidated
     */
    public void invalidateAllSessions(String userId) {
        sessionRepository.deleteAllForUser(userId);
        log.info("All sessions invalidated: userId={}", userId);
    }

    /**
     * Returns the number of currently active sessions for a user.
     *
     * @param userId the user to check
     * @return the active session count
     */
    public long getActiveSessionCount(String userId) {
        return sessionRepository.countActiveSessions(userId);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Generates a cryptographically random, URL-safe base64-encoded session token.
     * Uses UUID (128-bit) as the entropy source.
     */
    private String generateToken() {
        UUID uuid = UUID.randomUUID();
        byte[] bytes = new byte[16];
        long msb = uuid.getMostSignificantBits();
        long lsb = uuid.getLeastSignificantBits();
        for (int i = 0; i < 8; i++) {
            bytes[i] = (byte) (msb >>> (8 * (7 - i)));
            bytes[8 + i] = (byte) (lsb >>> (8 * (7 - i)));
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Result of a session creation operation, including the new session
     * and the token of any evicted session (null if no eviction occurred).
     */
    public record SessionCreationResult(Session session, String evictedToken) {
        public boolean hasEviction() {
            return evictedToken != null;
        }
    }
}
