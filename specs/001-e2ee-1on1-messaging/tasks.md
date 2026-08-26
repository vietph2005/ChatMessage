# Tasks: Real-time E2EE 1-on-1 Messaging

**Branch**: `001-e2ee-1on1-messaging` | **Date**: 2026-08-26
**Input**: Feature specification from [`spec.md`](./spec.md) and design artifacts from [`plan.md`](./plan.md), [`data-model.md`](./data-model.md), [`contracts/`](./contracts/), [`research.md`](./research.md), [`quickstart.md`](./quickstart.md).

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Project initialization, build configuration, dependency setup, and containerized infrastructure.

- [X] T001 Initialize backend Maven multi-module structure with Java 21, Spring Boot 3.x dependencies (Web, WebSocket, Security, Data MongoDB, Validation, Actuator, Micrometer) in `backend/pom.xml`
- [X] T002 Initialize frontend project with React, TypeScript, Vite, Tailwind CSS, Zustand, Dexie.js, Lucide React, and `@signalapp/libsignal-client` in `frontend/package.json`
- [X] T003 [P] Configure Docker Compose for MongoDB 7.0 and Redis in `docker-compose.yml`
- [X] T004 [P] Configure backend Checkstyle, SpotBugs, and JaCoCo code quality tools with coverage exclusions in `backend/pom.xml`
- [X] T005 [P] Configure frontend ESLint, Prettier, and TypeScript compiler configurations in `frontend/tsconfig.json` and `frontend/.eslintrc.json`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core infrastructure, database repositories, security filters, STOMP broker wiring, and client-side crypto/database environments.

**⚠️ CRITICAL**: No user story implementation can begin until this phase is complete.

- [X] T006 Configure Spring Data MongoDB connection, TTL index setup, and base repository configurations in `backend/src/main/java/com/chatmessage/infrastructure/persistence/MongoConfig.java`
- [X] T007 [P] Implement Standard Error Envelope DTO and Global Exception Handler in `backend/src/main/java/com/chatmessage/presentation/dto/ApiErrorResponse.java` and `backend/src/main/java/com/chatmessage/presentation/rest/GlobalExceptionHandler.java`
- [X] T008 [P] Configure Spring Security with JWT authentication filter for REST and STOMP channels in `backend/src/main/java/com/chatmessage/infrastructure/security/SecurityConfig.java` and `backend/src/main/java/com/chatmessage/infrastructure/security/JwtAuthChannelInterceptor.java`
- [X] T009 [P] Configure Spring WebSocket and STOMP message broker endpoint `/ws` with SockJS fallback in `backend/src/main/java/com/chatmessage/infrastructure/websocket/WebSocketConfig.java`
- [X] T010 [P] Define core domain model `User` entity and `UserRepository` port in `backend/src/main/java/com/chatmessage/domain/model/User.java` and `backend/src/main/java/com/chatmessage/domain/repository/UserRepository.java`
- [X] T011 Implement MongoDB user persistence repository adapter in `backend/src/main/java/com/chatmessage/infrastructure/persistence/MongoUserRepository.java`
- [X] T012 [P] Setup client-side Dexie.js / IndexedDB database for local crypto storage and decrypted messages (`LocalMessage`, `ConversationSession`, `ProcessedSequenceSet`) in `frontend/src/db/chatDb.ts`
- [X] T013 [P] Setup Web Worker crypto environment for `@signalapp/libsignal-client` in `frontend/src/crypto/worker/cryptoWorker.ts` and `frontend/src/crypto/worker/cryptoBridge.ts`
- [X] T014 [P] Configure shared STOMP/WebSocket client adapter with connection lifecycle management in `frontend/src/api/stompClient.ts`
- [X] T015 [P] Configure Axios/Fetch HTTP client with JWT interceptor and error envelope parser in `frontend/src/api/httpClient.ts`

**Checkpoint**: Core foundation ready. User story implementations can now proceed in priority order.

---

## Phase 3: User Story 1 - First-Time Secure Conversation Setup & Immediate Messaging with Messenger-Style UI (Priority: P1) 🎯 MVP

**Goal**: Complete X3DH prekey exchange, live encrypted message send/receive via WebSocket, zero-knowledge server relay, local IndexedDB history caching, Messenger-style UI with rounded bubbles, E2EE security banner, and audio feedback.

**Independent Test**: Run two client instances side-by-side, send text messages, assert decrypted text appears on the receiver side within 200 ms in Messenger bubbles with audio chime, assert page reload restores messages from IndexedDB in < 500 ms, and verify MongoDB contains only ciphertext.

### Tests for User Story 1 🧪
- [X] T016 [P] [US1] Unit and contract tests for prekey fetch endpoint `GET /api/v1/prekeys/{userId}` in `backend/src/test/java/com/chatmessage/contract/PrekeyControllerTest.java`
- [X] T017 [P] [US1] Integration tests for STOMP message relay `/app/message.send` to `/topic/messages.{userId}` using Awaitility in `backend/src/test/java/com/chatmessage/integration/StompMessagingIntegrationTest.java`

### Implementation for User Story 1
- [X] T018 [P] [US1] Implement domain models `SignedPrekey`, `OTPKey`, and `PrekeyBundle` in `backend/src/main/java/com/chatmessage/domain/model/PrekeyBundle.java`
- [X] T019 [US1] Implement `PrekeyService` for atomic prekey retrieval and OTP consumption in `backend/src/main/java/com/chatmessage/application/prekey/PrekeyService.java`
- [X] T020 [US1] Implement `PrekeyController` for `GET /api/v1/prekeys/{userId}` in `backend/src/main/java/com/chatmessage/presentation/rest/PrekeyController.java`
- [X] T021 [P] [US1] Implement domain models `EncryptedMessagePayload` and `ReceiptSignal` in `backend/src/main/java/com/chatmessage/domain/model/EncryptedMessagePayload.java` and `backend/src/main/java/com/chatmessage/domain/model/ReceiptSignal.java`
- [X] T022 [US1] Implement `MessagingService` for validating payload structure and routing to active WebSocket sessions in `backend/src/main/java/com/chatmessage/application/messaging/MessagingService.java`
- [X] T023 [US1] Implement STOMP message controller for `/app/message.send` and receipt routing in `backend/src/main/java/com/chatmessage/presentation/websocket/StompMessageController.java`
- [X] T024 [P] [US1] Implement frontend background X3DH session establishment in `frontend/src/crypto/x3dh.ts`
- [X] T025 [P] [US1] Implement Web Audio / HTML5 audio feedback service (send pop, receive chime, mute toggle) in `frontend/src/audio/audioService.ts`
- [X] T026 [P] [US1] Implement Messenger-style E2EE security banner ("🔒 End-to-End Encrypted") in `frontend/src/features/messaging/E2eeBanner.tsx`
- [X] T027 [US1] Implement Messenger-style chat layout with rounded bubbles (`rounded-2xl`, sender gradient blue, receiver gray), status checkmarks, and instant typing input in `frontend/src/features/messaging/ChatView.tsx` and `frontend/src/features/messaging/MessageList.tsx`
- [X] T028 [US1] Implement local IndexedDB message persistence and instant reload restoration in `frontend/src/features/messaging/useChatHistory.ts`

**Checkpoint**: User Story 1 is fully functional and testable independently as the core MVP.

---

## Phase 4: User Story 2 - Receiving Messages While Offline (Priority: P2)

**Goal**: Store encrypted payloads in MongoDB `delivery_queue` with 7-day TTL when recipient is offline, trigger silent push notifications, flush queued payloads in chronological order upon reconnect within 5 seconds, and notify client if messages expired.

**Independent Test**: Take recipient offline, send multiple messages, verify queued records in MongoDB, reconnect recipient within 7 days and assert all messages arrive decrypted in sequence within 5 seconds. Verify TTL expiration purge and notice.

### Tests for User Story 2 🧪
- [X] T029 [P] [US2] Integration tests for offline message queuing, 7-day TTL purge, and reconnect flush in `backend/src/test/java/com/chatmessage/integration/DeliveryQueueIntegrationTest.java`

### Implementation for User Story 2
- [X] T030 [P] [US2] Implement `DeliveryQueueEntry` domain model and `DeliveryQueueRepository` port in `backend/src/main/java/com/chatmessage/domain/model/DeliveryQueueEntry.java` and `backend/src/main/java/com/chatmessage/domain/repository/DeliveryQueueRepository.java`
- [X] T031 [US2] Implement MongoDB delivery queue repository with TTL index and index `{ recipientId: 1, enqueuedAt: 1 }` in `backend/src/main/java/com/chatmessage/infrastructure/persistence/MongoDeliveryQueueRepository.java`
- [X] T032 [P] [US2] Implement silent push notification port and adapter (APNs/FCM) in `backend/src/main/java/com/chatmessage/domain/repository/PushNotificationPort.java` and `backend/src/main/java/com/chatmessage/infrastructure/push/SilentPushNotificationAdapter.java`
- [X] T033 [US2] Implement `DeliveryQueueService` for enqueueing offline payloads and ordered flush on user connect in `backend/src/main/java/com/chatmessage/application/delivery/DeliveryQueueService.java`
- [X] T034 [US2] Integrate offline detection and auto-enqueue into `MessagingService` and trigger `/topic/session.expired.{userId}` if expired in `backend/src/main/java/com/chatmessage/application/messaging/MessagingService.java`
- [X] T035 [P] [US2] Implement client-side exponential back-off reconnection handler in `frontend/src/api/reconnectHandler.ts`
- [X] T036 [US2] Implement frontend offline queue flush ingestion, chronological ordering, and expired session notice in `frontend/src/features/messaging/OfflineSyncManager.ts` and `frontend/src/features/messaging/SessionExpiredNotice.tsx`

**Checkpoint**: User Stories 1 and 2 work independently and in combination.

---

## Phase 5: User Story 3 - Continuous Forward Secrecy & Key Rotation (Priority: P2)

**Goal**: Implement Double Ratchet per-message symmetric key rotation (PFS + PCS) and client-side duplicate de-duplication using sequence numbers before decryption.

**Independent Test**: Exchange 50 messages, export ratchet key state after message N, verify that prior messages (1 through N-1) cannot be decrypted. Verify duplicate sequence numbers are discarded before decryption.

### Tests for User Story 3 🧪
- [X] T037 [P] [US3] Unit tests for Double Ratchet key ratcheting, state isolation, and sequence deduplication in `frontend/tests/unit/doubleRatchet.test.ts`

### Implementation for User Story 3
- [X] T038 [P] [US3] Implement Double Ratchet state management, DH ratchet steps, and symmetric ratchet chain stepping in `frontend/src/crypto/doubleRatchet.ts`
- [X] T039 [P] [US3] Implement `ProcessedSequenceSet` persistence and check in `frontend/src/crypto/storage/sequenceStore.ts`
- [X] T040 [US3] Integrate pre-decryption duplicate check (FR-014) and ratchet key rotation into message receiver pipeline in `frontend/src/features/session/messagePipeline.ts`

**Checkpoint**: Continuous forward secrecy and deduplication operate seamlessly across active chats.

---

## Phase 6: User Story 4 - Session Recovery After Key Desynchronisation (Priority: P3)

**Goal**: Gracefully handle decryption failures with placeholder UI, trigger automatic `session.resync` STOMP flow, and establish a fresh X3DH session without manual blocking prompts.

**Independent Test**: Clear recipient's cryptographic state, send a message from sender, verify recipient displays placeholder and sends `session.resync`, verify sender automatically establishes a fresh session and subsequent messages decrypt cleanly.

### Tests for User Story 4 🧪
- [X] T041 [P] [US4] Integration tests for session resync STOMP routing `/app/session.resync` to `/topic/session.resync.{userId}` in `backend/src/test/java/com/chatmessage/integration/SessionResyncIntegrationTest.java`

### Implementation for User Story 4
- [X] T042 [US4] Implement STOMP endpoint `/app/session.resync` and session recovery use case in `backend/src/main/java/com/chatmessage/application/session/SessionRecoveryService.java` and `backend/src/main/java/com/chatmessage/presentation/websocket/StompSessionController.java`
- [X] T043 [P] [US4] Implement decrypt failure placeholder ("This message could not be decrypted") in `frontend/src/features/messaging/MessageItem.tsx`
- [X] T044 [US4] Implement client-side `session.resync` event publisher and automatic X3DH re-keying handler in `frontend/src/features/session/sessionRecoveryManager.ts`

**Checkpoint**: Session recovery resolves key desync seamlessly.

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

**Checkpoint**: Prekey replenishment operates autonomously in the background.

---

## Phase 8: User Story 6 - Message Unsend for Everyone & Local Delete (Priority: P2)

**Goal**: Enable users to unsend messages across devices via `/app/message.unsend` with offline queue eviction and update local IndexedDB records to "Tin nhắn đã được thu hồi", as well as local-only deletion.

**Independent Test**: Send a message, click "Thu hồi cho mọi người", verify recipient screen updates within 200 ms to unsent placeholder, and verify message is purged from server queue if recipient was offline.

### Tests for User Story 6 🧪
- [X] T050 [P] [US6] Contract and integration tests for STOMP `/app/message.unsend` routing and queue eviction in `backend/src/test/java/com/chatmessage/integration/UnsendIntegrationTest.java`

### Implementation for User Story 6
- [X] T051 [US6] Implement STOMP endpoint `/app/message.unsend` and relay to `/topic/unsend.{recipientId}` with `delivery_queue` eviction in `backend/src/main/java/com/chatmessage/presentation/websocket/StompUnsendController.java` and `backend/src/main/java/com/chatmessage/application/messaging/MessagingService.java`
- [X] T052 [P] [US6] Implement message bubble action menu (Unsend for Everyone / Delete for Me) in `frontend/src/features/messaging/MessageActionMenu.tsx`
- [X] T053 [US6] Implement client-side unsend STOMP publisher, listener, and IndexedDB status updater (`status = UNSENT`) in `frontend/src/features/messaging/useMessageActions.ts`

**Checkpoint**: Unsend for Everyone and Delete for Me work reliably across both online and offline recipients.

---

## Phase 9: User Story 7 - Real-Time Typing Indicator (Priority: P2)

**Goal**: Transmit ephemeral typing presence signals via `/app/chat.typing` and render a 3-dot animation bubble in the recipient's chat view with 3-second auto-dismissal.

**Independent Test**: Type in chat input on Alice's client, verify 3-dot pulse bubble renders on Bob's view within 150 ms, stop typing for 3 seconds, verify bubble disappears.

### Tests for User Story 7 🧪
- [X] T054 [P] [US7] Integration test for `/app/chat.typing` STOMP broadcast in `backend/src/test/java/com/chatmessage/integration/TypingIndicatorIntegrationTest.java`

### Implementation for User Story 7
- [X] T055 [US7] Implement STOMP endpoint `/app/chat.typing` forwarding to `/topic/typing.{recipientId}` in `backend/src/main/java/com/chatmessage/presentation/websocket/StompTypingController.java`
- [X] T056 [P] [US7] Implement 3-dot pulse animation component in `frontend/src/features/typing/TypingIndicator.tsx`
- [X] T057 [US7] Implement debounced typing state broadcaster hook and receiver listener in `frontend/src/features/typing/useTypingIndicator.ts`

**Checkpoint**: Real-time typing indicators provide lively, instantaneous feedback.

---

## Phase 10: Polish & Cross-Cutting Concerns

**Purpose**: Zero-knowledge aggregate observability (Micrometer/Prometheus), automated test vector suites, End-to-End Playwright test suite, and quickstart scenario validation.

- [X] T058 [P] Implement REST endpoint `POST /api/v1/receipts` in `backend/src/main/java/com/chatmessage/presentation/rest/ReceiptController.java`
- [X] T059 [P] Implement Micrometer aggregate meters (delivery success rate, decrypt failure count, queue depth, P95 latency) without PII in `backend/src/main/java/com/chatmessage/infrastructure/metrics/MessagingMetrics.java`
- [X] T060 [P] Implement client-side cryptographic test vector suite for X3DH and Double Ratchet in `frontend/tests/unit/cryptoVectors.test.ts` per Constitution VI §4
- [X] T061 [P] Implement automated Zero-Knowledge Invariant integration test in `backend/src/test/java/com/chatmessage/integration/ZeroKnowledgeInvariantIT.java` asserting no plaintext in MongoDB or API payloads
- [X] T062 [P] Implement seed data script for test accounts and pre-generated keys in `scripts/seed-test-accounts.sh`
- [X] T063 [P] Implement PFS validation test script in `scripts/test-pfs-check.js`
- [X] T064 Create End-to-End Playwright test suite for Messenger UI, E2EE messaging, Unsend, Typing, and IndexedDB reload in `frontend/tests/e2e/e2ee-conversation.spec.ts`
- [X] T065 Run and validate all 8 scenarios from `quickstart.md` and ensure 100% test pass rate with >=80% code coverage across backend and frontend suites.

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
┌────┼────────────────────────┬────────────────────────┐
↓    ↓                        ↓                        ↓
US2 (Offline)  US3 (Forward Sec)  US6 (Unsend)   US7 (Typing)
└────┼────────────────────────┴────────────────────────┘
     ↓
┌────┴────────────────────────┐
↓                             ↓
Phase 6: US4 (Desync Recovery) Phase 7: US5 (Prekey Replenishment)
└────┬────────────────────────┘
     ↓
Phase 10: Polish & Quality Gates
```

---

## Parallel Execution Opportunities

### Phase 1 (Setup)
- T003 (Docker Compose), T004 (Backend Checkstyle), and T005 (Frontend ESLint) can run in parallel.

### Phase 2 (Foundational)
- Backend tasks: T007 (Error Envelope), T008 (Security), T009 (WebSocket Config), T010 (User Entity) can be implemented in parallel.
- Frontend tasks: T012 (Dexie DB), T013 (Crypto Worker), T014 (STOMP Client), T015 (HTTP Client) can be implemented in parallel.

### User Story 1 (P1)
- Contract & Integration tests: T016 and T017 can run in parallel before implementation.
- Model definitions: T018 and T021 can run in parallel.
- Frontend components: T024 (X3DH), T025 (Audio), T026 (E2EE Banner) can run in parallel.

### User Stories 2, 3, 6, 7 (Parallelizable Features)
- Phase 4 (Offline Queue), Phase 5 (Double Ratchet), Phase 8 (Unsend), and Phase 9 (Typing) can be developed independently after Phase 3 completion.

---

## Implementation Strategy

### MVP First (User Story 1 Only)
1. Complete **Phase 1: Setup**
2. Complete **Phase 2: Foundational** (Blocks all user stories)
3. Complete **Phase 3: User Story 1** (Tests -> Backend Prekey/Messaging -> Frontend Dexie DB, Messenger UI, Audio)
4. **STOP and VALIDATE**: Run `Scenario 1` and `Scenario 8` from `quickstart.md` to confirm E2EE messaging, Messenger bubbles, and IndexedDB reload restore work end-to-end.

### Incremental Delivery
1. **Foundation Ready**: DB, Security, STOMP, Dexie DB, Web Worker ready.
2. **Increment 1 (MVP)**: User Story 1 (Real-time E2EE messaging with Messenger UI).
3. **Increment 2**: User Story 6 (Unsend for Everyone) + User Story 7 (Typing Indicator).
4. **Increment 3**: User Story 2 (Offline delivery queue & 7-day TTL).
5. **Increment 4**: User Story 3 (Double Ratchet PFS/PCS) + User Story 4 (Desync Recovery) + User Story 5 (Prekey Replenish).
6. **Increment 5**: Phase 10 Polish, Metrics, Test Vectors, and Playwright E2E validation.
