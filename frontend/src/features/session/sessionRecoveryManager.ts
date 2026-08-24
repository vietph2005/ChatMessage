import { stompService } from '../../api/stompClient';
import { initiateSession } from '../../crypto/x3dh';
import { cryptoDb } from '../../crypto/storage/indexedDb';

export class SessionRecoveryManager {
  private localUserId: string;

  constructor(localUserId: string) {
    this.localUserId = localUserId;
  }

  // Triggered by receiver when decryption fails
  requestResync(remoteUserId: string, failedPayloadId: string) {
    console.warn(`Triggering session.resync toward ${remoteUserId} for failed payload ${failedPayloadId}`);
    stompService.send('/app/session.resync', {
      requesterId: this.localUserId,
      targetUserId: remoteUserId,
      failedPayloadId,
      timestamp: new Date().toISOString(),
    });
  }

  // Listener on peer (Alice) to re-key when resync requested
  listenForResyncRequests(onResyncCompleted: (remoteUserId: string) => void) {
    return stompService.subscribe(
      `/topic/session.resync.${this.localUserId}`,
      async (event: any) => {
        const remoteUserId = event.requesterId;
        console.log(`Received resync request from ${remoteUserId}. Initiating fresh X3DH...`);

        // Delete old desynced session
        await cryptoDb.deleteSession(remoteUserId);

        // Perform fresh X3DH session establishment
        await initiateSession(this.localUserId, remoteUserId);

        onResyncCompleted(remoteUserId);
      }
    );
  }
}
