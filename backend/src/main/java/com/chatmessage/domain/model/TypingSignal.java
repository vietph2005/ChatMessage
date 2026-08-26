package com.chatmessage.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TypingSignal {
    private String senderId;
    private String recipientId;
    private boolean isTyping;
    @Builder.Default
    private Instant timestamp = Instant.now();
}
