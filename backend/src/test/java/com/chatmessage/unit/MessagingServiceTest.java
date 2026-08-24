package com.chatmessage.unit;

import com.chatmessage.application.delivery.DeliveryQueueService;
import com.chatmessage.application.messaging.MessagingService;
import com.chatmessage.domain.model.DeliveryQueueEntry;
import com.chatmessage.domain.model.EncryptedMessagePayload;
import com.chatmessage.domain.model.ReceiptSignal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessagingServiceTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @Mock
    private SimpUserRegistry userRegistry;

    @Mock
    private DeliveryQueueService deliveryQueueService;

    @InjectMocks
    private MessagingService messagingService;

    // ─────────────────────────────────────────────────────────────────────────
    // processOutboundMessage — protocol version guard
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("processOutboundMessage: reject khi protocolVersion là null — không relay, không gửi receipt")
    void processOutboundMessage_shouldRejectNullProtocolVersion() {
        EncryptedMessagePayload payload = EncryptedMessagePayload.builder()
                .payloadId("payload-bad")
                .senderId("alice-uuid")
                .recipientId("bob-uuid")
                .ciphertext("cipher")
                .protocolVersion(null)
                .build();

        messagingService.processOutboundMessage(payload);

        verifyNoInteractions(messagingTemplate, deliveryQueueService, userRegistry);
    }

    @Test
    @DisplayName("processOutboundMessage: reject khi protocolVersion không phải '1.0'")
    void processOutboundMessage_shouldRejectUnsupportedProtocolVersion() {
        EncryptedMessagePayload payload = EncryptedMessagePayload.builder()
                .payloadId("payload-v2")
                .senderId("alice-uuid")
                .recipientId("bob-uuid")
                .ciphertext("cipher")
                .protocolVersion("2.0")
                .build();

        messagingService.processOutboundMessage(payload);

        verifyNoInteractions(messagingTemplate, deliveryQueueService, userRegistry);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // processOutboundMessage — recipient online path
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("processOutboundMessage: relay trực tiếp tới recipient topic và gửi receipt khi recipient online")
    void processOutboundMessage_shouldRelayAndSendReceiptWhenRecipientOnline() {
        EncryptedMessagePayload payload = buildValidPayload("payload-123", "alice-uuid", "bob-uuid");
        given(userRegistry.getUser("bob-uuid")).willReturn(mock(SimpUser.class));

        messagingService.processOutboundMessage(payload);

        verify(messagingTemplate).convertAndSend(eq("/topic/messages.bob-uuid"), eq(payload));
        verifyNoInteractions(deliveryQueueService);

        ArgumentCaptor<ReceiptSignal> receiptCaptor = ArgumentCaptor.forClass(ReceiptSignal.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/receipts.alice-uuid"), receiptCaptor.capture());
        assertThat(receiptCaptor.getValue().getPayloadId()).isEqualTo("payload-123");
        assertThat(receiptCaptor.getValue().getType()).isEqualTo("DELIVERED");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // processOutboundMessage — recipient offline path
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("processOutboundMessage: enqueue khi recipient offline, vẫn gửi receipt cho sender")
    void processOutboundMessage_shouldEnqueueAndSendReceiptWhenRecipientOffline() {
        EncryptedMessagePayload payload = buildValidPayload("payload-456", "alice-uuid", "bob-uuid");
        given(userRegistry.getUser("bob-uuid")).willReturn(null); // offline

        messagingService.processOutboundMessage(payload);

        verify(deliveryQueueService).enqueuePayload(payload);
        // Không relay trực tiếp — chỉ enqueue
        verify(messagingTemplate, never()).convertAndSend(eq("/topic/messages.bob-uuid"), any(Object.class));

        ArgumentCaptor<ReceiptSignal> receiptCaptor = ArgumentCaptor.forClass(ReceiptSignal.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/receipts.alice-uuid"), receiptCaptor.capture());
        assertThat(receiptCaptor.getValue().getType()).isEqualTo("DELIVERED");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // onUserConnected
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("onUserConnected: flush và relay tất cả pending messages khi user kết nối")
    void onUserConnected_shouldFlushAndRelayPendingMessages() {
        String userId = "bob-uuid";
        EncryptedMessagePayload pendingPayload1 = buildValidPayload("pending-1", "alice-uuid", userId);
        EncryptedMessagePayload pendingPayload2 = buildValidPayload("pending-2", "carol-uuid", userId);

        DeliveryQueueEntry entry1 = DeliveryQueueEntry.builder()
                .entryId("e1").recipientId(userId).encryptedPayload(pendingPayload1).build();
        DeliveryQueueEntry entry2 = DeliveryQueueEntry.builder()
                .entryId("e2").recipientId(userId).encryptedPayload(pendingPayload2).build();

        given(deliveryQueueService.getAndFlushPendingMessages(userId)).willReturn(List.of(entry1, entry2));

        messagingService.onUserConnected(userId);

        verify(messagingTemplate).convertAndSend("/topic/messages.bob-uuid", pendingPayload1);
        verify(messagingTemplate).convertAndSend("/topic/messages.bob-uuid", pendingPayload2);
    }

    @Test
    @DisplayName("onUserConnected: không gửi gì khi không có pending messages")
    void onUserConnected_shouldDoNothingWhenNoPendingMessages() {
        String userId = "carol-uuid";
        given(deliveryQueueService.getAndFlushPendingMessages(userId)).willReturn(List.of());

        messagingService.onUserConnected(userId);

        verifyNoInteractions(messagingTemplate);
    }

    @Test
    @DisplayName("onUserConnected: bỏ qua entry có encryptedPayload null")
    void onUserConnected_shouldSkipEntriesWithNullPayload() {
        String userId = "dave-uuid";
        DeliveryQueueEntry entryWithNullPayload = DeliveryQueueEntry.builder()
                .entryId("e-null").recipientId(userId).encryptedPayload(null).build();

        given(deliveryQueueService.getAndFlushPendingMessages(userId)).willReturn(List.of(entryWithNullPayload));

        messagingService.onUserConnected(userId);

        verifyNoInteractions(messagingTemplate);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // processReceipt
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("processReceipt: forward receipt tới đúng topic khi recipientId hợp lệ")
    void processReceipt_shouldForwardToRecipientTopic() {
        ReceiptSignal receipt = ReceiptSignal.builder()
                .payloadId("payload-789")
                .recipientId("alice-uuid")
                .type("READ")
                .timestamp(Instant.now())
                .build();

        messagingService.processReceipt(receipt);

        verify(messagingTemplate).convertAndSend("/topic/receipts.alice-uuid", receipt);
    }

    @Test
    @DisplayName("processReceipt: không gửi khi recipientId là null")
    void processReceipt_shouldNotSendWhenRecipientIdIsNull() {
        ReceiptSignal receipt = ReceiptSignal.builder()
                .payloadId("payload-null-recipient")
                .recipientId(null)
                .type("DELIVERED")
                .timestamp(Instant.now())
                .build();

        messagingService.processReceipt(receipt);

        verifyNoInteractions(messagingTemplate);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private EncryptedMessagePayload buildValidPayload(String payloadId, String senderId, String recipientId) {
        return EncryptedMessagePayload.builder()
                .payloadId(payloadId)
                .senderId(senderId)
                .recipientId(recipientId)
                .ciphertext("opaque-ciphertext")
                .nonce("nonce-base64")
                .ratchetPublicKey("ratchet-key")
                .sequenceNumber(1)
                .timestamp(Instant.now())
                .protocolVersion("1.0")
                .build();
    }
}
