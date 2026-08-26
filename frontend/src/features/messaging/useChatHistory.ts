import { useState, useEffect, useCallback } from 'react';
import { chatDb, LocalMessage } from '../../db/chatDb';
import { stompService } from '../../api/stompClient';

interface UseChatHistoryProps {
  localUserId: string;
  remoteUserId: string;
}

export const useChatHistory = ({ localUserId, remoteUserId }: UseChatHistoryProps) => {
  const [messages, setMessages] = useState<LocalMessage[]>([]);
  const [loading, setLoading] = useState<boolean>(true);

  const conversationKey = `${localUserId}:${remoteUserId}`;
  const reverseKey = `${remoteUserId}:${localUserId}`;

  // Load message history from IndexedDB (< 500ms)
  const reloadHistory = useCallback(async () => {
    if (!localUserId || !remoteUserId) return;
    try {
      const records = await chatDb.localMessages
        .filter(
          (m) =>
            (m.conversationKey === conversationKey || m.conversationKey === reverseKey) &&
            !m.isDeletedLocally
        )
        .sortBy('sentAt');
      setMessages(records);
    } catch (err) {
      console.error('Failed to load chat history from IndexedDB:', err);
    } finally {
      setLoading(false);
    }
  }, [conversationKey, reverseKey, localUserId, remoteUserId]);

  useEffect(() => {
    setLoading(true);
    reloadHistory();
  }, [reloadHistory]);

  // Listen to remote unsend signals
  useEffect(() => {
    if (!localUserId) return;

    const unsubscribe = stompService.subscribe(`/topic/unsend.${localUserId}`, async (signal: any) => {
      if (signal && signal.messageId) {
        const msg = await chatDb.localMessages.where('messageId').equals(signal.messageId).first();
        if (msg && msg.id) {
          await chatDb.localMessages.update(msg.id, { status: 'UNSENT' });
          await reloadHistory();
        }
      }
    });

    return () => {
      unsubscribe();
    };
  }, [localUserId, reloadHistory]);

  const addOrUpdateMessage = useCallback(
    async (msg: Omit<LocalMessage, 'id'>) => {
      try {
        const existing = await chatDb.localMessages.where('messageId').equals(msg.messageId).first();
        if (existing && existing.id) {
          await chatDb.localMessages.update(existing.id, msg);
        } else {
          await chatDb.localMessages.add(msg as LocalMessage);
        }
        await reloadHistory();
      } catch (err) {
        console.error('Failed to save message to IndexedDB:', err);
      }
    },
    [reloadHistory]
  );

  const updateMessageStatus = useCallback(
    async (messageId: string, status: LocalMessage['status']) => {
      try {
        const existing = await chatDb.localMessages.where('messageId').equals(messageId).first();
        if (existing && existing.id) {
          await chatDb.localMessages.update(existing.id, { status });
          await reloadHistory();
        }
      } catch (err) {
        console.error('Failed to update message status:', err);
      }
    },
    [reloadHistory]
  );

  const unsendMessage = useCallback(
    async (messageId: string) => {
      try {
        const existing = await chatDb.localMessages.where('messageId').equals(messageId).first();
        if (existing && existing.id) {
          await chatDb.localMessages.update(existing.id, { status: 'UNSENT' });
          stompService.send('/app/message.unsend', {
            messageId,
            recipientId: remoteUserId,
            timestamp: new Date().toISOString(),
          });
          await reloadHistory();
        }
      } catch (err) {
        console.error('Failed to unsend message:', err);
      }
    },
    [remoteUserId, reloadHistory]
  );

  const deleteForMe = useCallback(
    async (messageId: string) => {
      try {
        const existing = await chatDb.localMessages.where('messageId').equals(messageId).first();
        if (existing && existing.id) {
          await chatDb.localMessages.update(existing.id, { isDeletedLocally: true });
          await reloadHistory();
        }
      } catch (err) {
        console.error('Failed to delete message locally:', err);
      }
    },
    [reloadHistory]
  );

  return {
    messages,
    loading,
    addOrUpdateMessage,
    updateMessageStatus,
    unsendMessage,
    deleteForMe,
    reloadHistory,
  };
};
