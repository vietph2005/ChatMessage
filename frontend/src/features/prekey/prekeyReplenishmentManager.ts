import { stompService } from '../../api/stompClient';
import { httpClient } from '../../api/httpClient';
import { PrekeyGenerator } from '../../crypto/prekeyGenerator';

export class PrekeyReplenishmentManager {
  private localUserId: string;

  constructor(localUserId: string) {
    this.localUserId = localUserId;
  }

  startListening(onUploadComplete?: (count: number) => void) {
    return stompService.subscribe(
      `/topic/prekeys.low.${this.localUserId}`,
      async (event: any) => {
        console.warn('Received PREKEYS_LOW event! Initiating automatic replenishment...');
        const batchSize = event.recommendedBatchSize || 100;

        try {
          const startingId = Math.floor(Math.random() * 100000);
          const newKeys = await PrekeyGenerator.generateBatch(batchSize, startingId);

          const response = await httpClient.post('/prekeys', {
            oneTimePrekeys: newKeys,
          });

          console.log('Successfully replenished prekeys:', response.data);
          if (onUploadComplete) {
            onUploadComplete(response.data.uploaded);
          }
        } catch (error) {
          console.error('Failed to auto-replenish prekeys:', error);
        }
      }
    );
  }
}
