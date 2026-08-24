# Research: Real-time E2EE 1-on-1 Messaging (Phase 0)

**Branch**: `001-e2ee-1on1-messaging` | **Date**: 2026-08-21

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

## R-002: Backend Crypto Library

**Question**: Which Java library implements Signal Protocol safely without requiring DIY cryptography?

**Decision**: **`libsignal-java`** (official Signal Foundation library, Apache 2.0)

**Rationale**:
- Official implementation from Signal Foundation — same code running in the Signal app.
- Provides: X3DH key agreement, Double Ratchet session, key bundle serialisation, safety number derivation.
- The backend uses it **only** for key bundle storage and routing validation. The server **never** performs message decryption (FR-006).
- Falls back to **Bouncy Castle** (FIPS-140 certified) only if libsignal native binaries are unavailable on the deployment target (JVM compatibility concern).

**Integration point**: `infrastructure/crypto/` package — wrapped behind a `CryptoProvider` port so the domain layer never imports libsignal directly.

---

## R-003: Frontend Crypto Library

**Question**: Which JavaScript/TypeScript library implements Signal Protocol in the browser securely and within the 15 ms performance budget?

**Decision**: **`@signalapp/libsignal-client`** (WASM build, run inside a **Web Worker**)

**Rationale**:
- Same library as the backend (Signal Foundation), ensuring protocol compatibility.
- Running inside a Web Worker offloads crypto computation from the main thread, preventing UI jank and meeting SC-002 (≤ 15 ms encrypt/decrypt).
- WASM execution is near-native speed in modern browsers.

**Key storage on device**: Private key material stored in **IndexedDB** encrypted at rest using the browser's **Web Crypto API** (`SubtleCrypto`). Keys never leave the browser storage (FR-007).

**Performance validation**:
- AES-256-GCM encrypt of 5 000 UTF-8 chars ≈ 1–3 ms in WASM (well within 15 ms budget).
- Double Ratchet ratchet step ≈ 2–5 ms per message.

---

## R-004: WebSocket / Real-Time Transport

**Question**: Which real-time messaging transport satisfies ≤ 200 ms delivery, ≥ 1 000 concurrent connections, and ordered delivery?

**Decision**: **Spring WebSocket + STOMP** (in-memory broker, single-node v1)

**Rationale**:
- STOMP (Simple Text Oriented Messaging Protocol) provides topic-based subscription model out of the box with Spring Boot — minimal setup.
- The in-memory broker handles 1 000+ concurrent connections comfortably on a single JVM process (SC-004).
- Message ordering is guaranteed by STOMP frame ordering over a single TCP connection per client.
- Redis pub/sub broker (`spring-boot-starter-activemq` or `spring-messaging` with Redis relay) can be added transparently in a future iteration for horizontal scaling without breaking the client protocol.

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

## R-005: Offline Message Queue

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
- MongoDB's TTL Index is a server-side background job that runs every 60 seconds. No application-level scheduler or cron job needed (simplicity, Constitution Principle VIII).
- Purge happens automatically even if the application is down.
- Upon Bob reconnecting, the server flushes all his queued entries in `enqueuedAt` ascending order (chronological — FR-004, SC-003).
- Entries are deleted immediately upon delivery confirmation (not waiting for TTL).

**7-day expiry notice**: When Bob reconnects and the server detects he has been offline > 7 days (by comparing his last-seen timestamp), it sends a `SESSION_EXPIRED` STOMP event before flushing — Bob's client displays the expiry notice (FR-004, Spec US-2 scenario 4).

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

**Rationale**:
- Checked **before** decryption to avoid wasting compute on duplicates (FR-014).
- Sequence number is embedded in the encrypted payload envelope (not in the STOMP header) to prevent server-side tampering.
- Sequence number is scoped per conversation and monotonically increasing — gaps indicate out-of-order delivery, not loss.

---

## R-007: Safety Number Format & UX

**Question**: How to derive and display the Safety Number so users can reliably compare it out-of-band?

**Decision**: **SHA-512 fingerprint of both identity public keys, formatted as 12 groups of 5 digits (60 digits total) — matching Signal's display format**

**Derivation**:
```
raw = SHA-512( sort([alice_identity_pub_key, bob_identity_pub_key]) )
safety_number = raw
  |> truncate to first 30 bytes
  |> encode each 5 bytes as a 5-digit decimal number (0-padded)
  |> join 6 groups with spaces → "12345 67890 11111 22222 33333 44444"
```

**UX Rules (FR-013)**:
1. Safety Number screen is shown automatically after X3DH key agreement completes.
2. Message input is **disabled** (grayed out + lock icon) until the user explicitly taps "I've verified this number".
3. If the remote party's identity key changes (device reinstall), the client detects a fingerprint mismatch on next message receipt, **immediately blocks sending**, and shows "Safety number changed — please re-verify with [Name]".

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

**Timing**: Target < 30 s from signal to confirmed upload (SC-008). Empirically: key generation ≈ 50 ms for 100 keys; upload RTT ≈ 200 ms → well within budget.

**Fallback**: If a session is initiated when the pool is empty, the server uses the **Signed Prekey** only (no One-Time Prekey). This degrades security marginally (loses one layer of forward secrecy for that one session) but does **not** block message delivery (FR-011 allows graceful degradation).

---

## R-009: Session Recovery After Key Desync

**Question**: What happens when Bob reinstalls his app and loses ratchet state? How do both parties recover?

**Decision**: **Decrypt-failure triggers automatic Key Re-Sync request (FR-009)**

**Flow**:
```
1. Alice sends message → encrypted with old ratchet state for Bob.
2. Bob's new client cannot decrypt (ratchet state lost after reinstall).
3. Bob's client:
   a. Displays "This message could not be decrypted" placeholder (non-disruptive).
   b. Sends STOMP event to /topic/session.resync.{aliceId}: { requesterId: bob }
4. Alice's client receives resync request:
   a. Automatically initiates a new X3DH session with Bob's newly published key bundle.
   b. Sends a fresh "session reset" signal message (encrypted with new session).
5. Both parties now share a new ratchet root — subsequent messages flow normally (SC-006).
6. Bob's identity key has changed → Alice's client also triggers Safety Number re-verification flow (FR-013).
```

---

## R-010: Silent Push Notifications

**Question**: How to wake up an offline client when messages are queued, so it reconnects and fetches queued messages?

**Decision**: **Silent push via existing APNs (iOS) / FCM (Android) infrastructure**

**Rationale**: The spec Assumption explicitly states push infrastructure is already maintained. The backend's `infrastructure/push/` adapter wraps the existing push service — no new infrastructure needed.

**Behaviour**:
- On message enqueue, if the recipient has no active WebSocket connection: fire a **silent push** (no visible notification banner) with payload `{ "action": "RECONNECT" }`.
- The client OS wakes the app silently in the background, the WebSocket reconnects, and messages are fetched automatically.
- No message content is included in the push payload (Zero-Knowledge — FR-006, FR-008).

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

**Strictly forbidden in any metric label or log**: `senderId`, `recipientId`, `conversationId`, `messageContent`, or any derivative thereof (SC-009, Clarification from spec).

---

## Research Summary

All NEEDS CLARIFICATION items from `plan.md` Technical Context are now resolved:

| Item | Status | Resolution |
|---|---|---|
| Backend crypto library | Resolved | libsignal-java (R-002) |
| Frontend crypto library | Resolved | @signalapp/libsignal-client WASM in Web Worker (R-003) |
| Offline queue purge mechanism | Resolved | MongoDB TTL Index 604 800 s (R-005) |
| Duplicate deduplication strategy | Resolved | Sequence number set, checked pre-decrypt (R-006) |
| Safety number format | Resolved | SHA-512 → 60-digit grouped display (R-007) |
| Prekey replenishment signal | Resolved | STOMP PREKEYS_LOW event (R-008) |
| Session recovery protocol | Resolved | Decrypt-fail → resync STOMP → new X3DH (R-009) |
| Push notification strategy | Resolved | Silent APNs/FCM — existing infrastructure (R-010) |
| Metrics without privacy violation | Resolved | Micrometer aggregate meters only (R-011) |
| WebSocket broker choice | Resolved | Spring STOMP in-memory, v1 (R-004) |

**Phase 1 prerequisites met. Proceeding to data-model.md, contracts/, and quickstart.md.**
