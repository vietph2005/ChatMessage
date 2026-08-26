package com.chatmessage.infrastructure.persistence;

import com.chatmessage.domain.model.DeliveryQueueEntry;
import com.chatmessage.domain.repository.DeliveryQueueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class MongoDeliveryQueueRepository implements DeliveryQueueRepository {

    private final SpringDataMongoDeliveryQueueRepository springDataRepo;

    @Override
    public DeliveryQueueEntry enqueue(DeliveryQueueEntry entry) {
        return springDataRepo.save(entry);
    }

    @Override
    public List<DeliveryQueueEntry> findByRecipientIdOrderByEnqueuedAtAsc(String recipientId) {
        return springDataRepo.findByRecipientIdOrderByEnqueuedAtAsc(recipientId);
    }

    @Override
    public void deleteByEntryId(String entryId) {
        springDataRepo.deleteByEntryId(entryId);
    }

    @Override
    public void deleteByPayloadId(String payloadId) {
        springDataRepo.deleteByEncryptedPayload_PayloadId(payloadId);
    }

    @Override
    public void deleteAllByRecipientId(String recipientId) {
        springDataRepo.deleteAllByRecipientId(recipientId);
    }

    @Override
    public long countByRecipientId(String recipientId) {
        return springDataRepo.countByRecipientId(recipientId);
    }
}
