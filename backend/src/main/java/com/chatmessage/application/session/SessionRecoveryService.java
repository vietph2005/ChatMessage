package com.chatmessage.application.session;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class SessionRecoveryService {

    private final SimpMessagingTemplate messagingTemplate;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResyncRequestDto {
        private String requesterId;
        private String targetUserId;
        private String failedPayloadId;
        @Builder.Default
        private Instant timestamp = Instant.now();
    }

    public void processResyncRequest(ResyncRequestDto request) {
        log.info("Processing session resync request from {} toward {}", request.getRequesterId(), request.getTargetUserId());
        String destination = "/topic/session.resync." + request.getTargetUserId();
        messagingTemplate.convertAndSend(destination, request);
    }
}
