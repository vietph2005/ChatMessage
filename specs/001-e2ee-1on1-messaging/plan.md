# Implementation Plan: Real-time E2EE 1-on-1 Messaging

**Branch**: `001-e2ee-1on1-messaging` | **Date**: 2026-08-26 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/001-e2ee-1on1-messaging/spec.md`

---

## Summary

Build a real-time, end-to-end encrypted 1-on-1 messaging system that implements the **Signal Protocol** (X3DH key agreement + Double Ratchet Algorithm) on top of the ChatMessage platform, featuring a modern **Facebook Messenger-style UI**. The relay server operates as a strict zero-knowledge routing fabric — it stores and forwards only opaque ciphertext blobs and never holds plaintext or private keys.

Core capabilities include:
- Automatic background X3DH session establishment (no blocking manual verification screens).
- Client-side encryption & decryption with per-message key rotation (PFS & PCS).
- Modern Messenger-style chat interface with rounded message bubbles, online presence indicators, and an E2EE security banner.
- Local decrypted message history persistence in client IndexedDB (Dexie.js) for instant restoration across refreshes.
- Support for "Unsend for Everyone" (cross-client unsend signal) and "Delete for Me" (local client delete).
- Real-time 3-dot Typing Indicator via ephemeral WebSocket signals.
- Audio feedback (pop sound on send, chime on receive) with a user toggle.
- Offline message delivery queue with 7-day TTL auto-purge.
- De-duplication via payload sequence numbers and automatic session recovery after key desynchronisation.

---

## Technical Context

**Language/Version**: Java 21 LTS (backend) · TypeScript (frontend)

**Primary Dependencies**:
- Backend: Spring Boot 3.x, Spring WebSocket + STOMP, Spring Data MongoDB, Spring Security
- Crypto (frontend): `@signalapp/libsignal-client` (WASM/JS) in a Web Worker for X3DH / Double Ratchet
- Client Storage: IndexedDB via Dexie.js (for local decrypted messages, session ratchet states, sequence sets)
- Frontend: React, TypeScript, Tailwind CSS, Zustand (state management), Lucide React (icons)
- Audio: Web Audio API / HTML5 Audio (pop & chime sounds)
- Message broker: Spring WebSocket STOMP in-memory broker

**Storage**:
- MongoDB (primary): `users` (public keys & prekey bundles), `delivery_queue` (opaque ciphertext with 7-day TTL)
- Redis: STOMP session registry, rate-limiting, and presence tracking

**Testing**:
- Backend: JUnit 5, Mockito, Testcontainers (MongoDB, Redis)
- Frontend: Vitest, React Testing Library, Playwright (E2E)

**Performance Goals**:
- E2E message delivery ≤ 200 ms (both peers online)
- Client-side encrypt/decrypt ≤ 15 ms for ≤ 5 000 character messages
- Offline queue flush ≤ 5 s for up to 100 messages upon reconnect
- Local message history restore from IndexedDB ≤ 500 ms on page load
- ≥ 1 000 concurrent active WebSocket connections without latency degradation

**Constraints**:
- Zero plaintext ever stored server-side (SC-005, FR-006, FR-008)
- Private keys MUST stay on device only; never transmitted (FR-007)
- Payload TTL = 7 days; purge must be automatic (FR-004)
- Duplicate rejection before decryption via sequence number (FR-014)
- Text only, max 5 000 UTF-8 characters; single active device per user (Assumptions)

---

## Constitution Check

*GATE: Evaluated against ChatMessage Constitution.*

| # | Principle | Status | Notes |
|---|-----------|--------|-------|
| I | Layered Architecture | PASS | Presentation (REST/STOMP) → Application (Use Cases) → Domain (Entities) ← Infrastructure (MongoDB/Crypto). |
| II | Clean Code / SOLID | PASS | Single Responsibility per service/hook; intention-revealing names. |
| III | Privacy / E2EE by Default | PASS | Server is zero-knowledge; private keys and plaintext never leave the client. |
| IV | Honest APIs / Structured Errors | PASS | Standard error envelope (`status`, `errorCode`, `message`, `traceId`) across all endpoints. |
| V | Real-Time First | PASS | WebSocket/STOMP transport for instant delivery, typing indicators, receipts, and unsend signals. |
| VI | Test-First / Quality Gates | PASS | Coverage ≥ 80% overall, ≥ 90% domain logic; automated zero-knowledge assertions. |
| VII | Security Non-Negotiable | PASS | No secrets in Git; local dev overrides in `application-local.properties`; AEAD authenticated encryption. |
| VIII | Simplicity Over Complexity | PASS | Battle-tested Signal Protocol and MongoDB TTL index; no redundant custom crypto or over-engineering. |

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
└── tasks.md             <- Phase 2 output (speckit-tasks)
```

### Source Code Layout

```text
backend/
├── src/main/java/com/chatmessage/
│   ├── presentation/
│   │   ├── rest/               # Prekey bundle & key management controllers
│   │   ├── websocket/          # STOMP message, typing, unsend, and receipt handlers
│   │   └── dto/                # Request / response DTOs
│   ├── application/
│   │   ├── messaging/          # Message routing & unsend use cases
│   │   ├── session/            # Session desync recovery orchestration
│   │   ├── prekey/             # Prekey bundle & replenishment monitor
│   │   └── delivery/           # Offline queue management use cases
│   ├── domain/
│   │   ├── model/              # User, PrekeyBundle, EncryptedMessagePayload, DeliveryQueueEntry
│   │   ├── event/              # Domain events (MessageQueued, PrekeysLow, MessageUnsent)
│   │   └── repository/         # Repository interfaces
│   └── infrastructure/
│       ├── persistence/        # MongoDB repositories with TTL indexes
│       └── push/               # Silent push notification adapter
└── pom.xml

frontend/
├── src/
│   ├── api/                    # HTTP & WebSocket/STOMP client adapters
│   ├── crypto/                 # libsignal-client WASM wrapper (Web Worker)
│   ├── db/                     # Dexie.js / IndexedDB client database (LocalMessage, Session)
│   ├── audio/                  # Audio service (pop on send, chime on receive)
│   ├── features/
│   │   ├── messaging/          # Messenger-style chat view, rounded bubbles, unsend menu, E2EE banner
│   │   ├── typing/             # 3-dot Typing Indicator component & state hook
│   │   └── prekey/             # Auto prekey batch generator & uploader
│   ├── state/                  # Zustand stores (active chat, sound preferences, connection state)
│   └── components/             # Shared Tailwind UI components
└── tests/
    ├── unit/                   # Vitest unit tests (crypto, db, typing)
    ├── integration/            # Component interaction tests
    └── e2e/                    # Playwright E2E tests
```

---

## Phase 0: Research Summary

*See [research.md](./research.md) for full details.*

Key architectural resolutions:
- **E2EE Protocol**: Signal Protocol (X3DH + Double Ratchet) via `@signalapp/libsignal-client` in a Web Worker (R-001, R-003).
- **Backend Zero-Knowledge**: Server stores only public keys and opaque ciphertext; zero plaintext capability (R-002).
- **Local Persistence**: Client-side IndexedDB via Dexie.js for instant history restore on reload (R-007).
- **Messenger UI & Real-Time Signals**: Tailwind rounded bubbles, STOMP `/app/chat.typing` and `/app/message.unsend`, audio feedback (R-012).
- **Offline Delivery**: MongoDB `delivery_queue` with 604,800 s TTL index (R-005).
- **Deduplication**: Monotonic sequence numbers validated before decryption (R-006).

---

## Phase 1: Design Artifacts Summary

- **[data-model.md](./data-model.md)**: Server-side `users` & `delivery_queue` collections; client-side `ConversationSession`, `ProcessedSequenceSet`, and `LocalMessage` in IndexedDB; in-transit `EncryptedMessagePayload`, `ReceiptSignal`, `UnsendSignal`, `TypingSignal`.
- **[contracts/rest-api.md](./contracts/rest-api.md)**: Prekey bundle retrieval, batch upload, signed prekey rotation, and receipt submission.
- **[contracts/stomp-events.md](./contracts/stomp-events.md)**: `/app/message.send`, `/topic/messages.{userId}`, `/app/chat.typing`, `/topic/typing.{userId}`, `/app/message.unsend`, `/topic/unsend.{userId}`, `/topic/receipts.{userId}`, `/topic/prekeys.low.{userId}`.
- **[quickstart.md](./quickstart.md)**: Runnable end-to-end test scenarios covering direct messaging, offline queueing, PFS key rotation, session desync recovery, prekey replenishment, message unsend, typing indicators, and IndexedDB reload persistence.

---

## Complexity Tracking

*No constitution violations detected — table intentionally blank.*
