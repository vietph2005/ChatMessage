package com.chatmessage.infrastructure.session;

import com.chatmessage.domain.auth.Session;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Redis-backed repository for managing authenticated user sessions.
 *
 * <p>Storage layout:</p>
 * <ul>
 *   <li>{@code session:{token}} — Hash containing session fields (TTL = 24 h)</li>
 *   <li>{@code sessions:user:{userId}} — Sorted set; member = token, score = lastActiveAt epoch ms.
 *       Used for LRU eviction when concurrent session count exceeds 5 (FR-021).</li>
 * </ul>
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class RedisSessionRepository {

    private static final String SESSION_KEY_PREFIX = "session:";
    private static final String USER_SESSIONS_KEY_PREFIX = "sessions:user:";
    private static final int MAX_SESSIONS_PER_USER = 5;
    private static final long SESSION_TTL_HOURS = 24L;

    // Hash field names
    private static final String FIELD_USER_ID = "userId";
    private static final String FIELD_CREATED_AT = "createdAt";
    private static final String FIELD_LAST_ACTIVE_AT = "lastActiveAt";
    private static final String FIELD_DEVICE_HINT = "deviceHint";

    /**
     * Atomic Lua script: adds a new session to the sorted set, then evicts
     * the least-recently-active session if count exceeds MAX_SESSIONS_PER_USER.
     * Returns the evicted token (or empty string if no eviction occurred).
     *
     * KEYS[1] = sessions:user:{userId}
     * ARGV[1] = token
     * ARGV[2] = lastActiveAt score (epoch ms)
     * ARGV[3] = maxSessions
     */
    private static final String LRU_EVICTION_SCRIPT = """
            redis.call('ZADD', KEYS[1], ARGV[2], ARGV[1])
            local count = redis.call('ZCARD', KEYS[1])
            if count > tonumber(ARGV[3]) then
                local evicted = redis.call('ZPOPMIN', KEYS[1])
                if evicted and #evicted > 0 then
                    return evicted[1]
                end
            end
            return ''
            """;

    private final RedisTemplate<String, String> redisTemplate;

    /**
     * Persists a new session and handles LRU eviction if the user already has
     * {@value MAX_SESSIONS_PER_USER} active sessions.
     *
     * @param session the session to save
     * @return the token of the evicted session, if any (empty string means no eviction)
     */
    public String save(Session session) {
        String sessionKey = SESSION_KEY_PREFIX + session.getToken();
        String userSessionsKey = USER_SESSIONS_KEY_PREFIX + session.getUserId();
        long scoreMs = session.getLastActiveAt().toEpochMilli();

        // Store session hash with TTL
        Map<String, String> fields = new HashMap<>();
        fields.put(FIELD_USER_ID, session.getUserId());
        fields.put(FIELD_CREATED_AT, session.getCreatedAt().toString());
        fields.put(FIELD_LAST_ACTIVE_AT, session.getLastActiveAt().toString());
        if (session.getDeviceHint() != null) {
            fields.put(FIELD_DEVICE_HINT, session.getDeviceHint());
        }
        redisTemplate.opsForHash().putAll(sessionKey, fields);
        redisTemplate.expire(sessionKey, SESSION_TTL_HOURS, TimeUnit.HOURS);

        // Atomically add to sorted set and evict LRU if needed
        DefaultRedisScript<String> script = new DefaultRedisScript<>(LRU_EVICTION_SCRIPT, String.class);
        String evictedToken = redisTemplate.execute(
                script,
                List.of(userSessionsKey),
                session.getToken(),
                String.valueOf(scoreMs),
                String.valueOf(MAX_SESSIONS_PER_USER)
        );

        // Remove the evicted session's hash
        if (evictedToken != null && !evictedToken.isBlank()) {
            redisTemplate.delete(SESSION_KEY_PREFIX + evictedToken);
            log.info("LRU eviction: removed session for userId={}, evictedToken={}", session.getUserId(), evictedToken);
        }

        return evictedToken != null ? evictedToken : "";
    }

    /**
     * Retrieves a session by its token.
     *
     * @param token the opaque session token
     * @return the session, or empty if not found or expired
     */
    public Optional<Session> findByToken(String token) {
        String sessionKey = SESSION_KEY_PREFIX + token;
        Map<Object, Object> fields = redisTemplate.opsForHash().entries(sessionKey);
        if (fields == null || fields.isEmpty()) {
            return Optional.empty();
        }

        Session session = Session.builder()
                .token(token)
                .userId((String) fields.get(FIELD_USER_ID))
                .createdAt(Instant.parse((String) fields.get(FIELD_CREATED_AT)))
                .lastActiveAt(Instant.parse((String) fields.get(FIELD_LAST_ACTIVE_AT)))
                .deviceHint((String) fields.get(FIELD_DEVICE_HINT))
                .build();

        return Optional.of(session);
    }

    /**
     * Removes a single session (explicit sign-out or eviction).
     *
     * @param token  the session token to remove
     * @param userId the owning user's ID (needed to update the sorted set)
     */
    public void delete(String token, String userId) {
        redisTemplate.delete(SESSION_KEY_PREFIX + token);
        redisTemplate.opsForZSet().remove(USER_SESSIONS_KEY_PREFIX + userId, token);
        log.debug("Session deleted: token={}, userId={}", token, userId);
    }

    /**
     * Removes all active sessions for a user (e.g. after password reset — FR-018).
     *
     * @param userId the user whose sessions should be invalidated
     */
    public void deleteAllForUser(String userId) {
        String userSessionsKey = USER_SESSIONS_KEY_PREFIX + userId;
        Set<String> tokens = redisTemplate.opsForZSet().range(userSessionsKey, 0, -1);
        if (tokens != null) {
            tokens.forEach(token -> redisTemplate.delete(SESSION_KEY_PREFIX + token));
        }
        redisTemplate.delete(userSessionsKey);
        log.info("All sessions invalidated for userId={}", userId);
    }

    /**
     * Returns the number of active sessions for a user.
     *
     * @param userId the user to check
     * @return the current active session count
     */
    public long countActiveSessions(String userId) {
        Long count = redisTemplate.opsForZSet().zCard(USER_SESSIONS_KEY_PREFIX + userId);
        return count != null ? count : 0L;
    }

    /**
     * Updates the {@code lastActiveAt} timestamp of an existing session,
     * refreshing its position in the LRU sorted set.
     *
     * @param token     the session token to touch
     * @param userId    the owning user's ID
     * @param activeAt  the new last-active timestamp
     */
    public void touch(String token, String userId, Instant activeAt) {
        String sessionKey = SESSION_KEY_PREFIX + token;
        redisTemplate.opsForHash().put(sessionKey, FIELD_LAST_ACTIVE_AT, activeAt.toString());
        redisTemplate.expire(sessionKey, SESSION_TTL_HOURS, TimeUnit.HOURS);
        redisTemplate.opsForZSet().add(USER_SESSIONS_KEY_PREFIX + userId, token, activeAt.toEpochMilli());
    }
}
