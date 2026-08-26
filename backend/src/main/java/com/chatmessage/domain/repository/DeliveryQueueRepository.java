package com.chatmessage.domain.repository;

import com.chatmessage.domain.model.DeliveryQueueEntry;

import java.util.List;

public interface DeliveryQueueRepository {
    DeliveryQueueEntry enqueue(DeliveryQueueEntry entry);
    List<DeliveryQueueEntry> findByRecipientIdOrderByEnqueuedAtAsc(String recipientId);
    void deleteByEntryId(String entryId);
    void deleteByPayloadId(String payloadId);
    void deleteAllByRecipientId(String recipientId);
    long countByRecipientId(String recipientId);
}
