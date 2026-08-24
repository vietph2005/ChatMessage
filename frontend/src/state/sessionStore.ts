import { create } from 'zustand';
import { ConversationSessionRecord, cryptoDb } from '../crypto/storage/indexedDb';

interface SessionState {
  currentSession: ConversationSessionRecord | null;
  setCurrentSession: (session: ConversationSessionRecord | null) => void;
  confirmSafetyNumber: (remoteUserId: string) => Promise<void>;
  loadSession: (remoteUserId: string) => Promise<ConversationSessionRecord | null>;
}

export const useSessionStore = create<SessionState>((set, get) => ({
  currentSession: null,

  setCurrentSession: (session) => set({ currentSession: session }),

  confirmSafetyNumber: async (remoteUserId: string) => {
    const session = get().currentSession;
    if (session && session.remoteUserId === remoteUserId) {
      const updated: ConversationSessionRecord = {
        ...session,
        safetyNumberConfirmedAt: new Date().toISOString(),
        status: 'ACTIVE',
      };
      await cryptoDb.saveSession(updated);
      set({ currentSession: updated });
    }
  },

  loadSession: async (remoteUserId: string) => {
    const session = await cryptoDb.getSession(remoteUserId);
    set({ currentSession: session });
    return session;
  },
}));
