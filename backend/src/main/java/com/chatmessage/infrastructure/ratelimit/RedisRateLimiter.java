package com.chatmessage.infrastructure.ratelimit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Sliding-window rate limiter backed by Redis sorted sets.
 *
 * <p>Each rate-limit key maintains a sorted set where:</p>
 * <ul>
 *   <li>Member = unique request ID (current timestamp in nanoseconds as string)</li>
 *   <li>Score  = request timestamp in milliseconds</li>
 * </ul>
 *
 * <p>The Lua script atomically:</p>
 * <ol>
 *   <li>Prunes members older than the window</li>
 *   <li>Counts remaining members</li>
 *   <li>If under limit: adds the new member and returns 1 (allowed)</li>
 *   <li>If at/over limit: returns 0 (denied)</li>
 * </ol>
 *
 * <p>Used for:</p>
 * <ul>
 *   <li>Verification email resend: 3 requests / 10 minutes (FR-014)</li>
 *   <li>Login failure tracking: 5 failures → 15-minute lockout (FR-015)</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisRateLimiter {

    /**
     * Atomic sliding-window check-and-increment Lua script.
     *
     * KEYS[1] = rate-limit key (e.g. ratelimit:resend:{email})
     * ARGV[1] = current timestamp in ms (window cutoff = ARGV[1] - ARGV[2])
     * ARGV[2] = window size in ms
     * ARGV[3] = max allowed requests in the window
     * ARGV[4] = unique member ID for this request (timestamp in ns)
     * ARGV[5] = key TTL in seconds (set after successful increment to auto-expire idle keys)
     */
    private static final String SLIDING_WINDOW_SCRIPT = """
            local now = tonumber(ARGV[1])
            local windowMs = tonumber(ARGV[2])
            local maxRequests = tonumber(ARGV[3])
            local memberId = ARGV[4]
            local ttlSeconds = tonumber(ARGV[5])
            local cutoff = now - windowMs
            
            redis.call('ZREMRANGEBYSCORE', KEYS[1], '-inf', cutoff)
            local count = redis.call('ZCARD', KEYS[1])
            
            if count < maxRequests then
                redis.call('ZADD', KEYS[1], now, memberId)
                redis.call('EXPIRE', KEYS[1], ttlSeconds)
                return 1
            else
                return 0
            end
            """;

    private final RedisTemplate<String, String> redisTemplate;

    /**
     * Checks whether the given key is under the rate limit and, if so, records the request.
     *
     * @param key            the rate-limit key (e.g. {@code ratelimit:resend:user@example.com})
     * @param windowSeconds  the sliding window duration in seconds
     * @param maxRequests    the maximum number of allowed requests within the window
     * @return {@code true} if the request is allowed; {@code false} if the limit has been exceeded
     */
    public boolean isAllowed(String key, long windowSeconds, int maxRequests) {
        long nowMs = Instant.now().toEpochMilli();
        long windowMs = windowSeconds * 1_000L;
        long ttlSeconds = windowSeconds + 1L; // keep key alive slightly beyond the window
        String memberId = String.valueOf(System.nanoTime());

        DefaultRedisScript<Long> script = new DefaultRedisScript<>(SLIDING_WINDOW_SCRIPT, Long.class);
        Long result = redisTemplate.execute(
                script,
                List.of(key),
                String.valueOf(nowMs),
                String.valueOf(windowMs),
                String.valueOf(maxRequests),
                memberId,
                String.valueOf(ttlSeconds)
        );

        boolean allowed = result != null && result == 1L;
        if (!allowed) {
            log.debug("Rate limit exceeded: key={}, window={}s, max={}", key, windowSeconds, maxRequests);
        }
        return allowed;
    }

    /**
     * Returns the current request count within the window without recording a new request.
     * Useful for lockout checks (e.g. reading the failed-login counter).
     *
     * @param key           the rate-limit key
     * @param windowSeconds the sliding window duration in seconds
     * @return the number of requests recorded in the current window
     */
    public long currentCount(String key, long windowSeconds) {
        long cutoffMs = Instant.now().toEpochMilli() - (windowSeconds * 1_000L);
        redisTemplate.opsForZSet().removeRangeByScore(key, Double.NEGATIVE_INFINITY, cutoffMs);
        Long count = redisTemplate.opsForZSet().zCard(key);
        return count != null ? count : 0L;
    }

    /**
     * Records a failed event (e.g. failed login attempt) without a rate-limit check.
     * Used for tracking consecutive failures for the account lockout mechanism (FR-015).
     *
     * @param key            the tracking key (e.g. {@code ratelimit:login:{email}})
     * @param windowSeconds  how long to retain the failure record
     */
    public void recordFailure(String key, long windowSeconds) {
        long nowMs = Instant.now().toEpochMilli();
        String memberId = String.valueOf(System.nanoTime());
        redisTemplate.opsForZSet().add(key, memberId, nowMs);
        redisTemplate.expire(key, windowSeconds, java.util.concurrent.TimeUnit.SECONDS);
    }

    /**
     * Resets all records for the given key (e.g. after a successful login).
     *
     * @param key the rate-limit key to clear
     */
    public void reset(String key) {
        redisTemplate.delete(key);
    }
}
