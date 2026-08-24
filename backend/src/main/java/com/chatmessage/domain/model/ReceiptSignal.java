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
public class ReceiptSignal {
    private String payloadId;
    private String recipientId; // Target user to receive receipt
    private String type; // "DELIVERED" | "READ"
    @Builder.Default
    private Instant timestamp = Instant.now();
}
