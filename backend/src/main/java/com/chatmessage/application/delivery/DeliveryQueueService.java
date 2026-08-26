package com.chatmessage.application.delivery;

import com.chatmessage.domain.model.DeliveryQueueEntry;
import com.chatmessage.domain.model.EncryptedMessagePayload;
import com.chatmessage.domain.repository.DeliveryQueueRepository;
import com.chatmessage.domain.repository.PushNotificationPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeliveryQueueService {

    private final DeliveryQueueRepository deliveryQueueRepository;
    private final PushNotificationPort pushNotificationPort;

    public DeliveryQueueEntry enqueuePayload(EncryptedMessagePayload payload) {
        DeliveryQueueEntry entry = DeliveryQueueEntry.builder()
                .entryId(UUID.randomUUID().toString())
                .recipientId(payload.getRecipientId())
                .senderId(payload.getSenderId())
                .encryptedPayload(payload)
                .payloadSize(payload.getCiphertext() != null ? payload.getCiphertext().length() : 0)
                .enqueuedAt(Instant.now())
                .build();

        DeliveryQueueEntry saved = deliveryQueueRepository.enqueue(entry);
        pushNotificationPort.sendSilentWakeupPush(payload.getRecipientId());
        log.info("Enqueued message {} for offline recipient {}", payload.getPayloadId(), payload.getRecipientId());
        return saved;
    }

    public List<DeliveryQueueEntry> getAndFlushPendingMessages(String recipientId) {
        List<DeliveryQueueEntry> pending = deliveryQueueRepository.findByRecipientIdOrderByEnqueuedAtAsc(recipientId);
        if (!pending.isEmpty()) {
            deliveryQueueRepository.deleteAllByRecipientId(recipientId);
            log.info("Flushed {} pending messages for recipient {}", pending.size(), recipientId);
        }
        return pending;
    }

    public void evictPayload(String payloadId) {
        if (payloadId != null) {
            deliveryQueueRepository.deleteByPayloadId(payloadId);
            log.info("Evicted unsend payload {} from delivery queue", payloadId);
        }
    }
}
