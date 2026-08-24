import { describe, it, expect, vi } from 'vitest';
import { computeSafetyNumber } from '../../src/crypto/safetyNumber';
import { cryptoBridge } from '../../src/crypto/worker/cryptoBridge';

describe('Safety Number Unit Tests', () => {
  it('should compute safety number by delegating to cryptoBridge', async () => {
    const alicePub = 'alice-pub-key-base64-123';
    const bobPub = 'bob-pub-key-base64-456';
    const mockSafetyNum = '98765-43210-12345-67890';

    vi.spyOn(cryptoBridge, 'deriveSafetyNumber').mockResolvedValue(mockSafetyNum);

    const result = await computeSafetyNumber(alicePub, bobPub);

    expect(cryptoBridge.deriveSafetyNumber).toHaveBeenCalledWith(alicePub, bobPub);
    expect(result).toBe(mockSafetyNum);
  });
});
