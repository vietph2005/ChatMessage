import { describe, it, expect } from 'vitest';
import { DoubleRatchet } from '../../src/crypto/doubleRatchet';

describe('Cryptographic Test Vectors & Invariants (Constitution VI §4)', () => {
  const FIXED_ROOT_KEY = 'test-vector-root-key-hex-00112233445566778899aabbccddeeff';

  it('DoubleRatchet KDF derives deterministic test vectors for sequential sending steps', async () => {
    let state = await DoubleRatchet.initialize(FIXED_ROOT_KEY);

    // Step 1
    const step1 = await DoubleRatchet.stepSending(state);
    expect(step1.sequenceNumber).toBe(1);
    expect(typeof step1.messageKey).toBe('string');
    expect(step1.messageKey.length).toBeGreaterThan(0);
    expect(step1.updatedState.currentSendingStep).toBe(1);

    // Step 2
    const step2 = await DoubleRatchet.stepSending(step1.updatedState);
    expect(step2.sequenceNumber).toBe(2);
    expect(step2.messageKey).not.toEqual(step1.messageKey);
    expect(step2.updatedState.currentSendingStep).toBe(2);

    // Consistency check: running step 1 again on the initial state yields the exact same messageKey
    const replayStep1 = await DoubleRatchet.stepSending(state);
    expect(replayStep1.messageKey).toEqual(step1.messageKey);
    expect(replayStep1.updatedState.sendingChainKey).toEqual(step1.updatedState.sendingChainKey);
  });

  it('DoubleRatchet receiving chain mirrors sending chain message keys', async () => {
    // When Alice sends to Bob with matching initial root key
    const aliceState = await DoubleRatchet.initialize(FIXED_ROOT_KEY);
    const bobState = {
      ...aliceState,
      receivingChainKey: aliceState.sendingChainKey,
    };

    const aliceStep1 = await DoubleRatchet.stepSending(aliceState);
    const bobStep1 = await DoubleRatchet.stepReceiving(bobState, 1);

    expect(bobStep1.messageKey).toEqual(aliceStep1.messageKey);
  });

  it('AES-GCM WebCrypto encryption & decryption roundtrip test vector', async () => {
    const rawKey = new Uint8Array(32); // 256-bit key
    for (let i = 0; i < 32; i++) rawKey[i] = i;

    const iv = new Uint8Array(12); // 96-bit standard GCM IV
    for (let i = 0; i < 12; i++) iv[i] = 12 - i;

    const plaintext = 'Zero-Knowledge Top Secret Payload 2026';
    const encoder = new TextEncoder();
    const decoder = new TextDecoder();

    const cryptoKey = await crypto.subtle.importKey(
      'raw',
      rawKey,
      { name: 'AES-GCM' },
      false,
      ['encrypt', 'decrypt']
    );

    const ciphertextBuffer = await crypto.subtle.encrypt(
      { name: 'AES-GCM', iv },
      cryptoKey,
      encoder.encode(plaintext)
    );

    const ciphertextBytes = new Uint8Array(ciphertextBuffer);
    expect(ciphertextBytes.length).toBeGreaterThan(plaintext.length);

    // Decrypt and verify exact match
    const decryptedBuffer = await crypto.subtle.decrypt(
      { name: 'AES-GCM', iv },
      cryptoKey,
      ciphertextBuffer
    );

    expect(decoder.decode(decryptedBuffer)).toEqual(plaintext);
  });
});
