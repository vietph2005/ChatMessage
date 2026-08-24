const DB_NAME = 'chatmessage_e2ee_db';
const DB_VERSION = 1;

export interface ConversationSessionRecord {
  sessionId: string;
  localUserId: string;
  remoteUserId: string;
  safetyNumber: string;
  safetyNumberConfirmedAt: string | null;
  ratchetState: any; // Serialized ratchet state or DH key pairs
  lastSequenceNumberSeen: number;
  establishedAt: string;
  status: 'PENDING_VERIFICATION' | 'ACTIVE' | 'DESYNCED' | 'RECOVERING';
}

export interface ProcessedSequenceRecord {
  conversationKey: string; // "localUserId:remoteUserId"
  processedSequences: number[];
  highWaterMark: number;
}

export interface LocalMessageRecord {
  messageId: string;
  conversationKey: string;
  direction: 'SENT' | 'RECEIVED';
  plaintextContent: string;
  sequenceNumber: number;
  sentAt: string;
  receivedAt: string;
  deliveryStatus: 'SENDING' | 'SENT' | 'DELIVERED' | 'READ';
  isDeletedLocally?: boolean;
}

export interface KeyPairRecord {
  keyId: string; // 'identity', 'signed_prekey', etc.
  publicKey: string;
  privateKey: string;
  createdAt: string;
}

class CryptoDatabase {
  private dbPromise: Promise<IDBDatabase> | null = null;

  private getDB(): Promise<IDBDatabase> {
    if (this.dbPromise) return this.dbPromise;

    this.dbPromise = new Promise((resolve, reject) => {
      const request = indexedDB.open(DB_NAME, DB_VERSION);

      request.onupgradeneeded = (event) => {
        const db = (event.target as IDBOpenDBRequest).result;

        if (!db.objectStoreNames.contains('sessions')) {
          const sessionStore = db.createObjectStore('sessions', { keyPath: 'remoteUserId' });
          sessionStore.createIndex('sessionId', 'sessionId', { unique: true });
        }

        if (!db.objectStoreNames.contains('sequences')) {
          db.createObjectStore('sequences', { keyPath: 'conversationKey' });
        }

        if (!db.objectStoreNames.contains('messages')) {
          const msgStore = db.createObjectStore('messages', { keyPath: 'messageId' });
          msgStore.createIndex('conversationKey', 'conversationKey', { unique: false });
          msgStore.createIndex('sentAt', 'sentAt', { unique: false });
        }

        if (!db.objectStoreNames.contains('keys')) {
          db.createObjectStore('keys', { keyPath: 'keyId' });
        }
      };

      request.onsuccess = () => resolve(request.result);
      request.onerror = () => reject(request.error);
    });

    return this.dbPromise;
  }

  async saveSession(session: ConversationSessionRecord): Promise<void> {
    const db = await this.getDB();
    return new Promise((resolve, reject) => {
      const tx = db.transaction('sessions', 'readwrite');
      const store = tx.objectStore('sessions');
      store.put(session);
      tx.oncomplete = () => resolve();
      tx.onerror = () => reject(tx.error);
    });
  }

  async getSession(remoteUserId: string): Promise<ConversationSessionRecord | null> {
    const db = await this.getDB();
    return new Promise((resolve, reject) => {
      const tx = db.transaction('sessions', 'readonly');
      const store = tx.objectStore('sessions');
      const req = store.get(remoteUserId);
      req.onsuccess = () => resolve(req.result || null);
      req.onerror = () => reject(req.error);
    });
  }

  async deleteSession(remoteUserId: string): Promise<void> {
    const db = await this.getDB();
    return new Promise((resolve, reject) => {
      const tx = db.transaction('sessions', 'readwrite');
      tx.objectStore('sessions').delete(remoteUserId);
      tx.oncomplete = () => resolve();
      tx.onerror = () => reject(tx.error);
    });
  }

  async saveSequences(record: ProcessedSequenceRecord): Promise<void> {
    const db = await this.getDB();
    return new Promise((resolve, reject) => {
      const tx = db.transaction('sequences', 'readwrite');
      tx.objectStore('sequences').put(record);
      tx.oncomplete = () => resolve();
      tx.onerror = () => reject(tx.error);
    });
  }

  async getSequences(conversationKey: string): Promise<ProcessedSequenceRecord | null> {
    const db = await this.getDB();
    return new Promise((resolve, reject) => {
      const tx = db.transaction('sequences', 'readonly');
      const req = tx.objectStore('sequences').get(conversationKey);
      req.onsuccess = () => resolve(req.result || null);
      req.onerror = () => reject(req.error);
    });
  }

  async saveMessage(message: LocalMessageRecord): Promise<void> {
    const db = await this.getDB();
    return new Promise((resolve, reject) => {
      const tx = db.transaction('messages', 'readwrite');
      tx.objectStore('messages').put(message);
      tx.oncomplete = () => resolve();
      tx.onerror = () => reject(tx.error);
    });
  }

  async getMessages(conversationKey: string): Promise<LocalMessageRecord[]> {
    const db = await this.getDB();
    return new Promise((resolve, reject) => {
      const tx = db.transaction('messages', 'readonly');
      const index = tx.objectStore('messages').index('conversationKey');
      const req = index.getAll(conversationKey);
      req.onsuccess = () => resolve(req.result || []);
      req.onerror = () => reject(req.error);
    });
  }

  async saveKey(record: KeyPairRecord): Promise<void> {
    const db = await this.getDB();
    return new Promise((resolve, reject) => {
      const tx = db.transaction('keys', 'readwrite');
      tx.objectStore('keys').put(record);
      tx.oncomplete = () => resolve();
      tx.onerror = () => reject(tx.error);
    });
  }

  async getKey(keyId: string): Promise<KeyPairRecord | null> {
    const db = await this.getDB();
    return new Promise((resolve, reject) => {
      const tx = db.transaction('keys', 'readonly');
      const req = tx.objectStore('keys').get(keyId);
      req.onsuccess = () => resolve(req.result || null);
      req.onerror = () => reject(req.error);
    });
  }
}

export const cryptoDb = new CryptoDatabase();
