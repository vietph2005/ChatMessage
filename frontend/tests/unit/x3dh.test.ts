import { describe, it, expect, vi, beforeEach } from 'vitest';
import { initiateSession, PrekeyBundleDto } from '../../src/crypto/x3dh';
import { httpClient } from '../../src/api/httpClient';
import { cryptoDb } from '../../src/crypto/storage/indexedDb';
import { cryptoBridge } from '../../src/crypto/worker/cryptoBridge';
import * as safetyNumberModule from '../../src/crypto/safetyNumber';

describe('X3DH Protocol Unit Tests', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('should return existing session if session is already active', async () => {
    const existingSession = {
      sessionId: 'session-123',
      localUserId: 'user-alice',
      remoteUserId: 'user-bob',
      safetyNumber: '11111-22222',
      safetyNumberConfirmedAt: '2026-08-23T00:00:00Z',
      ratchetState: { rootKey: 'secret', currentStep: 1 },
      lastSequenceNumberSeen: 0,
      establishedAt: '2026-08-23T00:00:00Z',
      status: 'ACTIVE' as const,
    };

    vi.spyOn(cryptoDb, 'getSession').mockResolvedValue(existingSession);

    const result = await initiateSession('user-alice', 'user-bob');

    expect(result).toEqual(existingSession);
    expect(cryptoDb.getSession).toHaveBeenCalledWith('user-bob');
  });

  it('should initiate session when no existing session is found', async () => {
    vi.spyOn(cryptoDb, 'getSession').mockResolvedValue(null);

    const mockBundle: PrekeyBundleDto = {
      userId: 'user-bob',
      identityPublicKey: 'bob-identity-pub',
      signedPrekey: { id: 1, publicKey: 'bob-signed-prekey-pub', signature: 'sig123' },
      oneTimePrekey: null,
    };
    vi.spyOn(httpClient, 'get').mockResolvedValue({ data: mockBundle } as any);

    vi.spyOn(cryptoDb, 'getKey').mockResolvedValue({
      keyId: 'identity',
      publicKey: 'alice-identity-pub',
      privateKey: 'alice-identity-priv',
      createdAt: '2026-08-23T00:00:00Z',
    });

    vi.spyOn(cryptoBridge, 'deriveSharedSecret').mockResolvedValue('derived-shared-secret-key');
    vi.spyOn(safetyNumberModule, 'computeSafetyNumber').mockResolvedValue('54321-98765');
    vi.spyOn(cryptoDb, 'saveSession').mockResolvedValue();

    const session = await initiateSession('user-alice', 'user-bob');

    expect(session.localUserId).toBe('user-alice');
    expect(session.remoteUserId).toBe('user-bob');
    expect(session.safetyNumber).toBe('54321-98765');
    expect(session.status).toBe('PENDING_VERIFICATION');
    expect(cryptoDb.saveSession).toHaveBeenCalledWith(session);
  });
});
