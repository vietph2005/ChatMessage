package com.chatmessage.unit.auth;

import com.chatmessage.application.auth.SessionService;
import com.chatmessage.domain.auth.Session;
import com.chatmessage.infrastructure.session.RedisSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SessionServiceTest {

    @Mock
    private RedisSessionRepository sessionRepository;

    private SessionService sessionService;

    @BeforeEach
    void setUp() {
        sessionService = new SessionService(sessionRepository);
    }

    @Test
    @DisplayName("Creating session when user has < 5 sessions does not evict (FR-021)")
    void createSession_underLimit_shouldNotEvict() {
        given(sessionRepository.save(any(Session.class))).willReturn("");

        SessionService.SessionCreationResult result = sessionService.createSession("user-1", "Chrome");

        assertThat(result.hasEviction()).isFalse();
        assertThat(result.evictedToken()).isNull();
        assertThat(result.session().getUserId()).isEqualTo("user-1");
    }

    @Test
    @DisplayName("Creating 6th session evicts least-recently-active session (FR-021 / T091)")
    void sixthSession_shouldEvictLeastRecentlyActiveSession() {
        String evictedOldToken = "token-1-oldest";
        given(sessionRepository.save(any(Session.class))).willReturn(evictedOldToken);

        SessionService.SessionCreationResult result = sessionService.createSession("user-1", "Safari/iOS");

        assertThat(result.hasEviction()).isTrue();
        assertThat(result.evictedToken()).isEqualTo(evictedOldToken);
    }

    @Test
    @DisplayName("Invalidate all sessions for user clears active sessions")
    void invalidateAllSessions_shouldCallRepository() {
        sessionService.invalidateAllSessions("user-123");
        verify(sessionRepository).deleteAllForUser("user-123");
    }
}
