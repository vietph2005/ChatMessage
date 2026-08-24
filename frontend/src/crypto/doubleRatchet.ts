// Double Ratchet Algorithm State & Key Rotation

export interface RatchetState {
  rootKey: string; // Base64
  sendingChainKey: string;
  receivingChainKey: string;
  currentSendingStep: number;
  currentReceivingStep: number;
}

// Simple HKDF / Hash-based KDF step in JS / WebCrypto
async function kdfStep(chainKey: string, step: number): Promise<{ nextChainKey: string; messageKey: string }> {
  const encoder = new TextEncoder();
  const input = encoder.encode(`${chainKey}:${step}`);
  const hashBuffer = await crypto.subtle.digest('SHA-256', input);
  const hashArray = new Uint8Array(hashBuffer);

  const nextChainBytes = hashArray.slice(0, 16);
  const messageKeyBytes = hashArray.slice(16, 32);

  const toB64 = (bytes: Uint8Array) => btoa(String.fromCharCode(...bytes));

  return {
    nextChainKey: toB64(nextChainBytes),
    messageKey: toB64(messageKeyBytes),
  };
}

export class DoubleRatchet {
  static async initialize(rootKey: string): Promise<RatchetState> {
    return {
      rootKey,
      sendingChainKey: rootKey + '_send',
      receivingChainKey: rootKey + '_recv',
      currentSendingStep: 0,
      currentReceivingStep: 0,
    };
  }

  static async stepSending(state: RatchetState): Promise<{ updatedState: RatchetState; messageKey: string; sequenceNumber: number }> {
    const nextStep = state.currentSendingStep + 1;
    const { nextChainKey, messageKey } = await kdfStep(state.sendingChainKey, nextStep);

    const updatedState: RatchetState = {
      ...state,
      sendingChainKey: nextChainKey,
      currentSendingStep: nextStep,
    };

    return {
      updatedState,
      messageKey,
      sequenceNumber: nextStep,
    };
  }

  static async stepReceiving(state: RatchetState, sequenceNumber: number): Promise<{ updatedState: RatchetState; messageKey: string }> {
    const { nextChainKey, messageKey } = await kdfStep(state.receivingChainKey, sequenceNumber);

    const updatedState: RatchetState = {
      ...state,
      receivingChainKey: nextChainKey,
      currentReceivingStep: sequenceNumber,
    };

    return {
      updatedState,
      messageKey,
    };
  }
}
