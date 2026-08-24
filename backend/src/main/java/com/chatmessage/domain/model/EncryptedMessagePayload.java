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
public class EncryptedMessagePayload {
    private String payloadId;
    private String senderId;
    private String recipientId;
    private String ciphertext;
    private String nonce;
    private String ratchetPublicKey;
    private long sequenceNumber;
    @Builder.Default
    private Instant timestamp = Instant.now();
    @Builder.Default
    private String protocolVersion = "1.0";
}
