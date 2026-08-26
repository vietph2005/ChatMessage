package com.chatmessage.infrastructure.persistence;

import com.chatmessage.domain.model.DeliveryQueueEntry;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SpringDataMongoDeliveryQueueRepository extends MongoRepository<DeliveryQueueEntry, String> {
    List<DeliveryQueueEntry> findByRecipientIdOrderByEnqueuedAtAsc(String recipientId);
    void deleteByEntryId(String entryId);
    void deleteByEncryptedPayload_PayloadId(String payloadId);
    void deleteAllByRecipientId(String recipientId);
    long countByRecipientId(String recipientId);
}
