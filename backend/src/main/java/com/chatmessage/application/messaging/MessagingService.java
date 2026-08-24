package com.chatmessage.application.messaging;

import com.chatmessage.application.delivery.DeliveryQueueService;
import com.chatmessage.domain.model.DeliveryQueueEntry;
import com.chatmessage.domain.model.EncryptedMessagePayload;
import com.chatmessage.domain.model.ReceiptSignal;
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

        boolean isRecipientOnline = userRegistry.getUser(payload.getRecipientId()) != null;

        if (isRecipientOnline) {
            // Forward directly to recipient's topic
            String destination = "/topic/messages." + payload.getRecipientId();
            messagingTemplate.convertAndSend(destination, payload);
        } else {
            // Store in offline MongoDB delivery queue
            deliveryQueueService.enqueuePayload(payload);
        }

        // Send delivery receipt signal to sender
        ReceiptSignal receipt = ReceiptSignal.builder()
                .payloadId(payload.getPayloadId())
                .recipientId(payload.getSenderId())
                .type("DELIVERED")
                .timestamp(Instant.now())
                .build();
        messagingTemplate.convertAndSend("/topic/receipts." + payload.getSenderId(), receipt);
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
}
