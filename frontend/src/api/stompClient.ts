import { Client, IMessage, StompSubscription } from '@stomp/stompjs';
import SockJS from 'sockjs-client';

export type MessageCallback = (message: any) => void;

class StompClientService {
  private client: Client | null = null;
  private subscriptions: Map<string, StompSubscription> = new Map();
  private isConnected = false;
  private connectCallbacks: (() => void)[] = [];

  initialize(token: string) {
    this.client = new Client({
      webSocketFactory: () => new SockJS('/ws'),
      connectHeaders: {
        Authorization: `Bearer ${token}`,
      },
      debug: (_str) => {
        // debug logging if needed
      },
      reconnectDelay: 2000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
    });

    this.client.onConnect = (frame) => {
      this.isConnected = true;
      console.log('STOMP Connected:', frame);
      this.connectCallbacks.forEach((cb) => cb());
    };

    this.client.onDisconnect = () => {
      this.isConnected = false;
      this.subscriptions.clear();
      console.log('STOMP Disconnected');
    };

    this.client.onStompError = (frame) => {
      console.error('STOMP Broker error: ' + frame.headers['message']);
    };

    this.client.activate();
  }

  onConnected(callback: () => void) {
    if (this.isConnected) {
      callback();
    } else {
      this.connectCallbacks.push(callback);
    }
  }

  subscribe(destination: string, callback: MessageCallback): () => void {
    if (!this.client || !this.isConnected) {
      const pendingSub = () => {
        if (this.client && this.isConnected) {
          const sub = this.client.subscribe(destination, (msg: IMessage) => {
            try {
              callback(JSON.parse(msg.body));
            } catch {
              callback(msg.body);
            }
          });
          this.subscriptions.set(destination, sub);
        }
      };
      this.connectCallbacks.push(pendingSub);
      return () => {
        const sub = this.subscriptions.get(destination);
        if (sub) {
          sub.unsubscribe();
          this.subscriptions.delete(destination);
        }
      };
    }

    const sub = this.client.subscribe(destination, (msg: IMessage) => {
      try {
        callback(JSON.parse(msg.body));
      } catch {
        callback(msg.body);
      }
    });

    this.subscriptions.set(destination, sub);

    return () => {
      sub.unsubscribe();
      this.subscriptions.delete(destination);
    };
  }

  send(destination: string, body: any, headers: Record<string, string> = {}) {
    if (!this.client || !this.isConnected) {
      console.warn('STOMP client not connected. Queuing send...');
      this.onConnected(() => {
        this.client?.publish({
          destination,
          body: typeof body === 'string' ? body : JSON.stringify(body),
          headers,
        });
      });
      return;
    }

    this.client.publish({
      destination,
      body: typeof body === 'string' ? body : JSON.stringify(body),
      headers,
    });
  }

  disconnect() {
    this.client?.deactivate();
    this.isConnected = false;
    this.subscriptions.clear();
    this.connectCallbacks = [];
  }
}

export const stompService = new StompClientService();
