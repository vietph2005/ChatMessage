# Tasks: Real-time E2EE 1-on-1 Messaging

**Branch**: `001-e2ee-1on1-messaging` | **Date**: 2026-08-22
**Input**: Feature specification from [`spec.md`](./spec.md) and design artifacts from [`plan.md`](./plan.md), [`data-model.md`](./data-model.md), [`contracts/`](./contracts/), [`research.md`](./research.md), [`quickstart.md`](./quickstart.md).

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Project initialization, build configuration, dependency setup, and containerized infrastructure.

- [X] T001 Initialize backend Maven multi-module structure with Java 21, Spring Boot 3.x dependencies (Web, WebSocket, Security, Data MongoDB, Validation, Actuator, Micrometer) in `backend/pom.xml`
- [X] T002 Initialize frontend project with React, TypeScript, Vite, Tailwind CSS, Zustand, and `@signalapp/libsignal-client` in `frontend/package.json`
- [X] T003 [P] Configure Docker Compose for MongoDB 7.0 and Redis in `docker-compose.yml`
- [X] T004 [P] Configure backend Checkstyle, SpotBugs, and Jacoco code quality tools in `backend/pom.xml`
- [X] T005 [P] Configure frontend ESLint, Prettier, and TypeScript compiler configurations in `frontend/tsconfig.json` and `frontend/.eslintrc.json`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core infrastructure, database repositories, security filters, STOMP broker wiring, and client-side crypto environments.

**⚠️ CRITICAL**: No user story implementation can begin until this phase is complete.

- [X] T006 Configure Spring Data MongoDB connection, TTL index setup, and base repository configurations in `backend/src/main/java/com/chatmessage/infrastructure/persistence/MongoConfig.java`
- [X] T007 [P] Implement Standard Error Envelope DTO and Global Exception Handler in `backend/src/main/java/com/chatmessage/presentation/dto/ApiErrorResponse.java` and `backend/src/main/java/com/chatmessage/presentation/rest/GlobalExceptionHandler.java`
- [X] T008 [P] Configure Spring Security with JWT authentication filter for REST and STOMP channels in `backend/src/main/java/com/chatmessage/infrastructure/security/SecurityConfig.java` and `backend/src/main/java/com/chatmessage/infrastructure/security/JwtAuthChannelInterceptor.java`
- [X] T009 [P] Configure Spring WebSocket and STOMP message broker endpoint `/ws` with SockJS fallback in `backend/src/main/java/com/chatmessage/infrastructure/websocket/WebSocketConfig.java`
- [X] T010 [P] Define core domain model `User` entity and `UserRepository` port in `backend/src/main/java/com/chatmessage/domain/model/User.java` and `backend/src/main/java/com/chatmessage/domain/repository/UserRepository.java`
- [X] T011 Implement MongoDB user persistence repository adapter in `backend/src/main/java/com/chatmessage/infrastructure/persistence/MongoUserRepository.java`
- [X] T012 [P] Setup client-side IndexedDB wrapper for local crypto storage (sessions, keys, messages) in `frontend/src/crypto/storage/indexedDb.ts`
- [X] T013 [P] Setup Web Worker crypto environment for `@signalapp/libsignal-client` in `frontend/src/crypto/worker/cryptoWorker.ts` and `frontend/src/crypto/worker/cryptoBridge.ts`
- [X] T014 [P] Configure shared STOMP/WebSocket client adapter with connection lifecycle management in `frontend/src/api/stompClient.ts`
- [X] T015 [P] Configure Axios/Fetch HTTP client with JWT interceptor and error envelope parser in `frontend/src/api/httpClient.ts`

**Checkpoint**: Core foundation ready. User story implementations can now proceed in priority order.

---

## Phase 3: User Story 1 - First-Time Secure Conversation Setup with Safety Number Verification (Priority: P1) 🎯 MVP

**Goal**: Complete X3DH prekey exchange, safety number derivation and out-of-band confirmation UI, live encrypted message send/receive via WebSocket, zero-knowledge server relay, and delivery receipts.

**Independent Test**: Run two client instances side-by-side, verify matching safety numbers, send a text message, assert decrypted text appears on the receiver side within 200 ms, and verify MongoDB contains only ciphertext.

### Tests for User Story 1 🧪
- [X] T016 [P] [US1] Unit and contract tests for prekey fetch endpoint `GET /api/v1/prekeys/{userId}` in `backend/src/test/java/com/chatmessage/contract/PrekeyControllerTest.java`
- [X] T017 [P] [US1] Integration tests for STOMP message relay `/app/message.send` to `/topic/messages.{userId}` in `backend/src/test/java/com/chatmessage/integration/StompMessagingIntegrationTest.java`

### Implementation for User Story 1
- [X] T018 [P] [US1] Implement domain models `SignedPrekey`, `OTPKey`, and `PrekeyBundle` in `backend/src/main/java/com/chatmessage/domain/model/PrekeyBundle.java`
- [X] T019 [US1] Implement `PrekeyService` for atomic prekey retrieval and OTP consumption in `backend/src/main/java/com/chatmessage/application/prekey/PrekeyService.java`
- [X] T020 [US1] Implement `PrekeyController` for `GET /api/v1/prekeys/{userId}` in `backend/src/main/java/com/chatmessage/presentation/rest/PrekeyController.java`
- [X] T021 [P] [US1] Implement domain models `EncryptedMessagePayload` and `ReceiptSignal` in `backend/src/main/java/com/chatmessage/domain/model/EncryptedMessagePayload.java` and `backend/src/main/java/com/chatmessage/domain/model/ReceiptSignal.java`
- [X] T022 [US1] Implement `MessagingService` for validating payload structure and routing to active WebSocket sessions in `backend/src/main/java/com/chatmessage/application/messaging/MessagingService.java`
- [X] T023 [US1] Implement STOMP message controller for `/app/message.send` and receipt routing in `backend/src/main/java/com/chatmessage/presentation/websocket/StompMessageController.java`
- [X] T024 [P] [US1] Implement frontend X3DH session establishment and Safety Number derivation in `frontend/src/crypto/x3dh.ts` and `frontend/src/crypto/safetyNumber.ts`
- [X] T025 [P] [US1] Implement frontend session store and active conversation store in `frontend/src/state/sessionStore.ts` and `frontend/src/state/chatStore.ts`
- [X] T026 [US1] Implement Safety Number verification modal and input-blocking logic in `frontend/src/features/messaging/SafetyNumberModal.tsx` and `frontend/src/features/messaging/ChatInput.tsx`
- [X] T027 [US1] Implement live message compose, encryption, STOMP send, and receipt handling in `frontend/src/features/messaging/ChatView.tsx` and `frontend/src/features/messaging/MessageList.tsx`

**Checkpoint**: User Story 1 is fully functional and testable independently as the core MVP.

---

## Phase 4: User Story 2 - Receiving Messages While Offline (Priority: P2)

**Goal**: Store encrypted payloads in MongoDB `delivery_queue` with 7-day TTL when recipient is offline, trigger silent push notifications, flush queued payloads in chronological order upon reconnect within 5 seconds, and notify client if messages expired.

**Independent Test**: Take recipient offline, send multiple messages, verify queued records in MongoDB, reconnect recipient within 7 days and assert all messages arrive decrypted in sequence within 5 seconds. Verify TTL expiration purge and notice.

### Tests for User Story 2 🧪
- [X] T028 [P] [US2] Unit and integration tests for offline message queuing, 7-day TTL purge, and reconnect flush in `backend/src/test/java/com/chatmessage/integration/DeliveryQueueIntegrationTest.java`

### Implementation for User Story 2
- [X] T029 [P] [US2] Implement `DeliveryQueueEntry` domain model and `DeliveryQueueRepository` port in `backend/src/main/java/com/chatmessage/domain/model/DeliveryQueueEntry.java` and `backend/src/main/java/com/chatmessage/domain/repository/DeliveryQueueRepository.java`
- [X] T030 [US2] Implement MongoDB delivery queue repository with TTL index and index `{ recipientId: 1, enqueuedAt: 1 }` in `backend/src/main/java/com/chatmessage/infrastructure/persistence/MongoDeliveryQueueRepository.java`
- [X] T031 [P] [US2] Implement silent push notification port and adapter (APNs/FCM) in `backend/src/main/java/com/chatmessage/domain/repository/PushNotificationPort.java` and `backend/src/main/java/com/chatmessage/infrastructure/push/SilentPushNotificationAdapter.java`
- [X] T032 [US2] Implement `DeliveryQueueService` for enqueueing offline payloads and ordered flush on user connect in `backend/src/main/java/com/chatmessage/application/delivery/DeliveryQueueService.java`
- [X] T033 [US2] Integrate offline detection and auto-enqueue into `MessagingService` and trigger `/topic/session.expired.{userId}` if expired in `backend/src/main/java/com/chatmessage/application/messaging/MessagingService.java`
- [X] T034 [P] [US2] Implement client-side exponential back-off reconnection handler in `frontend/src/api/reconnectHandler.ts`
- [X] T035 [US2] Implement frontend offline queue flush ingestion, chronological ordering, and expired session notification banner in `frontend/src/features/messaging/OfflineSyncManager.ts` and `frontend/src/features/messaging/SessionExpiredNotice.tsx`

**Checkpoint**: User Stories 1 and 2 are functional independently and combined.

---

## Phase 5: User Story 3 - Continuous Forward Secrecy During Active Chat (Priority: P2)

**Goal**: Implement Double Ratchet per-message symmetric key rotation (PFS + PCS) and client-side duplicate de-duplication using sequence numbers before decryption.

**Independent Test**: Exchange 50 messages, export ratchet key state after message N, verify that prior messages (1 through N-1) cannot be decrypted. Verify duplicate sequence numbers are discarded before decryption.

### Tests for User Story 3 🧪
- [X] T036 [P] [US3] Unit tests for Double Ratchet key ratcheting, state isolation, and sequence deduplication in `frontend/tests/unit/doubleRatchet.test.ts`

### Implementation for User Story 3
- [X] T037 [P] [US3] Implement Double Ratchet state management, DH ratchet steps, and symmetric ratchet chain stepping in `frontend/src/crypto/doubleRatchet.ts`
- [X] T038 [P] [US3] Implement `ProcessedSequenceSet` persistence and check in `frontend/src/crypto/storage/sequenceStore.ts`
- [X] T039 [US3] Integrate pre-decryption duplicate check (FR-014) and ratchet key rotation into message receiver pipeline in `frontend/src/features/session/messagePipeline.ts`

**Checkpoint**: Continuous forward secrecy and deduplication operate seamlessly across active chats.

---

## Phase 6: User Story 4 - Session Recovery After Key Desynchronisation (Priority: P3)

**Goal**: Gracefully handle decryption failures with placeholder UI, trigger automatic `session.resync` STOMP flow, establish fresh X3DH session, and enforce safety number re-verification.

**Independent Test**: Clear recipient's cryptographic state, send a message from sender, verify recipient displays placeholder and sends `session.resync`, verify sender initiates fresh X3DH session and safety number re-verification prompt appears on both sides.

### Tests for User Story 4 🧪
- [X] T040 [P] [US4] Integration tests for session resync STOMP routing `/app/session.resync` to `/topic/session.resync.{userId}` in `backend/src/test/java/com/chatmessage/integration/SessionResyncIntegrationTest.java`

### Implementation for User Story 4
- [X] T041 [US4] Implement STOMP endpoint `/app/session.resync` and session recovery use case in `backend/src/main/java/com/chatmessage/application/session/SessionRecoveryService.java` and `backend/src/main/java/com/chatmessage/presentation/websocket/StompSessionController.java`
- [X] T042 [P] [US4] Implement decrypt failure detection and placeholder display ("This message could not be decrypted") in `frontend/src/features/messaging/MessageItem.tsx`
- [X] T043 [US4] Implement client-side `session.resync` event publisher and handler triggering new X3DH re-keying in `frontend/src/features/session/sessionRecoveryManager.ts`
- [X] T044 [US4] Implement Safety Number mismatch detector and re-verification trigger in `frontend/src/features/session/safetyNumberWatcher.ts`

**Checkpoint**: Session recovery resolves key desync and reinstalls without deadlocks.

---

## Phase 7: User Story 5 - One-Time Prekey Replenishment (Priority: P3)

**Goal**: Monitor server-side prekey pool size, publish `PREKEYS_LOW` STOMP event when pool reaches 0, provide REST upload endpoints `POST /api/v1/prekeys`, `GET /api/v1/prekeys/pool-size`, and `PUT /api/v1/prekeys/signed`, and automate client replenishment within 30 seconds.

**Independent Test**: Exhaust test account OTP pool, initiate session, assert `PREKEYS_LOW` STOMP event is received, verify client generates and uploads 100 new keys, and confirm pool size is restored to 100 via `GET /api/v1/prekeys/pool-size`.

### Tests for User Story 5 🧪
- [X] T045 [P] [US5] Contract tests for `POST /api/v1/prekeys`, `GET /api/v1/prekeys/pool-size`, and `PUT /api/v1/prekeys/signed` in `backend/src/test/java/com/chatmessage/contract/PrekeyBatchControllerTest.java`

### Implementation for User Story 5
- [X] T046 [US5] Implement `POST /api/v1/prekeys`, `GET /api/v1/prekeys/pool-size`, and `PUT /api/v1/prekeys/signed` endpoints in `backend/src/main/java/com/chatmessage/presentation/rest/PrekeyBatchController.java`
- [X] T047 [US5] Implement prekey threshold monitoring and `PREKEYS_LOW` event emission to `/topic/prekeys.low.{userId}` in `backend/src/main/java/com/chatmessage/application/prekey/PrekeyMonitorService.java`
- [X] T048 [P] [US5] Implement client-side one-time prekey batch generator (100 keys) in Web Worker in `frontend/src/crypto/prekeyGenerator.ts`
- [X] T049 [US5] Implement client listener for `/topic/prekeys.low.{userId}` with automatic batch generation and upload within 30s in `frontend/src/features/prekey/prekeyReplenishmentManager.ts`

**Checkpoint**: Prekey exhaustion is handled proactively with zero disruption to subsequent session creations.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Zero-knowledge aggregate observability (Micrometer/Prometheus), REST receipt controller, automated end-to-end test scenarios from quickstart, code cleanup, and security hardening.

- [X] T050 [P] Implement REST endpoint `POST /api/v1/receipts` in `backend/src/main/java/com/chatmessage/presentation/rest/ReceiptController.java`
- [X] T051 [P] Implement Micrometer meters (delivery success rate, decrypt failure count, queue depth, P95 latency) without PII/content in `backend/src/main/java/com/chatmessage/infrastructure/metrics/MessagingMetrics.java`
- [X] T052 [P] Implement seed data script for test accounts and pre-generated keys in `scripts/seed-test-accounts.sh`
- [X] T053 [P] Implement PFS validation test script in `scripts/test-pfs-check.js`
- [X] T054 Create End-to-End Playwright test for Scenario 1 (Safety number confirmation, send/receive, ciphertext verification) in `frontend/tests/e2e/e2ee-conversation.spec.ts`
- [X] T055 Run and validate all scenarios from `quickstart.md` and ensure 100% test pass rate with >=80% code coverage across backend and frontend suites.

---

## Dependencies & Execution Order

### Phase Dependencies

```
Phase 1: Setup
     ↓
Phase 2: Foundational (BLOCKS all User Stories)
     ↓
Phase 3: User Story 1 (P1 - MVP)
     ↓
┌────┴────────────────────────┐
↓                             ↓
Phase 4: User Story 2 (P2)   Phase 5: User Story 3 (P2)
└────┬────────────────────────┘
     ↓
┌────┴────────────────────────┐
↓                             ↓
Phase 6: User Story 4 (P3)   Phase 7: User Story 5 (P3)
└────┬────────────────────────┘
     ↓
Phase 8: Polish & Cross-Cutting Concerns
```

### User Story Dependencies

- **User Story 1 (P1)**: Starts immediately after Foundational Phase completion. Provides the baseline messaging, key exchange, and safety number UI.
- **User Story 2 (P2)**: Builds upon US1 messaging pipeline, adding offline MongoDB delivery queue and reconnect flush.
- **User Story 3 (P2)**: Extends US1 client crypto engine with Double Ratchet message-key rotation and duplicate sequence number filtering.
- **User Story 4 (P3)**: Adds resynchronisation handler on top of US1/US3 session establishment.
- **User Story 5 (P3)**: Adds prekey batch upload and pool monitoring on top of US1 prekey services.

---

## Parallel Execution Opportunities

### Phase 1 (Setup)
- T003 (Docker Compose), T004 (Backend Checkstyle), and T005 (Frontend ESLint) can run concurrently.

### Phase 2 (Foundational)
- Backend tasks: T007 (Error Envelope), T008 (Spring Security), T009 (WebSocket Config), T010 (User Entity) can be implemented in parallel.
- Frontend tasks: T012 (IndexedDB), T013 (Crypto Web Worker), T014 (STOMP Client), T015 (HTTP Client) can be implemented in parallel.

### User Story 1 (P1)
- Contract & Integration tests: T016 and T017 can run in parallel before implementation.
- Model definitions: T018 and T021 can run in parallel.
- Frontend crypto & state: T024 and T025 can run in parallel.

### User Story 2 (P2)
- T028 (Tests), T029 (DeliveryQueueEntry model), T031 (Silent Push adapter), and T034 (Reconnect handler) can run in parallel.

### User Story 3 (P2)
- T036 (Tests), T037 (Double Ratchet engine), and T038 (Sequence Store) can run in parallel.

### User Story 4 & 5 (P3)
- Phase 6 (Session Recovery) and Phase 7 (Prekey Replenishment) can be executed concurrently by separate developers.

---

## Implementation Strategy

### MVP First (User Story 1 Only)
1. Complete **Phase 1: Setup**
2. Complete **Phase 2: Foundational** (Blocks all user stories)
3. Complete **Phase 3: User Story 1** (Tests -> Backend Models/Services/Controllers -> Frontend Crypto/UI)
4. **STOP and VALIDATE**: Run `Scenario 1` from `quickstart.md` to confirm E2EE 1-on-1 messaging and safety number verification work end-to-end.

### Incremental Delivery
1. **Foundation Complete**: DB, Security, STOMP, Web Worker ready.
2. **Increment 1 (MVP)**: User Story 1 deployed & tested (Online real-time E2EE messaging).
3. **Increment 2**: User Story 2 (Offline delivery queue & 7-day TTL).
4. **Increment 3**: User Story 3 (Continuous Forward Secrecy & deduplication).
5. **Increment 4**: User Story 4 (Session desync recovery) + User Story 5 (Prekey auto-replenishment).
6. **Increment 5**: Phase 8 Polish, Metrics, and full Quickstart validation.

---

## Phase 9: Convergence

**Purpose**: Address quality gate gaps and ensure full compliance with Constitution v1.4.0 testing and cryptographic mandates.

- [X] T056 [P] Add Awaitility dependency to `backend/pom.xml` and refactor async STOMP assertions to use `await().atMost(...)` per Constitution VI (missing)
- [X] T057 [P] Create missing integration test `backend/src/test/java/com/chatmessage/integration/SessionResyncIntegrationTest.java` for `/app/session.resync` STOMP routing per US4/T040 and Constitution VI (missing)
- [X] T058 [P] Implement client-side cryptographic test vector suite for X3DH and Double Ratchet in `frontend/tests/unit/cryptoVectors.test.ts` per Constitution VI §4 (missing)
- [X] T059 [P] Implement automated Zero-Knowledge Invariant integration test in `backend/src/test/java/com/chatmessage/integration/ZeroKnowledgeInvariantIT.java` asserting no plaintext in MongoDB or API payloads per Constitution III and Constitution VI §4 (missing)
- [X] T060 [P] Configure JaCoCo code coverage exclusions for DTOs, Mongo documents, and Config classes in `backend/pom.xml` per Constitution VI (missing)
- [X] T061 [P] Configure Vitest coverage exclusions for `.d.ts`, configs, and presentational components in `frontend/vite.config.ts` per Constitution VI (missing)

