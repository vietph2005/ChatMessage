import { cryptoBridge } from './worker/cryptoBridge';

export interface OTPKeyDto {
  id: number;
  publicKey: string;
}

export class PrekeyGenerator {
  static async generateBatch(count = 100, startingId = 1): Promise<OTPKeyDto[]> {
    const keys: OTPKeyDto[] = [];

    for (let i = 0; i < count; i++) {
      const generated = await cryptoBridge.generateKeyPair();
      keys.push({
        id: startingId + i,
        publicKey: generated.publicKey,
      });
    }

    return keys;
  }
}
