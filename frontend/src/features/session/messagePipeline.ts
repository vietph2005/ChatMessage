import { sequenceStore } from '../../crypto/storage/sequenceStore';
import { DoubleRatchet } from '../../crypto/doubleRatchet';
import { cryptoBridge } from '../../crypto/worker/cryptoBridge';
import { cryptoDb, ConversationSessionRecord, LocalMessageRecord } from '../../crypto/storage/indexedDb';

export class MessagePipeline {
  static async processIncomingMessage(
    localUserId: string,
    payload: any
  ): Promise<{ message: LocalMessageRecord | null; isDuplicate: boolean }> {
    const conversationKey = `${localUserId}:${payload.senderId}`;

    // 1. Check sequence deduplication BEFORE decryption (FR-014)
    const isDuplicate = await sequenceStore.isSequenceProcessed(conversationKey, payload.sequenceNumber);
    if (isDuplicate) {
      console.warn(`[De-dup] Duplicate sequence ${payload.sequenceNumber} received. Discarded silently.`);
      return { message: null, isDuplicate: true };
    }

    // 2. Fetch session
    const session = await cryptoDb.getSession(payload.senderId);
    if (!session || !session.ratchetState?.rootKey) {
      throw new Error('DECRYPT_NO_SESSION');
    }

    // 3. Step receiving ratchet
    const { updatedState, messageKey } = await DoubleRatchet.stepReceiving(
      session.ratchetState,
      payload.sequenceNumber
    );

    // 4. Decrypt ciphertext
    const plaintext = await cryptoBridge.decrypt(messageKey, payload.ciphertext, payload.nonce);

    // 5. Mark sequence as processed
    await sequenceStore.markSequenceProcessed(conversationKey, payload.sequenceNumber);

    // 6. Update session ratchet state in IndexedDB
    const updatedSession: ConversationSessionRecord = {
      ...session,
      ratchetState: updatedState,
      lastSequenceNumberSeen: Math.max(session.lastSequenceNumberSeen || 0, payload.sequenceNumber),
    };
    await cryptoDb.saveSession(updatedSession);

    // 7. Save and return LocalMessage
    const localMsg: LocalMessageRecord = {
      messageId: payload.payloadId,
      conversationKey,
      direction: 'RECEIVED',
      plaintextContent: plaintext,
      sequenceNumber: payload.sequenceNumber,
      sentAt: payload.timestamp || new Date().toISOString(),
      receivedAt: new Date().toISOString(),
      deliveryStatus: 'DELIVERED',
    };

    await cryptoDb.saveMessage(localMsg);

    return { message: localMsg, isDuplicate: false };
  }
}
