package com.chatmessage.application.presence;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PresenceServiceTest {

    private PresenceService presenceService;

    @BeforeEach
    void setUp() {
        presenceService = new PresenceService();
    }

    @Test
    @DisplayName("userConnected should mark user ONLINE on first connection")
    void userConnected_firstTime_returnsTrueAndMarksOnline() {
        boolean transitioned = presenceService.userConnected("user-123");

        assertThat(transitioned).isTrue();
        assertThat(presenceService.isUserOnline("user-123")).isTrue();
        assertThat(presenceService.getOnlineUserIds()).containsExactly("user-123");
    }

    @Test
    @DisplayName("userConnected on second connection for same user should not trigger transition")
    void userConnected_secondTime_returnsFalse() {
        presenceService.userConnected("user-123");
        boolean transitioned = presenceService.userConnected("user-123");

        assertThat(transitioned).isFalse();
        assertThat(presenceService.isUserOnline("user-123")).isTrue();
    }

    @Test
    @DisplayName("userDisconnected on single connection should transition user to OFFLINE")
    void userDisconnected_singleConnection_returnsTrueAndMarksOffline() {
        presenceService.userConnected("user-123");
        boolean transitioned = presenceService.userDisconnected("user-123");

        assertThat(transitioned).isTrue();
        assertThat(presenceService.isUserOnline("user-123")).isFalse();
        assertThat(presenceService.getOnlineUserIds()).isEmpty();
    }

    @Test
    @DisplayName("userDisconnected on multi-tab connection should remain ONLINE until last tab disconnects")
    void userDisconnected_multipleConnections_remainsOnlineUntilLast() {
        presenceService.userConnected("user-123");
        presenceService.userConnected("user-123");

        boolean firstDisconnect = presenceService.userDisconnected("user-123");
        assertThat(firstDisconnect).isFalse();
        assertThat(presenceService.isUserOnline("user-123")).isTrue();

        boolean secondDisconnect = presenceService.userDisconnected("user-123");
        assertThat(secondDisconnect).isTrue();
        assertThat(presenceService.isUserOnline("user-123")).isFalse();
    }

    @Test
    @DisplayName("Null or blank userId should be handled safely")
    void handlesNullAndBlankUserIds() {
        assertThat(presenceService.userConnected(null)).isFalse();
        assertThat(presenceService.userConnected("")).isFalse();
        assertThat(presenceService.userDisconnected(null)).isFalse();
        assertThat(presenceService.userDisconnected("")).isFalse();
        assertThat(presenceService.isUserOnline(null)).isFalse();
    }
}
