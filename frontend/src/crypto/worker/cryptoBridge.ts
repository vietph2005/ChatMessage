class CryptoBridge {
  private worker: Worker | null = null;
  private pendingRequests = new Map<string, { resolve: (val: any) => void; reject: (err: any) => void }>();

  constructor() {
    if (typeof window !== 'undefined') {
      try {
        this.worker = new Worker(new URL('./cryptoWorker.ts', import.meta.url), { type: 'module' });
        this.worker.onmessage = (e) => {
          const { id, success, result, error } = e.data;
          const pending = this.pendingRequests.get(id);
          if (pending) {
            this.pendingRequests.delete(id);
            if (success) {
              pending.resolve(result);
            } else {
              pending.reject(new Error(error));
            }
          }
        };
      } catch (err) {
        console.warn('Worker initialization fallback or test environment');
      }
    }
  }

  private postAction<T>(action: string, payload?: any): Promise<T> {
    return new Promise((resolve, reject) => {
      const id = Math.random().toString(36).substring(2, 11);
      this.pendingRequests.set(id, { resolve, reject });

      if (this.worker) {
        this.worker.postMessage({ id, action, payload });
      } else {
        // Fallback for direct browser / node / test environments
        reject(new Error('Worker not initialized'));
      }
    });
  }

  async generateKeyPair(): Promise<{ publicKey: string; privateKey: string }> {
    return this.postAction('GENERATE_KEY_PAIR');
  }

  async deriveSharedSecret(privateKey: string, remotePublicKey: string): Promise<string> {
    return this.postAction('DERIVE_SHARED_SECRET', { privateKey, remotePublicKey });
  }

  async encrypt(keyBits: string, plaintext: string): Promise<{ ciphertext: string; nonce: string }> {
    return this.postAction('ENCRYPT', { keyBits, plaintext });
  }

  async decrypt(keyBits: string, ciphertext: string, nonce: string): Promise<string> {
    return this.postAction('DECRYPT', { keyBits, ciphertext, nonce });
  }

  async deriveSafetyNumber(pubKey1: string, pubKey2: string): Promise<string> {
    return this.postAction('SAFETY_NUMBER', { pubKey1, pubKey2 });
  }
}

export const cryptoBridge = new CryptoBridge();
