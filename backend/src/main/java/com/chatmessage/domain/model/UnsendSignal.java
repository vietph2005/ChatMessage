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
public class UnsendSignal {
    private String messageId;
    private String senderId;
    private String recipientId;
    @Builder.Default
    private Instant timestamp = Instant.now();
}
