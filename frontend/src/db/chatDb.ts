import Dexie, { Table } from 'dexie';

export interface LocalMessage {
  id?: number;
  messageId: string;
  conversationKey: string; // "localUserId:remoteUserId"
  senderId: string;
  recipientId: string;
  direction: 'SENT' | 'RECEIVED';
  plaintextContent: string;
  sequenceNumber: number;
  sentAt: string; // ISO string
  receivedAt?: string;
  status: 'SENDING' | 'SENT' | 'DELIVERED' | 'READ' | 'UNSENT';
  isDeletedLocally?: boolean;
}

export interface ConversationSessionRecord {
  sessionId: string;
  localUserId: string;
  remoteUserId: string;
  ratchetState: string; // base64 or JSON serialized
  lastSequenceNumberSeen: number;
  establishedAt: string;
  status: 'ACTIVE' | 'DESYNCED' | 'RECOVERING';
}

export interface ProcessedSequenceRecord {
  conversationKey: string;
  processedSequences: number[];
  highWaterMark: number;
}

export class ChatDatabase extends Dexie {
  localMessages!: Table<LocalMessage, number>;
  conversationSessions!: Table<ConversationSessionRecord, string>;
  processedSequences!: Table<ProcessedSequenceRecord, string>;

  constructor() {
    super('ChatMessageE2EEDb');
    this.version(1).stores({
      localMessages: '++id, messageId, conversationKey, senderId, recipientId, sentAt, status, isDeletedLocally',
      conversationSessions: 'sessionId, remoteUserId, [localUserId+remoteUserId]',
      processedSequences: 'conversationKey',
    });
  }
}

export const chatDb = new ChatDatabase();
