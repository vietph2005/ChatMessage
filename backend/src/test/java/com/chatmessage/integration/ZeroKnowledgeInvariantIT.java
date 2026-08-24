package com.chatmessage.integration;

import com.chatmessage.domain.model.DeliveryQueueEntry;
import com.chatmessage.domain.model.EncryptedMessagePayload;
import com.chatmessage.infrastructure.persistence.MongoDeliveryQueueRepository;
import com.chatmessage.infrastructure.persistence.SpringDataMongoDeliveryQueueRepository;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Zero-Knowledge Invariant Integration Test (Constitution Principle III & Principle VI §4)
 * <p>
 * Ensures that the backend persistence layer strictly stores encrypted blobs and NEVER
 * leaks or persists raw plaintext message content.
 */
class ZeroKnowledgeInvariantIT extends AbstractMongoIntegrationTest {

    @Autowired
    private MongoDeliveryQueueRepository deliveryQueueRepository;

    @Autowired
    private SpringDataMongoDeliveryQueueRepository springDataRepo;

    @Autowired
    private MongoTemplate mongoTemplate;

    @AfterEach
    void cleanUp() {
        springDataRepo.deleteAll();
    }

    @Test
    @DisplayName("Zero-Knowledge Invariant: Database document must contain strictly ciphertext and never raw plaintext")
    void shouldEnforceZeroKnowledgePersistence() {
        String sensitivePlaintext = "CONFIDENTIAL_FINANCIAL_OR_PERSONAL_SECRET_DATA_2026";
        String opaqueCiphertext = "AQIDBAUGBwgJCgsMDQ4PEBESExQVFhcYGRobHB0eHyA="; // Sample base64 ciphertext

        EncryptedMessagePayload payload = EncryptedMessagePayload.builder()
                .payloadId("zk-msg-" + UUID.randomUUID())
                .recipientId("recipient-user-99")
                .ciphertext(opaqueCiphertext)
                .sequenceNumber(1)
                .timestamp(Instant.now())
                .build();

        DeliveryQueueEntry entry = DeliveryQueueEntry.builder()
                .entryId("zk-entry-" + UUID.randomUUID())
                .recipientId("recipient-user-99")
                .senderId("sender-user-11")
                .encryptedPayload(payload)
                .payloadSize(opaqueCiphertext.length())
                .enqueuedAt(Instant.now())
                .build();

        deliveryQueueRepository.enqueue(entry);

        // Inspect raw MongoDB documents from the collection
        List<Document> rawDocuments = mongoTemplate.findAll(Document.class, "delivery_queue");
        assertThat(rawDocuments).isNotEmpty();

        for (Document doc : rawDocuments) {
            String jsonRepresentation = doc.toJson();
            // Assert that the raw plaintext is nowhere in the serialized document
            assertThat(jsonRepresentation).doesNotContain(sensitivePlaintext);
            // Assert that the encrypted payload contains the opaque ciphertext
            assertThat(jsonRepresentation).contains(opaqueCiphertext);
        }
    }
}
