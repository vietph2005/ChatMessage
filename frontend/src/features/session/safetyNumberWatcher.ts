import { cryptoDb, ConversationSessionRecord } from '../../crypto/storage/indexedDb';

export class SafetyNumberWatcher {
  static async checkSafetyNumberIntegrity(
    remoteUserId: string,
    newCalculatedSafetyNumber: string
  ): Promise<{ changed: boolean; session: ConversationSessionRecord | null }> {
    const session = await cryptoDb.getSession(remoteUserId);
    if (!session) return { changed: false, session: null };

    if (session.safetyNumber !== newCalculatedSafetyNumber) {
      console.warn(`Safety number changed for ${remoteUserId}! Re-verification required.`);
      const updated: ConversationSessionRecord = {
        ...session,
        safetyNumber: newCalculatedSafetyNumber,
        safetyNumberConfirmedAt: null, // Lock input!
        status: 'PENDING_VERIFICATION',
      };
      await cryptoDb.saveSession(updated);
      return { changed: true, session: updated };
    }

    return { changed: false, session };
  }
}
