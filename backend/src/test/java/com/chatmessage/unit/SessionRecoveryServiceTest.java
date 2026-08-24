package com.chatmessage.unit;

import com.chatmessage.application.session.SessionRecoveryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SessionRecoveryServiceTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private SessionRecoveryService sessionRecoveryService;

    @Test
    @DisplayName("processResyncRequest: route resync event tới topic của target user")
    void processResyncRequest_shouldRouteToTargetUserTopic() {
        SessionRecoveryService.ResyncRequestDto request = SessionRecoveryService.ResyncRequestDto.builder()
                .requesterId("bob-uuid")
                .targetUserId("alice-uuid")
                .failedPayloadId("fail-msg-1")
                .build();

        sessionRecoveryService.processResyncRequest(request);

        verify(messagingTemplate).convertAndSend(
                eq("/topic/session.resync.alice-uuid"),
                eq(request)
        );
    }

    @Test
    @DisplayName("processResyncRequest: destination phải chứa đúng targetUserId của request")
    void processResyncRequest_shouldUseTargetUserIdAsDestinationSuffix() {
        SessionRecoveryService.ResyncRequestDto request = SessionRecoveryService.ResyncRequestDto.builder()
                .requesterId("carol-uuid")
                .targetUserId("dave-uuid")
                .failedPayloadId("fail-msg-2")
                .build();

        sessionRecoveryService.processResyncRequest(request);

        verify(messagingTemplate).convertAndSend(
                eq("/topic/session.resync.dave-uuid"),
                eq(request)
        );
    }
}
