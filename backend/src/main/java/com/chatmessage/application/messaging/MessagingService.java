package com.chatmessage.application.messaging;

import com.chatmessage.application.delivery.DeliveryQueueService;
import com.chatmessage.domain.model.DeliveryQueueEntry;
import com.chatmessage.domain.model.EncryptedMessagePayload;
import com.chatmessage.domain.model.ReceiptSignal;
import com.chatmessage.domain.model.TypingSignal;
import com.chatmessage.domain.model.UnsendSignal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class MessagingService {

    private final SimpMessagingTemplate messagingTemplate;
    private final SimpUserRegistry userRegistry;
    private final DeliveryQueueService deliveryQueueService;

    public void processOutboundMessage(EncryptedMessagePayload payload) {
        if (payload.getProtocolVersion() == null || !payload.getProtocolVersion().equals("1.0")) {
            log.warn("Rejected payload {} with invalid protocol version {}", payload.getPayloadId(), payload.getProtocolVersion());
            return;
        }

        log.info("Processing outbound message from {} to {}", payload.getSenderId(), payload.getRecipientId());

        // Always broadcast directly to the recipient's STOMP topic
        String destination = "/topic/messages." + payload.getRecipientId();
        messagingTemplate.convertAndSend(destination, payload);

        // Check if recipient is online in user registry; if not, persist in offline queue
        boolean isRecipientOnline = userRegistry.getUser(payload.getRecipientId()) != null;
        if (!isRecipientOnline) {
            deliveryQueueService.enqueuePayload(payload);
        }

        // Send delivery receipt signal to sender
        if (payload.getSenderId() != null) {
            ReceiptSignal receipt = ReceiptSignal.builder()
                    .payloadId(payload.getPayloadId())
                    .recipientId(payload.getSenderId())
                    .type("DELIVERED")
                    .timestamp(Instant.now())
                    .build();
            messagingTemplate.convertAndSend("/topic/receipts." + payload.getSenderId(), receipt);
        }
    }

    public void onUserConnected(String userId) {
        List<DeliveryQueueEntry> flushed = deliveryQueueService.getAndFlushPendingMessages(userId);
        for (DeliveryQueueEntry entry : flushed) {
            if (entry.getEncryptedPayload() != null) {
                messagingTemplate.convertAndSend("/topic/messages." + userId, entry.getEncryptedPayload());
            }
        }
    }

    public void processReceipt(ReceiptSignal receipt) {
        if (receipt.getRecipientId() != null) {
            messagingTemplate.convertAndSend("/topic/receipts." + receipt.getRecipientId(), receipt);
        }
    }

    public void processUnsend(UnsendSignal signal) {
        if (signal.getMessageId() != null) {
            deliveryQueueService.evictPayload(signal.getMessageId());
        }
        if (signal.getRecipientId() != null) {
            messagingTemplate.convertAndSend("/topic/unsend." + signal.getRecipientId(), signal);
        }
    }

    public void processTyping(TypingSignal signal) {
        if (signal.getRecipientId() != null) {
            messagingTemplate.convertAndSend("/topic/typing." + signal.getRecipientId(), signal);
        }
    }
}
