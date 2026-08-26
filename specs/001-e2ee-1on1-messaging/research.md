# Research: Real-time E2EE 1-on-1 Messaging (Phase 0)

**Branch**: `001-e2ee-1on1-messaging` | **Date**: 2026-08-26 (Updated Scope)

> Phase 0 resolves every NEEDS CLARIFICATION item from `plan.md` Technical Context
> and captures best-practice decisions for all dependencies and integrations.
> All decisions feed directly into Phase 1 design artifacts.

---

## R-001: Cryptographic Protocol Selection

**Question**: Which E2EE protocol provides Perfect Forward Secrecy (PFS), Post-Compromise Security (PCS), and asynchronous session establishment?

**Decision**: **Signal Protocol = X3DH + Double Ratchet Algorithm (DRA)**

**Rationale**:
- X3DH (Extended Triple Diffie-Hellman) allows Alice to initiate an encrypted session to Bob even when Bob is offline, using Bob's pre-published key material.
- Double Ratchet rotates a new symmetric key after every single message, satisfying FR-005 (PFS + PCS).
- Battle-tested in production at scale (WhatsApp, Signal, Google Messages). Avoids hand-rolling crypto (Constitution Principle VIII).

**Alternatives considered**:
| Alternative | Why Rejected |
|---|---|
| TLS with long-lived session | No PFS across sessions; server sees plaintext |
| Noise Protocol | No async key exchange; requires both parties online |
| PGP/GPG | No PFS; key management is user-burden; no ratchet |
| Custom ECDH | Unsafe DIY crypto; no pre-established trust model |

---

## R-002: Backend Crypto Integration & Zero-Knowledge Role

**Question**: How does the Java backend handle keys while strictly enforcing Zero-Knowledge?

**Decision**: **Relay server acts solely as a Public Key Directory & Ciphertext Forwarder**

**Rationale**:
- The backend stores only **public** keys (identity public key, signed prekey, one-time prekeys) in MongoDB `users` collection.
- The server **never** holds private keys, **never** decrypts payloads, and **never** sees plaintext (FR-006, FR-008).
- Message payloads routed through STOMP or stored in `delivery_queue` are completely opaque binary/base64 ciphertext blobs.

---

## R-003: Frontend Crypto Implementation & Key Storage

**Question**: Which JavaScript/TypeScript library implements Signal Protocol in the browser securely and within the 15 ms performance budget?

**Decision**: **`@signalapp/libsignal-client`** (WASM build, run inside a **Web Worker**)

**Rationale**:
- Official Signal Foundation client library ensuring full cryptographic compatibility.
- Running inside a Web Worker offloads crypto computation from the main thread, preventing UI jank and meeting SC-002 (≤ 15 ms encrypt/decrypt).
- WASM execution is near-native speed in modern browsers.

**Key storage on device**: Private key material stored in **IndexedDB** encrypted at rest using the browser's **Web Crypto API** (`SubtleCrypto`). Keys never leave the browser storage (FR-007).

---

## R-004: WebSocket / Real-Time Transport

**Question**: Which real-time messaging transport satisfies ≤ 200 ms delivery, ≥ 1 000 concurrent connections, and ordered delivery?

**Decision**: **Spring WebSocket + STOMP** (in-memory broker, single-node v1)

**Rationale**:
- STOMP (Simple Text Oriented Messaging Protocol) provides topic-based subscription model out of the box with Spring Boot.
- The in-memory broker handles 1 000+ concurrent connections comfortably on a single JVM process (SC-004).
- Message ordering is guaranteed by STOMP frame ordering over a single TCP connection per client.

**Reconnection strategy**: Client implements exponential back-off (FR-010):
```
Attempt 1: wait 1 s
Attempt 2: wait 2 s
Attempt 3: wait 4 s
...
Max back-off: 30 s
Jitter: ± 500 ms random to prevent thundering herd
```

---

## R-005: Offline Message Queue & TTL Purge

**Question**: How to store encrypted payloads for offline recipients and guarantee automatic 7-day purge?

**Decision**: **MongoDB `delivery_queue` collection with a native TTL Index**

```javascript
// Index definition (applied at application startup)
db.delivery_queue.createIndex(
  { "enqueuedAt": 1 },
  { expireAfterSeconds: 604800 }   // 7 × 24 × 60 × 60 = 604 800 s
)
```

**Rationale**:
- MongoDB's TTL Index is a server-side background job running every 60 seconds.
- Upon recipient reconnecting, the server flushes queued entries in `enqueuedAt` ascending order (chronological — FR-004, SC-003).
- Entries are deleted immediately upon confirmed delivery or upon receipt of an unsend request.

---

## R-006: Duplicate Message De-duplication

**Question**: How to prevent a duplicate encrypted payload (caused by network retry) from being displayed twice?

**Decision**: **Monotonically increasing Sequence Number per conversation, checked client-side before decryption**

**Algorithm (client-side)**:
```
ProcessedSequenceNumbers = Set<Long> (persisted in IndexedDB, per conversation)

onPayloadReceived(payload):
  if payload.sequenceNumber IN ProcessedSequenceNumbers:
    discard silently  // FR-014
    return
  ProcessedSequenceNumbers.add(payload.sequenceNumber)
  decrypt(payload)
  render(message)
```

---

## R-007: Local Message History Persistence (IndexedDB)

**Question**: How to preserve decrypted message history on the user's device across page refreshes without storing plaintext on the server?

**Decision**: **Client-side IndexedDB database (via Dexie.js wrapper)**

**Rationale**:
- When messages are decrypted, they are stored locally in IndexedDB under `local_messages` table (FR-015, SC-010).
- When a user refreshes or switches chats, history loads in < 500 ms directly from IndexedDB without querying the server for plaintext.
- IndexedDB is origin-isolated by the browser sandbox, preserving Zero-Knowledge guarantees.

---

## R-008: One-Time Prekey Replenishment

**Question**: How does the server signal a low prekey pool and how does the client respond within 30 seconds?

**Decision**: **`PREKEYS_LOW` STOMP event → client auto-generates and uploads new batch**

**Flow**:
```
Server detects: user's OTP pool size == 0
  → publishes STOMP event to /topic/prekeys.low.{userId}
  → client receives PREKEYS_LOW signal
  → client generates 100 new one-time prekeys (async, off main thread)
  → client uploads batch via POST /api/v1/prekeys
  → server confirms upload → OTP pool restored
```

---

## R-009: Session Recovery After Key Desync

**Question**: What happens when Bob reinstalls his app and loses ratchet state? How do both parties recover?

**Decision**: **Decrypt-failure triggers automatic Key Re-Sync request (FR-009)**

**Flow**:
```
1. Alice sends message → encrypted with old ratchet state for Bob.
2. Bob's new client cannot decrypt (ratchet state lost after reinstall).
3. Bob's client:
   a. Displays "This message could not be decrypted" placeholder.
   b. Sends STOMP event to /app/session.resync: { requesterId: bob, targetUserId: alice }
4. Alice's client receives resync request:
   a. Automatically initiates a new X3DH session with Bob's newly published key bundle.
   b. Sends a fresh "session reset" message.
5. Both parties now share a new ratchet root — subsequent messages flow smoothly (SC-006).
```

---

## R-010: Silent Push Notifications

**Question**: How to wake up an offline client when messages are queued?

**Decision**: **Silent push via existing APNs (iOS) / FCM (Android) infrastructure**
- Payload `{ "action": "RECONNECT" }` wakes client to fetch queued messages without containing any plaintext message content.

---

## R-011: Observability & Metrics (Zero-Knowledge Compatible)

**Question**: Which operational metrics can be collected without violating Zero-Knowledge privacy?

**Decision**: **Micrometer + Prometheus — aggregate, anonymised counters and histograms only**

**Allowed meters**:
| Metric | Type | Labels |
|---|---|---|
| `messages.delivery.success` | Counter | `status=delivered/failed` |
| `messages.decrypt.failure` | Counter | `reason=bad_ratchet/duplicate/unknown` |
| `delivery.queue.depth` | Gauge | *(none)* |
| `message.e2e.latency.ms` | Histogram | `percentile=p50/p95/p99` |
| `prekey.pool.size` | Gauge | *(none — aggregate across all users)* |

---

## R-012: Messenger UI Layout, Unsend Protocol, Typing Indicator & Audio Feedback

**Question**: How to implement Messenger-style UI, message unsend, real-time typing indicators, and sound effects efficiently?

**Decision**:
1. **Messenger-style Layout**: Tailwind CSS with rounded chat bubbles (`rounded-2xl`), sender blue-gradient on right, receiver gray on left, header with avatar, online indicator, and subtle "🔒 End-to-End Encrypted" security banner (FR-016).
2. **Unsend Protocol**:
   - Sender sends `/app/message.unsend` with `{ messageId, recipientId }`.
   - Server evicts message from `delivery_queue` (if queued) and relays unsend signal to `/topic/unsend.{recipientId}`.
   - Both clients update local IndexedDB record `status = UNSENT` and render "Tin nhắn đã được thu hồi" (FR-017, SC-011).
3. **Typing Indicator Protocol**:
   - Keypress on client triggers `/app/chat.typing` with `{ recipientId, isTyping: true }`.
   - Debounced (3 seconds idle resets `isTyping: false`).
   - Recipient displays 3-dot pulse animation bubble (FR-018, SC-012).
4. **Audio Feedback**:
   - Web Audio API / lightweight synthetic sound synthesized or HTML5 Audio for pop (send) and chime (receive).
   - Global sound mute toggle stored in `localStorage` (FR-019, SC-013).

---

## Research Summary

| Item | Status | Resolution |
|---|---|---|
| Backend crypto integration | Resolved | Server acts as public key directory & opaque forwarder (R-002) |
| Frontend crypto library | Resolved | @signalapp/libsignal-client WASM in Web Worker (R-003) |
| Local chat persistence | Resolved | IndexedDB via Dexie.js for decrypted history (R-007) |
| Offline queue purge mechanism | Resolved | MongoDB TTL Index 604 800 s (R-005) |
| Duplicate deduplication strategy | Resolved | Sequence number set, checked pre-decrypt (R-006) |
| Prekey replenishment signal | Resolved | STOMP PREKEYS_LOW event (R-008) |
| Session recovery protocol | Resolved | Decrypt-fail → resync STOMP → auto new X3DH (R-009) |
| Push notification strategy | Resolved | Silent APNs/FCM — existing infrastructure (R-010) |
| Metrics without privacy violation | Resolved | Micrometer aggregate meters only (R-011) |
| WebSocket broker choice | Resolved | Spring STOMP in-memory, v1 (R-004) |
| Messenger UI, Unsend, Typing, Audio | Resolved | Rounded bubbles, unsend STOMP, typing 3-dot, audio pop/chime (R-012) |

**Phase 1 prerequisites met. Proceeding to data-model.md, contracts/, and quickstart.md.**
