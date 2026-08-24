package com.chatmessage.unit.auth;

import com.chatmessage.infrastructure.ratelimit.RedisRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RedisRateLimiterTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private ZSetOperations<String, String> zSetOperations;

    private RedisRateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter = new RedisRateLimiter(redisTemplate);
    }

    @Test
    @DisplayName("isAllowed returns true when Lua script returns 1 (under limit)")
    void isAllowed_underLimit_shouldReturnTrue() {
        given(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any(), any(), any(), any()))
                .willReturn(1L);

        boolean allowed = rateLimiter.isAllowed("ratelimit:resend:bob@example.com", 600, 3);
        assertThat(allowed).isTrue();
    }

    @Test
    @DisplayName("isAllowed returns false when Lua script returns 0 (limit reached - T090)")
    void isAllowed_aboveLimit_shouldReturnFalse() {
        given(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any(), any(), any(), any()))
                .willReturn(0L);

        boolean allowed = rateLimiter.isAllowed("ratelimit:resend:bob@example.com", 600, 3);
        assertThat(allowed).isFalse();
    }

    @Test
    @DisplayName("reset deletes the key in Redis")
    void reset_shouldDeleteKey() {
        rateLimiter.reset("ratelimit:key");
        verify(redisTemplate).delete("ratelimit:key");
    }
}
