# Implementation Plan: Real-time E2EE 1-on-1 Messaging

**Branch**: `001-e2ee-1on1-messaging` | **Date**: 2026-08-21 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/001-e2ee-1on1-messaging/spec.md`

---

## Summary

Build a real-time, end-to-end encrypted 1-on-1 messaging system that implements the **Signal Protocol** (X3DH key agreement + Double Ratchet Algorithm) on top of the existing ChatMessage platform. The relay server acts as a zero-knowledge routing fabric — it stores and forwards only opaque ciphertext blobs and never holds plaintext at any point. Features include safety-number verification, offline delivery queue with a 7-day TTL, PFS/PCS via per-message key rotation, session recovery after key desync, one-time prekey replenishment, delivery/read receipts, and de-duplication via sequence numbers.

---

## Technical Context

**Language/Version**: Java 21 LTS (backend) · TypeScript (frontend)

**Primary Dependencies**:
- Backend: Spring Boot 3.x, Spring WebSocket + STOMP, Spring Data MongoDB, Spring Security
- Crypto (backend): libsignal-java (Signal Protocol — X3DH + Double Ratchet) or Bouncy Castle if libsignal is not compatible with the deployment target
- Crypto (frontend): @signalapp/libsignal-client (WASM/JS) for X3DH / Double Ratchet in TypeScript
- Frontend: React, TypeScript, Tailwind CSS, Zustand (crypto session state), React Query (server sync)
- Message broker: Spring WebSocket STOMP in-memory broker (Redis pub/sub can be added for horizontal scale in a later iteration)

**Storage**:
- MongoDB (primary): users, prekey bundles, delivery queue entries, receipt signals
- Redis: STOMP session registry, exponential back-off state, low-prekey notification flags

**Testing**:
- Backend: JUnit 5, Mockito, Testcontainers (MongoDB, Redis)
- Frontend: Vitest, React Testing Library, Playwright (E2E)

**Target Platform**: Linux server (Spring Boot jar) + Web browser (React SPA)

**Project Type**: Web application — separate backend/ (Java Spring Boot) + frontend/ (React SPA)

**Performance Goals**:
- E2E message delivery <= 200 ms (both peers online)
- Client-side encrypt/decrypt <= 15 ms for <= 5 000 character messages
- Offline queue flush <= 5 s for up to 100 messages upon reconnect
- >= 1 000 concurrent active WebSocket connections without latency degradation

**Constraints**:
- Zero plaintext ever stored server-side (SC-005, FR-006, FR-008)
- Private keys MUST stay on device only; never transmitted (FR-007)
- Safety number must be confirmed before first message (FR-013)
- Payload TTL = 7 days; purge must be automatic (FR-004)
- Delivery queue deduplication before decryption via sequence number (FR-014)
- Text only, max 5 000 UTF-8 characters; no attachments (Assumptions)
- Single device per user (no multi-device sync, Assumptions)

**Scale/Scope**:
- >= 1 000 concurrent connections (SC-004)
- Up to 100 queued messages per conversation on reconnect (SC-003)
- Prekey replenishment within 30 s of low-prekey signal (SC-008)

---

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-checked after Phase 1 design.*

| # | Principle | Status | Notes |
|---|-----------|--------|-------|
| I | Layered Architecture | PASS | Plan enforces Presentation -> Application -> Domain <- Infrastructure. Crypto is an Infrastructure concern. |
| II | Clean Code / SOLID | PASS | Each service will have a single responsibility; domain entities encapsulate no framework code. |
| III | Privacy / E2EE by Default | PASS | Core motivation of the feature; server is zero-knowledge by design. |
| IV | Honest APIs / Structured Errors | PASS | All REST + STOMP payloads will follow standard error envelope (HTTP status, domain code, message, trace ID). |
| V | Real-Time First | PASS | WebSocket/STOMP is primary delivery path; exponential back-off reconnect is a spec requirement (FR-010). |
| VI | Test-First / Quality Gates | PASS | 80% overall coverage, 90% domain coverage, 100% pass rate enforced in CI. |
| VII | Security Non-Negotiable | PASS | No secrets hardcoded; private keys never leave device; Spring Security + input validation in place. |
| VIII | Simplicity Over Complexity | PASS | Using libsignal (battle-tested) rather than hand-rolling crypto. No extra abstraction layers beyond constitution mandate. |

No violations detected. Complexity Tracking table is not required.

---

## Project Structure

### Documentation (this feature)

```text
specs/001-e2ee-1on1-messaging/
├── plan.md              <- This file (speckit-plan output)
├── research.md          <- Phase 0 output
├── data-model.md        <- Phase 1 output
├── quickstart.md        <- Phase 1 output
├── contracts/           <- Phase 1 output
│   ├── rest-api.md
│   └── stomp-events.md
└── tasks.md             <- Phase 2 output (speckit-tasks — NOT created by speckit-plan)
```

### Source Code Layout

```text
backend/
├── src/
│   ├── main/java/com/chatmessage/
│   │   ├── presentation/           # Presentation Layer
│   │   │   ├── rest/               # REST controllers (key bundle, prekey mgmt, receipts)
│   │   │   ├── websocket/          # STOMP message handlers & subscriptions
│   │   │   └── dto/                # Request / response DTOs
│   │   ├── application/            # Application Layer
│   │   │   ├── messaging/          # Message send/receive use cases
│   │   │   ├── session/            # Session establishment & recovery use cases
│   │   │   ├── prekey/             # Prekey bundle management & replenishment use cases
│   │   │   └── delivery/           # Offline queue management use cases
│   │   ├── domain/                 # Domain Layer (NO framework dependencies)
│   │   │   ├── model/              # User, ConversationSession, EncryptedMessagePayload,
│   │   │   │                       #   DeliveryQueueEntry, ReceiptSignal, SafetyNumber
│   │   │   ├── event/              # Domain events (MessageQueued, PrekeysLow, etc.)
│   │   │   └── repository/         # Repository interfaces (ports)
│   │   └── infrastructure/         # Infrastructure Layer
│   │       ├── persistence/        # Spring Data MongoDB repository implementations
│   │       ├── crypto/             # libsignal adapter, key storage facade
│   │       ├── push/               # APNs / FCM silent push notification adapter
│   │       └── scheduler/          # TTL purge job (7-day delivery queue cleanup)
│   └── test/java/com/chatmessage/
│       ├── unit/
│       ├── integration/
│       ├── contract/
│       └── e2e/
└── pom.xml

frontend/
├── src/
│   ├── api/                        # HTTP + WebSocket/STOMP client adapters
│   ├── crypto/                     # libsignal-client wrapper (X3DH, Double Ratchet,
│   │                               #   safety number, key storage via IndexedDB/WebCrypto)
│   ├── features/
│   │   ├── messaging/              # Chat UI, message list, compose, safety-number flow
│   │   ├── session/                # Session init, recovery, de-duplication logic
│   │   └── prekey/                 # Prekey generation, upload, low-prekey handler
│   ├── state/                      # Zustand stores (session state, pending messages)
│   ├── components/                 # Shared Tailwind-styled design system components
│   └── pages/                      # React pages / routes
└── tests/
    ├── unit/                       # Vitest unit tests
    ├── integration/                # Vitest integration tests
    └── e2e/                        # Playwright E2E tests
```

**Structure Decision**: Web application — separate `backend/` (Java 21 / Spring Boot) and `frontend/` (React + TypeScript + Tailwind CSS) as ratified by the constitution and confirmed in Assumptions (spec line 181).

---

## Phase 0: Research

*See [research.md](./research.md) for the full consolidated research output.*

Key decisions resolved during research:

| Topic | Decision | Rationale |
|-------|----------|-----------|
| Crypto protocol | Signal Protocol (X3DH + Double Ratchet) via libsignal | Battle-tested; provides PFS + PCS. Avoids hand-rolling crypto (Principle VIII). |
| Backend crypto integration | libsignal-java used as Infrastructure adapter only; server never decrypts | Zero-knowledge constraint (FR-006, FR-008). |
| Frontend crypto | @signalapp/libsignal-client (WASM bundle) in a Web Worker | Keeps <=15 ms encrypt/decrypt budget (SC-002). |
| Key material storage (frontend) | IndexedDB via thin wrapper over WebCrypto API + browser secure storage | Private keys never leave device (FR-007). |
| WebSocket broker | Spring STOMP in-memory broker (single node v1) | Satisfies 1 000 concurrent connections for v1 scope; Redis pub/sub can be layered later. |
| Offline queue | MongoDB delivery_queue collection with a TTL index of 604 800 s (7 days) | Native MongoDB TTL index guarantees automatic purge (FR-004). |
| Deduplication | Sequence number embedded in each payload envelope; client checks in-memory set before decrypt | Resolves duplicate-delivery edge case (FR-014, Clarification). |
| Safety number | Derived from both parties' identity public key fingerprints; SHA-512 + base-10 encoding (30 digits, 5-digit groups) matching Signal display format | Spec requirement FR-013; out-of-band comparison. |
| Prekey replenishment | Server signals PREKEYS_LOW event when pool reaches 0; client auto-uploads new batch <=30 s | FR-011, SC-008. |
| Push notifications | Silent APNs/FCM push via existing infrastructure (Assumption); used to wake offline clients | FR-003 / US-2 scenario 3. |
| Metrics | Micrometer + Prometheus; custom meters for delivery success rate, decrypt failure rate, queue depth, P95 latency — no user IDs or content in any label | SC-009, Clarification. |

---

## Phase 1: Design Artifacts

*See individual files for full details.*

### Data Model — [data-model.md](./data-model.md)

Key entities and their MongoDB collection mappings:

| Entity | Collection | Critical Fields |
|--------|-----------|----------------|
| User | users | userId, identityPublicKey, signedPrekey, signedPrekeySignature, otpKeys[] (public only) |
| PrekeyBundle | embedded in users | identityPublicKey, signedPrekey, signedPrekeySignature, oneTimePrekey (one consumed per session init) |
| ConversationSession | client-side only | sessionId, aliceId, bobId, ratchetState, safetyNumber, confirmedAt |
| EncryptedMessagePayload | in-transit only (STOMP frame body) | payloadId, senderOpaque, recipientOpaque, ciphertext, nonce, ratchetPublicKey, sequenceNumber, timestamp |
| DeliveryQueueEntry | delivery_queue | entryId, recipientId (opaque), senderId (opaque), payload (binary), enqueuedAt, TTL index |
| ReceiptSignal | transient (STOMP frame) | payloadId, type (DELIVERED/READ), timestamp — no content reference |

### API Contracts — [contracts/](./contracts/)

- **rest-api.md**: Key bundle fetch, prekey upload, prekey replenishment endpoint, delivery queue TTL purge admin endpoint
- **stomp-events.md**: `/app/message.send`, `/topic/messages.{userId}`, `/topic/receipts.{userId}`, `/topic/prekeys.low.{userId}`, `/topic/session.resync.{userId}`

### Quickstart Validation — [quickstart.md](./quickstart.md)

End-to-end validation scenarios mapping directly to acceptance criteria in the spec (US-1 through US-5).

---

## Complexity Tracking

*No constitution violations detected — this table is intentionally blank.*
