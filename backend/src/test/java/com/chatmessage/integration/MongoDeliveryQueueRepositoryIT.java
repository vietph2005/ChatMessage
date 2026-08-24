package com.chatmessage.integration;

import com.chatmessage.domain.model.DeliveryQueueEntry;
import com.chatmessage.domain.model.EncryptedMessagePayload;
import com.chatmessage.infrastructure.persistence.MongoDeliveryQueueRepository;
import com.chatmessage.infrastructure.persistence.SpringDataMongoDeliveryQueueRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration Test cho {@link MongoDeliveryQueueRepository} với MongoDB thật.
 * <p>
 * Kiểm tra toàn bộ CRUD thông qua repository adapter, không dùng mock.
 */
class MongoDeliveryQueueRepositoryIT extends AbstractMongoIntegrationTest {

    @Autowired
    private MongoDeliveryQueueRepository deliveryQueueRepository;

    @Autowired
    private SpringDataMongoDeliveryQueueRepository springDataRepo;

    @AfterEach
    void cleanUp() {
        springDataRepo.deleteAll();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // enqueue
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("enqueue: lưu entry vào MongoDB và trả về entry có đầy đủ thông tin")
    void enqueue_shouldPersistEntryToMongoDB() {
        EncryptedMessagePayload payload = buildPayload("msg-001", "alice", "bob");
        DeliveryQueueEntry entry = buildEntry("entry-001", "bob", "alice", payload);

        DeliveryQueueEntry saved = deliveryQueueRepository.enqueue(entry);

        assertThat(saved.getId()).isNotBlank(); // MongoDB đã gán _id
        assertThat(saved.getEntryId()).isEqualTo("entry-001");
        assertThat(saved.getRecipientId()).isEqualTo("bob");
        assertThat(saved.getSenderId()).isEqualTo("alice");
        assertThat(saved.getEncryptedPayload().getPayloadId()).isEqualTo("msg-001");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // findByRecipientIdOrderByEnqueuedAtAsc
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("findByRecipientIdOrderByEnqueuedAtAsc: trả về đúng thứ tự chronological")
    void find_shouldReturnEntriesInChronologicalOrder() {
        Instant earlier = Instant.now().minusSeconds(200);
        Instant later   = Instant.now().minusSeconds(100);

        DeliveryQueueEntry entry1 = buildEntry("entry-old", "bob", "alice",
                buildPayload("msg-old", "alice", "bob"), earlier);
        DeliveryQueueEntry entry2 = buildEntry("entry-new", "bob", "alice",
                buildPayload("msg-new", "alice", "bob"), later);

        // Enqueue ngược thứ tự để đảm bảo sort hoạt động thật sự
        deliveryQueueRepository.enqueue(entry2);
        deliveryQueueRepository.enqueue(entry1);

        List<DeliveryQueueEntry> result = deliveryQueueRepository
                .findByRecipientIdOrderByEnqueuedAtAsc("bob");

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getEntryId()).isEqualTo("entry-old");
        assertThat(result.get(1).getEntryId()).isEqualTo("entry-new");
    }

    @Test
    @DisplayName("findByRecipientIdOrderByEnqueuedAtAsc: chỉ trả về messages của đúng recipient")
    void find_shouldOnlyReturnMessagesForSpecificRecipient() {
        deliveryQueueRepository.enqueue(buildEntry("e-bob", "bob", "alice",
                buildPayload("msg-bob", "alice", "bob")));
        deliveryQueueRepository.enqueue(buildEntry("e-carol", "carol", "alice",
                buildPayload("msg-carol", "alice", "carol")));

        List<DeliveryQueueEntry> bobMessages = deliveryQueueRepository
                .findByRecipientIdOrderByEnqueuedAtAsc("bob");

        assertThat(bobMessages).hasSize(1);
        assertThat(bobMessages.get(0).getEntryId()).isEqualTo("e-bob");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // deleteAllByRecipientId
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("deleteAllByRecipientId: xóa sạch toàn bộ messages của recipient, count = 0")
    void deleteAll_shouldRemoveAllEntriesForRecipient() {
        deliveryQueueRepository.enqueue(buildEntry("e1", "bob", "alice", buildPayload("m1", "alice", "bob")));
        deliveryQueueRepository.enqueue(buildEntry("e2", "bob", "carol", buildPayload("m2", "carol", "bob")));
        deliveryQueueRepository.enqueue(buildEntry("e3", "carol", "alice", buildPayload("m3", "alice", "carol")));

        deliveryQueueRepository.deleteAllByRecipientId("bob");

        assertThat(deliveryQueueRepository.countByRecipientId("bob")).isEqualTo(0);
        // Carol's messages vẫn còn
        assertThat(deliveryQueueRepository.countByRecipientId("carol")).isEqualTo(1);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // countByRecipientId
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("countByRecipientId: đếm đúng số lượng messages sau khi enqueue nhiều")
    void count_shouldReturnCorrectCountAfterMultipleEnqueues() {
        deliveryQueueRepository.enqueue(buildEntry("e-a", "bob", "alice", buildPayload("m-a", "alice", "bob")));
        deliveryQueueRepository.enqueue(buildEntry("e-b", "bob", "carol", buildPayload("m-b", "carol", "bob")));
        deliveryQueueRepository.enqueue(buildEntry("e-c", "bob", "dave",  buildPayload("m-c", "dave",  "bob")));

        assertThat(deliveryQueueRepository.countByRecipientId("bob")).isEqualTo(3);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // deleteByEntryId
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("deleteByEntryId: xóa đúng một entry, không ảnh hưởng entries khác")
    void deleteByEntryId_shouldRemoveOnlyTargetEntry() {
        deliveryQueueRepository.enqueue(buildEntry("target", "bob", "alice", buildPayload("m-target", "alice", "bob")));
        deliveryQueueRepository.enqueue(buildEntry("other",  "bob", "carol", buildPayload("m-other",  "carol", "bob")));

        deliveryQueueRepository.deleteByEntryId("target");

        List<DeliveryQueueEntry> remaining = deliveryQueueRepository
                .findByRecipientIdOrderByEnqueuedAtAsc("bob");
        assertThat(remaining).hasSize(1);
        assertThat(remaining.get(0).getEntryId()).isEqualTo("other");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private DeliveryQueueEntry buildEntry(String entryId, String recipientId, String senderId,
                                          EncryptedMessagePayload payload) {
        return buildEntry(entryId, recipientId, senderId, payload, Instant.now());
    }

    private DeliveryQueueEntry buildEntry(String entryId, String recipientId, String senderId,
                                          EncryptedMessagePayload payload, Instant enqueuedAt) {
        return DeliveryQueueEntry.builder()
                .entryId(entryId)
                .recipientId(recipientId)
                .senderId(senderId)
                .encryptedPayload(payload)
                .payloadSize(payload.getCiphertext() != null ? payload.getCiphertext().length() : 0)
                .enqueuedAt(enqueuedAt)
                .build();
    }

    private EncryptedMessagePayload buildPayload(String payloadId, String senderId, String recipientId) {
        return EncryptedMessagePayload.builder()
                .payloadId(payloadId)
                .senderId(senderId)
                .recipientId(recipientId)
                .ciphertext("opaque-" + UUID.randomUUID())
                .nonce("nonce-" + UUID.randomUUID())
                .ratchetPublicKey("ratchet-key")
                .sequenceNumber(1)
                .protocolVersion("1.0")
                .build();
    }
}
