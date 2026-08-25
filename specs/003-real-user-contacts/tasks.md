# Tasks: Real Users Directory & Live Contact List

**Branch**: `003-real-user-contacts`
**Input Documents**:
- Spec: [specs/003-real-user-contacts/spec.md](spec.md)
- Plan: [specs/003-real-user-contacts/plan.md](plan.md)
- Data Model: [specs/003-real-user-contacts/data-model.md](data-model.md)
- Contracts: [specs/003-real-user-contacts/contracts/](contracts/)
- Quickstart: [specs/003-real-user-contacts/quickstart.md](quickstart.md)

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Set up presence DTOs and WebSocket configuration

- [X] T001 Verify WebSocket broker topics (`/topic/presence`, `/topic/messages.*`) in `backend/src/main/java/com/chatmessage/infrastructure/websocket/WebSocketConfig.java`
- [X] T002 [P] Update `UserSummaryDto` with `online` and `hasPrekeys` fields in `backend/src/main/java/com/chatmessage/presentation/dto/UserSummaryDto.java`
- [X] T003 [P] Create `PresenceSignalDto` record for presence WebSocket events in `backend/src/main/java/com/chatmessage/presentation/dto/PresenceSignalDto.java`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core backend presence tracking service and frontend API client methods

- [X] T004 Implement `PresenceService` to maintain active connected user IDs in `backend/src/main/java/com/chatmessage/application/presence/PresenceService.java`
- [X] T005 [P] Implement `UserPresenceEventListener` handling `SessionConnectedEvent` and `SessionDisconnectEvent` in `backend/src/main/java/com/chatmessage/infrastructure/websocket/UserPresenceEventListener.java`
- [X] T006 [P] Update `userService.ts` with `listUsers(page, size)` and `getActivePresenceIds()` methods in `frontend/src/features/user/userService.ts`
- [X] T007 [P] Unit test for `PresenceService` in `backend/src/test/java/com/chatmessage/application/presence/PresenceServiceTest.java`

**Checkpoint**: Core foundation ready — User Story implementation can proceed.

---

## Phase 3: User Story 1 — Viewing Real Registered Users Directory on Login (Priority: P1) 🎯 MVP

**Goal**: Display real registered users in an A-Z sorted directory tab upon login, eliminating all mock/dummy data fixtures.

**Independent Test**: Register two accounts, log in as Alice, and verify Bob Builder appears in the "Danh bạ" (All Users) tab with real name/avatar and no mock data.

### Tests for User Story 1
- [X] T008 [P] [US1] Contract test for `GET /api/v1/users` directory endpoint in `backend/src/test/java/com/chatmessage/presentation/rest/UserControllerTest.java`

### Implementation for User Story 1
- [X] T009 [US1] Implement `GET /api/v1/users` directory listing with A-Z sorting, pagination, and current user exclusion in `backend/src/main/java/com/chatmessage/presentation/rest/UserController.java`
- [X] T010 [P] [US1] Create `ContactTabNavigation.tsx` for switching between "Gần đây" and "Danh bạ" in `frontend/src/features/contacts/components/ContactTabNavigation.tsx`
- [X] T011 [P] [US1] Create `UserDirectoryList.tsx` rendering registered users with avatars and empty states in `frontend/src/features/contacts/components/UserDirectoryList.tsx`
- [X] T012 [US1] Integrate 2-tab navigation and real user directory into `MainChatDashboard` in `frontend/src/App.tsx`, removing hardcoded/mock contacts.

**Checkpoint**: User Story 1 is functional — users can view and select real registered peers from the directory.

---

## Phase 4: User Story 2 — Real-Time Search and Discovery of Real Users (Priority: P1)

**Goal**: Enable real-time search across real registered users by name or email with instant selection.

**Independent Test**: Type a real registered user's email prefix in the search bar, confirm the matching user appears in <300ms, and selecting them opens the chat view.

### Tests for User Story 2
- [X] T013 [P] [US2] Contract test for `GET /api/v1/users/search` in `backend/src/test/java/com/chatmessage/presentation/rest/UserControllerSearchTest.java`

### Implementation for User Story 2
- [X] T014 [US2] Enhance `UserController.searchUsers` to ensure robust case-insensitive email/name regex search with self-exclusion in `backend/src/main/java/com/chatmessage/presentation/rest/UserController.java`
- [X] T015 [P] [US2] Create `UserSearchInput.tsx` with debounced querying and search dropdown in `frontend/src/features/contacts/components/UserSearchInput.tsx`
- [X] T016 [US2] Connect search selection to start conversation and auto-switch to active chat in `frontend/src/App.tsx`

**Checkpoint**: User Story 2 is functional — fast real-time search finds registered users accurately.

---

## Phase 5: User Story 3 — Managing and Persisting Recent Real Conversations (Priority: P2)

**Goal**: Store and re-order recent conversations with real contacts chronologically, persisting across refreshes.

**Independent Test**: Open chats with multiple real contacts, refresh the page, and verify the recent list retains the correct conversation order.

### Implementation for User Story 3
- [X] T017 [P] [US3] Create `RecentContactsList.tsx` component with remove button and empty state in `frontend/src/features/contacts/components/RecentContactsList.tsx`
- [X] T018 [US3] Implement `useRecentContacts` hook for localStorage synchronization and sorting by last interaction in `frontend/src/features/contacts/hooks/useRecentContacts.ts`
- [X] T019 [US3] Integrate `RecentContactsList` into the "Gần đây" tab and wire message sent/received events to bump active contact to top in `frontend/src/App.tsx`

**Checkpoint**: User Story 3 is functional — recent conversations persist and update chronologically.

---

## Phase 6: User Story 4 — Real-Time Presence & Key Readiness Indication (Priority: P3)

**Goal**: Broadcast and display real-time Online/Offline indicator badges and E2EE key status for contacts.

**Independent Test**: Log in with two browsers simultaneously; verify green dot appears in real-time, and turns gray when disconnecting.

### Implementation for User Story 4
- [X] T020 [P] [US4] Implement `GET /api/v1/users/presence/active-ids` endpoint in `backend/src/main/java/com/chatmessage/presentation/rest/UserController.java`
- [X] T021 [P] [US4] Create `usePresenceTracking.ts` hook subscribing to `/topic/presence` in `frontend/src/features/contacts/hooks/usePresenceTracking.ts`
- [X] T022 [US4] Add dynamic green (online) / gray (offline) indicator badges and E2EE readiness prompt in `frontend/src/features/contacts/components/UserDirectoryList.tsx` and `frontend/src/features/contacts/components/RecentContactsList.tsx`

**Checkpoint**: User Story 4 is functional — presence changes update across clients in real-time.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Automated test validation, cleanup, and quickstart execution

- [X] T023 [P] Unit tests for `UserDirectoryList` and `ContactTabNavigation` in `frontend/src/features/contacts/__tests__/ContactTabs.test.tsx`
- [X] T024 [P] Execute end-to-end verification following `specs/003-real-user-contacts/quickstart.md`
- [X] T025 Code cleanup, ensuring zero mock user fixtures or placeholder tokens remain in `frontend/src/`

---

## Dependencies & Execution Order

### Phase Dependencies
- **Setup (Phase 1)**: No dependencies — can start immediately.
- **Foundational (Phase 2)**: Depends on Phase 1 — BLOCKS all user stories.
- **User Stories (Phase 3+)**: Depend on Foundational Phase completion.
  - US1 (P1 - Directory) → US2 (P1 - Search) → US3 (P2 - Recent Chats) → US4 (P3 - Presence).
- **Polish (Phase 7)**: Depends on all user story phases being complete.

### Parallel Opportunities
- T002, T003 can run in parallel (different files in DTOs).
- T005, T006, T007 can run in parallel (listener, frontend service, unit test).
- In US1: T008 (Contract test), T010 (Tab Nav), T011 (Directory List) can run in parallel.
- In US2: T013 (Search test), T015 (Search UI) can run in parallel.

---

## Implementation Strategy

### MVP First (User Story 1 Only)
1. Complete Phase 1 (Setup) & Phase 2 (Foundational).
2. Complete Phase 3 (User Story 1 - Real Users Directory).
3. Validate: Log in and verify real users appear in the "Danh bạ" tab with no mock data.

### Incremental Delivery
1. Foundation Ready (Phase 1 & 2)
2. Add User Directory (Phase 3 - US1) → MVP
3. Add User Search (Phase 4 - US2)
4. Add Recent Conversations Persistence (Phase 5 - US3)
5. Add Real-time Presence Tracking (Phase 6 - US4)
6. Polish & Verify (Phase 7)
