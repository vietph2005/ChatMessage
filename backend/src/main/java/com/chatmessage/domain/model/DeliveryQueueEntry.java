package com.chatmessage.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "delivery_queue")
@CompoundIndex(name = "recipient_enqueued_idx", def = "{'recipientId': 1, 'enqueuedAt': 1}")
public class DeliveryQueueEntry {

    @Id
    private String id;

    @Indexed(unique = true)
    private String entryId;

    @Indexed
    private String recipientId;

    private String senderId;

    private EncryptedMessagePayload encryptedPayload;

    private int payloadSize;

    // TTL index: auto-deletes 7 days (604800 seconds) after enqueuedAt
    @Indexed(name = "ttl_enqueued_idx", expireAfterSeconds = 604800)
    @Builder.Default
    private Instant enqueuedAt = Instant.now();
}
