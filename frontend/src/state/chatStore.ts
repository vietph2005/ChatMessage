import { create } from 'zustand';
import { LocalMessageRecord, cryptoDb } from '../crypto/storage/indexedDb';

interface ChatState {
  activeRecipientId: string | null;
  activeRecipientName: string | null;
  messages: LocalMessageRecord[];
  setActiveRecipient: (userId: string | null, name: string | null) => void;
  loadMessages: (localUserId: string, remoteUserId: string) => Promise<void>;
  addMessage: (message: LocalMessageRecord) => Promise<void>;
  updateMessageStatus: (messageId: string, status: 'SENDING' | 'SENT' | 'DELIVERED' | 'READ') => void;
}

export const useChatStore = create<ChatState>((set) => ({
  activeRecipientId: null,
  activeRecipientName: null,
  messages: [],

  setActiveRecipient: (userId, name) => set({ activeRecipientId: userId, activeRecipientName: name }),

  loadMessages: async (localUserId: string, remoteUserId: string) => {
    const conversationKey = `${localUserId}:${remoteUserId}`;
    const loaded = await cryptoDb.getMessages(conversationKey);
    set({ messages: loaded.sort((a, b) => new Date(a.sentAt).getTime() - new Date(b.sentAt).getTime()) });
  },

  addMessage: async (message: LocalMessageRecord) => {
    await cryptoDb.saveMessage(message);
    set((state) => ({ messages: [...state.messages, message] }));
  },

  updateMessageStatus: (messageId: string, status) => {
    set((state) => ({
      messages: state.messages.map((m) =>
        m.messageId === messageId ? { ...m, deliveryStatus: status } : m
      ),
    }));
  },
}));
