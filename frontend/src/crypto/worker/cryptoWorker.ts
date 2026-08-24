// Web Worker for Cryptographic Operations (SubtleCrypto & X3DH / AES-GCM)

function arrayBufferToBase64(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer);
  let binary = '';
  for (let i = 0; i < bytes.byteLength; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary);
}

function base64ToArrayBuffer(base64: string): ArrayBuffer {
  const binaryString = atob(base64);
  const bytes = new Uint8Array(binaryString.length);
  for (let i = 0; i < binaryString.length; i++) {
    bytes[i] = binaryString.charCodeAt(i);
  }
  return bytes.buffer;
}

// Generate ECDH Key Pair
async function generateKeyPair(): Promise<{ publicKey: string; privateKey: string }> {
  const keyPair = await crypto.subtle.generateKey(
    { name: 'ECDH', namedCurve: 'P-256' },
    true,
    ['deriveKey', 'deriveBits']
  );

  const exportedPublic = await crypto.subtle.exportKey('raw', keyPair.publicKey);
  const exportedPrivate = await crypto.subtle.exportKey('pkcs8', keyPair.privateKey);

  return {
    publicKey: arrayBufferToBase64(exportedPublic),
    privateKey: arrayBufferToBase64(exportedPrivate),
  };
}

// Derive Shared Secret via ECDH
async function deriveSharedSecret(privateKeyBase64: string, remotePublicKeyBase64: string): Promise<ArrayBuffer> {
  const privateKey = await crypto.subtle.importKey(
    'pkcs8',
    base64ToArrayBuffer(privateKeyBase64),
    { name: 'ECDH', namedCurve: 'P-256' },
    false,
    ['deriveBits']
  );

  const remotePublicKey = await crypto.subtle.importKey(
    'raw',
    base64ToArrayBuffer(remotePublicKeyBase64),
    { name: 'ECDH', namedCurve: 'P-256' },
    false,
    []
  );

  return crypto.subtle.deriveBits(
    { name: 'ECDH', public: remotePublicKey },
    privateKey,
    256
  );
}

// AES-256-GCM Encrypt
async function encryptMessage(keyBits: ArrayBuffer, plaintext: string): Promise<{ ciphertext: string; nonce: string }> {
  const aesKey = await crypto.subtle.importKey(
    'raw',
    keyBits,
    { name: 'AES-GCM' },
    false,
    ['encrypt']
  );

  const nonce = crypto.getRandomValues(new Uint8Array(12));
  const encodedPlaintext = new TextEncoder().encode(plaintext);

  const ciphertextBuffer = await crypto.subtle.encrypt(
    { name: 'AES-GCM', iv: nonce },
    aesKey,
    encodedPlaintext
  );

  return {
    ciphertext: arrayBufferToBase64(ciphertextBuffer),
    nonce: arrayBufferToBase64(nonce.buffer),
  };
}

// AES-256-GCM Decrypt
async function decryptMessage(keyBits: ArrayBuffer, ciphertextBase64: string, nonceBase64: string): Promise<string> {
  const aesKey = await crypto.subtle.importKey(
    'raw',
    keyBits,
    { name: 'AES-GCM' },
    false,
    ['decrypt']
  );

  const ciphertext = base64ToArrayBuffer(ciphertextBase64);
  const nonce = base64ToArrayBuffer(nonceBase64);

  const decryptedBuffer = await crypto.subtle.decrypt(
    { name: 'AES-GCM', iv: new Uint8Array(nonce) },
    aesKey,
    ciphertext
  );

  return new TextDecoder().decode(decryptedBuffer);
}

// Derive Safety Number (SHA-512)
async function deriveSafetyNumber(pubKey1: string, pubKey2: string): Promise<string> {
  const sorted = [pubKey1, pubKey2].sort();
  const concatenated = new TextEncoder().encode(sorted[0] + ':' + sorted[1]);
  const hashBuffer = await crypto.subtle.digest('SHA-512', concatenated);
  const hashArray = new Uint8Array(hashBuffer);

  // Group 30 bytes into 6 groups of 5-digit numbers (or 12 groups of 5 digits)
  let digits = '';
  for (let i = 0; i < 30; i += 2) {
    const val = ((hashArray[i] << 8) | hashArray[i + 1]) % 100000;
    digits += val.toString().padStart(5, '0');
  }

  // Format as groups of 5 digits
  return digits.match(/.{1,5}/g)?.join(' ') || digits;
}

self.onmessage = async (e: MessageEvent) => {
  const { id, action, payload } = e.data;

  try {
    let result: any;
    switch (action) {
      case 'GENERATE_KEY_PAIR':
        result = await generateKeyPair();
        break;
      case 'DERIVE_SHARED_SECRET':
        const secret = await deriveSharedSecret(payload.privateKey, payload.remotePublicKey);
        result = arrayBufferToBase64(secret);
        break;
      case 'ENCRYPT':
        result = await encryptMessage(base64ToArrayBuffer(payload.keyBits), payload.plaintext);
        break;
      case 'DECRYPT':
        result = await decryptMessage(base64ToArrayBuffer(payload.keyBits), payload.ciphertext, payload.nonce);
        break;
      case 'SAFETY_NUMBER':
        result = await deriveSafetyNumber(payload.pubKey1, payload.pubKey2);
        break;
      default:
        throw new Error(`Unknown action: ${action}`);
    }
    self.postMessage({ id, success: true, result });
  } catch (error: any) {
    self.postMessage({ id, success: false, error: error.message || 'Crypto error' });
  }
};
