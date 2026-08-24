import { httpClient } from '../api/httpClient';
import { cryptoBridge } from './worker/cryptoBridge';
import { cryptoDb, ConversationSessionRecord } from './storage/indexedDb';
import { computeSafetyNumber } from './safetyNumber';

export interface PrekeyBundleDto {
  userId: string;
  identityPublicKey: string;
  signedPrekey: {
    id: number;
    publicKey: string;
    signature: string;
  };
  oneTimePrekey: {
    id: number;
    publicKey: string;
  } | null;
}

export async function initiateSession(localUserId: string, remoteUserId: string): Promise<ConversationSessionRecord> {
  // Check if session already exists in IndexedDB
  const existingSession = await cryptoDb.getSession(remoteUserId);
  if (existingSession && existingSession.status !== 'DESYNCED') {
    return existingSession;
  }

  // 1. Fetch remote user's prekey bundle
  const response = await httpClient.get<PrekeyBundleDto>(`/prekeys/${remoteUserId}`);
  const bundle = response.data;

  // 2. Get or generate local identity key
  let localIdentity = await cryptoDb.getKey('identity');
  if (!localIdentity) {
    const generated = await cryptoBridge.generateKeyPair();
    localIdentity = {
      keyId: 'identity',
      publicKey: generated.publicKey,
      privateKey: generated.privateKey,
      createdAt: new Date().toISOString(),
    };
    await cryptoDb.saveKey(localIdentity);
  }

  // 3. Derive primary shared secret (DH between local identity and remote signed prekey)
  const sharedSecret = await cryptoBridge.deriveSharedSecret(
    localIdentity.privateKey,
    bundle.signedPrekey.publicKey
  );

  // 4. Derive safety number
  const safetyNumber = await computeSafetyNumber(localIdentity.publicKey, bundle.identityPublicKey);

  // 5. Build session record
  const session: ConversationSessionRecord = {
    sessionId: crypto.randomUUID ? crypto.randomUUID() : Math.random().toString(36).substring(2),
    localUserId,
    remoteUserId,
    safetyNumber,
    safetyNumberConfirmedAt: null, // Blocks input until confirmed!
    ratchetState: {
      rootKey: sharedSecret,
      currentStep: 1,
    },
    lastSequenceNumberSeen: 0,
    establishedAt: new Date().toISOString(),
    status: 'PENDING_VERIFICATION',
  };

  await cryptoDb.saveSession(session);
  return session;
}
