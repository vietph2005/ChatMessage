import { httpClient } from '../../api/httpClient';
import { cryptoBridge } from '../../crypto/worker/cryptoBridge';
import { cryptoDb, KeyPairRecord } from '../../crypto/storage/indexedDb';
import { PrekeyGenerator, OTPKeyDto } from '../../crypto/prekeyGenerator';

export async function ensurePrekeysInitialized(localUserId: string): Promise<void> {
  if (!localUserId) return;

  try {
    // 1. Check or create local Identity key
    let identityKey = await cryptoDb.getKey('identity');
    if (!identityKey) {
      const generatedIdentity = await cryptoBridge.generateKeyPair();
      identityKey = {
        keyId: 'identity',
        publicKey: generatedIdentity.publicKey,
        privateKey: generatedIdentity.privateKey,
        createdAt: new Date().toISOString(),
      };
      await cryptoDb.saveKey(identityKey);
    }

    // 2. Check or create local Signed Prekey
    let signedPrekey = await cryptoDb.getKey('signed_prekey');
    if (!signedPrekey) {
      const generatedSigned = await cryptoBridge.generateKeyPair();
      signedPrekey = {
        keyId: 'signed_prekey',
        publicKey: generatedSigned.publicKey,
        privateKey: generatedSigned.privateKey,
        createdAt: new Date().toISOString(),
      };
      await cryptoDb.saveKey(signedPrekey);
    }

    // 3. Generate a batch of One-Time Prekeys (OTP)
    const otpKeys: OTPKeyDto[] = await PrekeyGenerator.generateBatch(10, 1);

    // 4. Upload prekey initialization bundle to backend
    await httpClient.post('/prekeys/init', {
      identityPublicKey: identityKey.publicKey,
      signedPrekey: {
        id: 1,
        publicKey: signedPrekey.publicKey,
        signature: 'sig_' + identityKey.publicKey.substring(0, 16),
      },
      oneTimePrekeys: otpKeys,
    });

    console.log('[E2EE] Prekeys bundle initialized and synced with server for userId:', localUserId);
  } catch (error) {
    console.warn('[E2EE] Prekey auto-init skipped or failed:', error);
  }
}
