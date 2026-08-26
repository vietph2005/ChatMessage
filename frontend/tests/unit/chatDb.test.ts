import 'fake-indexeddb/auto';
import { describe, it, expect, beforeEach } from 'vitest';
import { chatDb, LocalMessage } from '../../src/db/chatDb';

describe('chatDb Dexie IndexedDB Store', () => {
  beforeEach(async () => {
    await chatDb.localMessages.clear();
    await chatDb.conversationSessions.clear();
    await chatDb.processedSequences.clear();
  });

  it('stores and retrieves local decrypted messages', async () => {
    const msg: LocalMessage = {
      messageId: 'msg-001',
      conversationKey: 'alice:bob',
      senderId: 'alice',
      recipientId: 'bob',
      direction: 'SENT',
      plaintextContent: 'Hello Bob! E2EE is active.',
      sequenceNumber: 1,
      sentAt: new Date().toISOString(),
      status: 'SENT',
    };

    await chatDb.localMessages.add(msg);

    const retrieved = await chatDb.localMessages.where('messageId').equals('msg-001').first();
    expect(retrieved).toBeDefined();
    expect(retrieved?.plaintextContent).toBe('Hello Bob! E2EE is active.');
    expect(retrieved?.status).toBe('SENT');
  });

  it('updates message status to UNSENT for unsend action', async () => {
    const msg: LocalMessage = {
      messageId: 'msg-002',
      conversationKey: 'alice:bob',
      senderId: 'alice',
      recipientId: 'bob',
      direction: 'SENT',
      plaintextContent: 'Secret message',
      sequenceNumber: 2,
      sentAt: new Date().toISOString(),
      status: 'SENT',
    };

    const id = await chatDb.localMessages.add(msg);
    await chatDb.localMessages.update(id, { status: 'UNSENT' });

    const updated = await chatDb.localMessages.get(id);
    expect(updated?.status).toBe('UNSENT');
  });

  it('marks message as deleted locally for Delete for Me', async () => {
    const msg: LocalMessage = {
      messageId: 'msg-003',
      conversationKey: 'alice:bob',
      senderId: 'alice',
      recipientId: 'bob',
      direction: 'SENT',
      plaintextContent: 'Delete this on my side',
      sequenceNumber: 3,
      sentAt: new Date().toISOString(),
      status: 'SENT',
    };

    const id = await chatDb.localMessages.add(msg);
    await chatDb.localMessages.update(id, { isDeletedLocally: true });

    const visibleMessages = await chatDb.localMessages
      .filter((m) => m.conversationKey === 'alice:bob' && !m.isDeletedLocally)
      .toArray();

    expect(visibleMessages.length).toBe(0);
  });
});
