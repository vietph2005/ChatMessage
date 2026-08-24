package com.chatmessage.application.prekey;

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
public class PrekeyMonitorService {

    private final SimpMessagingTemplate messagingTemplate;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PrekeysLowEvent {
        @Builder.Default
        private String event = "PREKEYS_LOW";
        private int currentPoolSize;
        @Builder.Default
        private int recommendedBatchSize = 100;
        @Builder.Default
        private Instant timestamp = Instant.now();
    }

    public void checkAndNotifyIfLow(String userId, int currentPoolSize) {
        if (currentPoolSize <= 0) {
            log.warn("User {} prekey pool exhausted (poolSize={}). Emitting PREKEYS_LOW event.", userId, currentPoolSize);
            PrekeysLowEvent event = PrekeysLowEvent.builder()
                    .currentPoolSize(currentPoolSize)
                    .recommendedBatchSize(100)
                    .timestamp(Instant.now())
                    .build();

            messagingTemplate.convertAndSend("/topic/prekeys.low." + userId, event);
        }
    }
}
