import { stompService } from '../../api/stompClient';
import { cryptoBridge } from '../../crypto/worker/cryptoBridge';
import { cryptoDb, LocalMessageRecord } from '../../crypto/storage/indexedDb';

export class OfflineSyncManager {
  private localUserId: string;

  constructor(localUserId: string) {
    this.localUserId = localUserId;
  }

  setupListeners(onExpiredNotice?: (count: number) => void) {
    // Listen for SESSION_EXPIRED
    stompService.subscribe(`/topic/session.expired.${this.localUserId}`, (data: any) => {
      const count = data.expiredCount || 1;
      if (onExpiredNotice) {
        onExpiredNotice(count);
      }
    });
  }

  async processIncomingPayload(payload: any, remoteUserId: string): Promise<LocalMessageRecord | null> {
    const session = await cryptoDb.getSession(remoteUserId);
    if (!session || !session.ratchetState?.rootKey) {
      console.warn('Cannot decrypt offline message: session missing');
      return null;
    }

    const plaintext = await cryptoBridge.decrypt(
      session.ratchetState.rootKey,
      payload.ciphertext,
      payload.nonce
    );

    const message: LocalMessageRecord = {
      messageId: payload.payloadId,
      conversationKey: `${this.localUserId}:${remoteUserId}`,
      direction: 'RECEIVED',
      plaintextContent: plaintext,
      sequenceNumber: payload.sequenceNumber,
      sentAt: payload.timestamp || new Date().toISOString(),
      receivedAt: new Date().toISOString(),
      deliveryStatus: 'DELIVERED',
    };

    await cryptoDb.saveMessage(message);
    return message;
  }
}
