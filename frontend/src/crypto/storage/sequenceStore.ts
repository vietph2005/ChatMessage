import { cryptoDb } from './indexedDb';

export class SequenceStore {
  async isSequenceProcessed(conversationKey: string, sequenceNumber: number): Promise<boolean> {
    const record = await cryptoDb.getSequences(conversationKey);
    if (!record) return false;
    return record.processedSequences.includes(sequenceNumber);
  }

  async markSequenceProcessed(conversationKey: string, sequenceNumber: number): Promise<void> {
    let record = await cryptoDb.getSequences(conversationKey);
    if (!record) {
      record = {
        conversationKey,
        processedSequences: [sequenceNumber],
        highWaterMark: sequenceNumber,
      };
    } else {
      if (!record.processedSequences.includes(sequenceNumber)) {
        record.processedSequences.push(sequenceNumber);
        record.highWaterMark = Math.max(record.highWaterMark, sequenceNumber);
      }
    }
    await cryptoDb.saveSequences(record);
  }
}

export const sequenceStore = new SequenceStore();
