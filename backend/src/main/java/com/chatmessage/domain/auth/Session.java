package com.chatmessage.domain.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Represents an active authenticated session for a ChatMessage user.
 * Stored in Redis as a hash with TTL = 24 hours.
 * A user may have at most 5 concurrent sessions (LRU-evicted on overflow — FR-021).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Session {

    /** Opaque random token (UUID, URL-safe base64). Serves as the Redis key suffix. */
    private String token;

    /** Application-level user ID this session belongs to. */
    private String userId;

    /** UTC timestamp when this session was issued. */
    private Instant createdAt;

    /**
     * UTC timestamp of the last authenticated request.
     * Used as the score in the Redis sorted set for LRU eviction.
     */
    private Instant lastActiveAt;

    /**
     * Optional hint about the originating device (e.g. "Chrome/Windows", "iPhone").
     * Informational only; used in the eviction notification message.
     */
    private String deviceHint;
}
