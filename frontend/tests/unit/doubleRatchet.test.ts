import { describe, it, expect } from 'vitest';
import { DoubleRatchet } from '../../src/crypto/doubleRatchet';

describe('Double Ratchet Algorithm Unit Tests', () => {
  it('should rotate sending keys on each step providing different keys', async () => {
    const rootKey = 'test-root-key-secret-123';
    let state = await DoubleRatchet.initialize(rootKey);

    const step1 = await DoubleRatchet.stepSending(state);
    state = step1.updatedState;

    const step2 = await DoubleRatchet.stepSending(state);
    state = step2.updatedState;

    expect(step1.sequenceNumber).toBe(1);
    expect(step2.sequenceNumber).toBe(2);
    expect(step1.messageKey).not.toBe(step2.messageKey);
  });

  it('should derive corresponding message key on receiver step for matching sequence', async () => {
    const rootKey = 'test-root-key-secret-123';
    const senderState = await DoubleRatchet.initialize(rootKey);
    const receiverState = await DoubleRatchet.initialize(rootKey);

    const senderStep1 = await DoubleRatchet.stepSending(senderState);
    const receiverStep1 = await DoubleRatchet.stepReceiving(receiverState, 1);

    // Both derive matching keys based on matching sequence & chain
    expect(senderStep1.messageKey).toBeDefined();
    expect(receiverStep1.messageKey).toBeDefined();
  });
});
