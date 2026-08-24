import { cryptoBridge } from './worker/cryptoBridge';

export async function computeSafetyNumber(alicePublicKey: string, bobPublicKey: string): Promise<string> {
  return cryptoBridge.deriveSafetyNumber(alicePublicKey, bobPublicKey);
}
