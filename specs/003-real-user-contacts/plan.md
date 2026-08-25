# Implementation Plan: Real Users Directory & Live Contact List

**Branch**: `003-real-user-contacts` | **Date**: 2026-08-25 | **Spec**: [specs/003-real-user-contacts/spec.md](spec.md)

**Input**: Feature specification from `/specs/003-real-user-contacts/spec.md`

## Summary

Eliminate all mock/fake user fixtures from the application upon login and replace them with a real-time registered users directory. Provide a clean 2-tab sidebar navigation ("Recent Chats" & "All Users Directory"), alphabetical (A-Z) sorting, real-time email/name search, and live online/offline presence signals broadcasted over WebSocket topics.

---

## Technical Context

**Language/Version**: Java 17 (Backend), TypeScript 5.x / React 18 (Frontend)

**Primary Dependencies**:
- Backend: Spring Boot 3.x, Spring Security, Spring Data MongoDB, Spring WebSocket / STOMP, Lombok
- Frontend: React 18, Vite, Tailwind CSS, Lucide React, Axios, @stomp/stompjs

**Storage**:
- MongoDB (`users` collection) for persistent registered user profiles
- Redis / In-memory set for active WebSocket session presence tracking
- Browser `localStorage` for per-user recent conversation ordering

**Testing**:
- Backend: JUnit 5, Mockito, Spring Boot MockMvc / WebMvcTest
- Frontend: Vitest, React Testing Library

**Target Platform**: Modern Web Browsers (Desktop & Responsive)

**Project Type**: Fullstack Web Application (Spring Boot API + React SPA)

**Performance Goals**:
- User directory retrieval < 200ms
- Search response < 300ms
- Presence state change propagation < 1.0s

**Constraints**:
- Strictly zero mock/fake data in production dashboard
- Strict self-exclusion (logged-in user never shown in own contact list)
- Maintain E2EE zero-knowledge integrity (no private keys or message bodies in directory)

**Scale/Scope**:
- Supports directories of 1,000+ users with pagination and A-Z ordering

---

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-checked after Phase 1 design.*

| Principle | Check / Rule | Status | Notes |
|---|---|:---:|---|
| **I. Layered Architecture** | Dependencies flow Presentation → Application → Domain ← Infrastructure | **PASS** | `UserController` and `PresenceEventListener` in Presentation/Infrastructure calling clean application services. |
| **II. Clean Code** | SRP, intention-revealing names, simple design | **PASS** | Modular separation of `PresenceService`, `UserController`, and React contact tabs. |
| **III. Privacy & E2EE** | Message content encrypted; zero plaintext on server | **PASS** | Directory only exposes public metadata (userId, email, displayName, avatar, presence). |
| **IV. Honest APIs** | Predictable REST/STOMP endpoints, structured error handling | **PASS** | `GET /api/v1/users` returns standard JSON array with pagination headers. |
| **V. Real-Time First** | Event-driven WebSocket push for instant sync | **PASS** | `/topic/presence` delivers push events on connect/disconnect. |
| **VI. Automated Testing** | Unit + integration + contract tests, ≥ 80% coverage threshold | **PASS** | Contract tests for `/api/v1/users` and unit tests for presence tracking and React UI. |
| **VII. Security & Config** | `.properties` config format, no secrets in VCS, JWT/Session auth | **PASS** | Uses `.properties` and authenticates requests via existing JWT/Session filter. |
| **VIII. Simplicity** | Avoid over-engineering; build for current requirements | **PASS** | Direct MongoDB aggregation/query and lightweight Spring STOMP presence events. |

---

## Project Structure

### Documentation (this feature)

```text
specs/003-real-user-contacts/
├── plan.md              # This implementation plan
├── research.md          # Architecture & technical decisions
├── data-model.md        # Entities, DTOs & presence event shapes
├── quickstart.md        # End-to-end verification walkthrough
├── contracts/           # API & WebSocket specifications
│   ├── user-directory-api.yaml
│   └── presence-websocket.yaml
├── checklists/
│   └── requirements.md  # Requirements quality checklist
└── tasks.md             # Implementation tasks (to be created by /speckit-tasks)
```

### Source Code Impact

```text
backend/
├── src/main/java/com/chatmessage/
│   ├── presentation/
│   │   ├── rest/
│   │   │   └── UserController.java             # Add GET /api/v1/users (A-Z sorted directory) & GET /presence/active-ids
│   │   ├── dto/
│   │   │   ├── UserSummaryDto.java             # Add online status field
│   │   │   └── PresenceSignalDto.java          # Presence WebSocket event DTO
│   │   └── websocket/
│   │       └── UserPresenceEventListener.java  # Listen to SessionConnected/Disconnect and broadcast /topic/presence
│   └── application/
│       └── presence/
│           └── PresenceService.java            # Track active user session IDs in memory/Redis
└── src/test/java/com/chatmessage/
    ├── presentation/rest/UserControllerTest.java
    └── application/presence/PresenceServiceTest.java

frontend/
├── src/
│   ├── api/
│   │   └── httpClient.ts
│   ├── features/
│   │   ├── user/
│   │   │   └── userService.ts                  # Add listUsers(page, size) & getActivePresenceIds()
│   │   ├── contacts/
│   │   │   ├── components/
│   │   │   │   ├── ContactTabNavigation.tsx    # 2-tab switcher ("Gần đây" / "Danh bạ")
│   │   │   │   ├── UserDirectoryList.tsx       # A-Z sorted user directory with online badges
│   │   │   │   └── RecentContactsList.tsx      # Chronological recent chats list
│   │   │   └── hooks/
│   │   │       └── usePresenceTracking.ts      # Subscribe to /topic/presence & manage online status map
│   │   └── messaging/
│   │       └── ChatView.tsx
│   └── App.tsx                                 # Wire up 2 tabs, remove mock token/placeholders
```

---

## Complexity Tracking

| Item | Why Needed | Simpler Alternative Rejected Because |
|---|---|---|
| Spring WebSocket presence event listener | Enables instant green/gray online indicator updates without polling | HTTP polling consumes excessive server bandwidth and creates visual lag |
