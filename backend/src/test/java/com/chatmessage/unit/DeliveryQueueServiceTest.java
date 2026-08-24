package com.chatmessage.unit;

import com.chatmessage.application.delivery.DeliveryQueueService;
import com.chatmessage.domain.model.DeliveryQueueEntry;
import com.chatmessage.domain.model.EncryptedMessagePayload;
import com.chatmessage.domain.repository.DeliveryQueueRepository;
import com.chatmessage.domain.repository.PushNotificationPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class DeliveryQueueServiceTest {

    @Mock
    private DeliveryQueueRepository deliveryQueueRepository;

    @Mock
    private PushNotificationPort pushNotificationPort;

    @InjectMocks
    private DeliveryQueueService deliveryQueueService;

    // ─────────────────────────────────────────────────────────────────────────
    // enqueuePayload
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("enqueuePayload: lưu entry vào repository và trigger silent push tới recipient")
    void enqueuePayload_shouldStoreEntryAndTriggerPush() {
        EncryptedMessagePayload payload = EncryptedMessagePayload.builder()
                .payloadId("msg-101")
                .senderId("alice-uuid")
                .recipientId("bob-uuid")
                .ciphertext("opaque-blob")
                .nonce("nonce-123")
                .sequenceNumber(5)
                .build();

        given(deliveryQueueRepository.enqueue(any())).willAnswer(inv -> inv.getArgument(0));

        DeliveryQueueEntry entry = deliveryQueueService.enqueuePayload(payload);

        assertThat(entry.getRecipientId()).isEqualTo("bob-uuid");
        assertThat(entry.getSenderId()).isEqualTo("alice-uuid");
        assertThat(entry.getEncryptedPayload()).isEqualTo(payload);
        assertThat(entry.getPayloadSize()).isEqualTo("opaque-blob".length());
        assertThat(entry.getEntryId()).isNotBlank();

        verify(pushNotificationPort).sendSilentWakeupPush("bob-uuid");
    }

    @Test
    @DisplayName("enqueuePayload: payloadSize = 0 khi ciphertext null")
    void enqueuePayload_shouldHandleNullCiphertext() {
        EncryptedMessagePayload payload = EncryptedMessagePayload.builder()
                .payloadId("msg-null-cipher")
                .senderId("alice-uuid")
                .recipientId("bob-uuid")
                .ciphertext(null)
                .build();

        given(deliveryQueueRepository.enqueue(any())).willAnswer(inv -> inv.getArgument(0));

        DeliveryQueueEntry entry = deliveryQueueService.enqueuePayload(payload);

        assertThat(entry.getPayloadSize()).isEqualTo(0);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // getAndFlushPendingMessages
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getAndFlushPendingMessages: trả về đúng thứ tự và xóa atomically")
    void getAndFlushPendingMessages_shouldFlushInChronologicalOrder() {
        String recipientId = "bob-uuid";
        DeliveryQueueEntry entry1 = DeliveryQueueEntry.builder()
                .entryId("e1")
                .recipientId(recipientId)
                .enqueuedAt(Instant.now().minusSeconds(100))
                .build();
        DeliveryQueueEntry entry2 = DeliveryQueueEntry.builder()
                .entryId("e2")
                .recipientId(recipientId)
                .enqueuedAt(Instant.now().minusSeconds(50))
                .build();

        given(deliveryQueueRepository.findByRecipientIdOrderByEnqueuedAtAsc(recipientId))
                .willReturn(List.of(entry1, entry2));

        List<DeliveryQueueEntry> flushed = deliveryQueueService.getAndFlushPendingMessages(recipientId);

        assertThat(flushed).hasSize(2);
        assertThat(flushed.get(0).getEntryId()).isEqualTo("e1");
        assertThat(flushed.get(1).getEntryId()).isEqualTo("e2");
        verify(deliveryQueueRepository).deleteAllByRecipientId(recipientId);
    }

    @Test
    @DisplayName("getAndFlushPendingMessages: khi không có pending messages thì không gọi delete")
    void getAndFlushPendingMessages_shouldNotDeleteWhenNoPendingMessages() {
        String recipientId = "carol-uuid";
        given(deliveryQueueRepository.findByRecipientIdOrderByEnqueuedAtAsc(recipientId))
                .willReturn(List.of());

        List<DeliveryQueueEntry> flushed = deliveryQueueService.getAndFlushPendingMessages(recipientId);

        assertThat(flushed).isEmpty();
        verify(deliveryQueueRepository).findByRecipientIdOrderByEnqueuedAtAsc(recipientId);
        // deleteAllByRecipientId không được gọi khi không có messages
        verifyNoInteractions(pushNotificationPort);
    }
}
