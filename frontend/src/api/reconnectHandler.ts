export class ExponentialBackoffReconnect {
  private baseDelayMs: number;
  private maxDelayMs: number;
  private currentAttempt = 0;
  private timeoutId: any = null;

  constructor(baseDelayMs = 1000, maxDelayMs = 30000) {
    this.baseDelayMs = baseDelayMs;
    this.maxDelayMs = maxDelayMs;
  }

  scheduleReconnect(onReconnect: () => void) {
    this.clear();
    const delay = Math.min(
      this.baseDelayMs * Math.pow(2, this.currentAttempt) + Math.random() * 500,
      this.maxDelayMs
    );
    this.currentAttempt++;

    console.log(`Reconnecting in ${Math.round(delay)} ms (Attempt ${this.currentAttempt})...`);
    this.timeoutId = setTimeout(() => {
      onReconnect();
    }, delay);
  }

  reset() {
    this.currentAttempt = 0;
    this.clear();
  }

  clear() {
    if (this.timeoutId) {
      clearTimeout(this.timeoutId);
      this.timeoutId = null;
    }
  }
}
