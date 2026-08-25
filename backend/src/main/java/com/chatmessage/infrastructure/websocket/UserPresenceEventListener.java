package com.chatmessage.infrastructure.websocket;

import com.chatmessage.application.presence.PresenceService;
import com.chatmessage.presentation.dto.PresenceSignalDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;
import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserPresenceEventListener {

    private final PresenceService presenceService;
    private final SimpMessagingTemplate messagingTemplate;

    @EventListener
    public void handleSessionConnected(SessionConnectedEvent event) {
        Principal principal = event.getUser();
        if (principal == null || principal.getName() == null) {
            return;
        }

        String userId = principal.getName();
        boolean transitioned = presenceService.userConnected(userId);
        if (transitioned) {
            broadcastPresence(userId, "ONLINE");
        }
    }

    @EventListener
    public void handleSessionDisconnect(SessionDisconnectEvent event) {
        Principal principal = event.getUser();
        if (principal == null || principal.getName() == null) {
            return;
        }

        String userId = principal.getName();
        boolean transitioned = presenceService.userDisconnected(userId);
        if (transitioned) {
            broadcastPresence(userId, "OFFLINE");
        }
    }

    private void broadcastPresence(String userId, String status) {
        PresenceSignalDto signal = PresenceSignalDto.builder()
                .userId(userId)
                .status(status)
                .timestamp(Instant.now())
                .build();

        try {
            messagingTemplate.convertAndSend("/topic/presence", signal);
            log.info("Broadcasted presence event: {} is {}", userId, status);
        } catch (Exception e) {
            log.warn("Failed to broadcast presence event for user {}: {}", userId, e.getMessage());
        }
    }
}
