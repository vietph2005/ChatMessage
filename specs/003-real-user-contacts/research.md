# Research: Real Users Directory & Live Contact List

## Decision 1: Directory Listing Endpoint Design & Sorting Strategy

### Context
When a user logs in, they need to view all real registered users in the "All Users" (Danh bạ) tab, sorted alphabetically (A-Z) by display name (or email if display name is not set), excluding the currently authenticated user.

### Decision
- Add `GET /api/v1/users` (or `GET /api/v1/users/directory`) to `UserController`.
- Support query parameters: `page` (default 0), `size` (default 50), and `sort` (default `displayName,asc`).
- In `UserController` / repository query:
  - Query condition: `userId != currentUserId` AND `emailVerified == true` (or all active registered users).
  - Collation/Case-insensitive sorting on `displayName` / `email`.
- Return a `Page<UserSummaryDto>` or `List<UserSummaryDto>` with headers `X-Total-Count`, `X-Page-Number`.

### Rationale
- Standard RESTful approach adhering to Constitution Principle IV (Honest APIs).
- Eliminates hardcoded or mock users by reading directly from `MongoAuthUserRepository` / MongoDB `users` collection.
- Paginated response ensures SC-005 (smooth rendering and low latency even with thousands of registered accounts).

### Alternatives Considered
- *Client-side sorting after fetching all users*: Inefficient for large datasets and breaks scalability when user base grows.
- *Reusing search endpoint with empty query*: Semantically ambiguous; a dedicated collection endpoint `GET /api/v1/users` is standard REST design.

---

## Decision 2: Real-Time Presence Tracking (Online / Offline Indicators)

### Context
User Story 4 & Clarification Q3 require showing real-time presence indicators (green dot for Online, gray dot for Offline) for users in the contact list.

### Decision
- Backend implements `PresenceService` / `UserPresenceEventListener` using Spring WebSocket lifecycle events:
  - `@EventListener SessionConnectedEvent` & `@EventListener SessionDisconnectEvent` (or STOMP CONNECT/DISCONNECT hooks).
  - Maintains active connected user IDs in an in-memory set (backed by Redis `Set` or `ConcurrentHashMap` for local clustering).
  - Broadcasts presence status changes to public topic `/topic/presence` with payload:
    ```json
    {
      "userId": "user-uuid",
      "status": "ONLINE" | "OFFLINE",
      "timestamp": "2026-08-25T15:42:00Z"
    }
    ```
- Adds `GET /api/v1/users/presence/active-ids` (or embeds `online: boolean` into `UserSummaryDto`) to initialize presence state on page load.
- Frontend subscribes to `/topic/presence` upon STOMP connection and updates local store/state accordingly.

### Rationale
- Event-driven WebSocket push architecture guarantees sub-second presence updates without expensive polling.
- Adheres to Constitution Principle V (Real-Time First Communication).

### Alternatives Considered
- *HTTP Polling for presence*: Wastes network bandwidth and causes noticeable lag in presence indicators.
- *Peer-to-peer heartbeat*: Over-complicates the client-side cryptography layer; presence is public transport metadata and safely handled by broker.

---

## Decision 3: Frontend Sidebar UI/UX Architecture & State Management

### Context
User Story 1 & Clarification Q1 require a clean 2-tab navigation in the sidebar:
1. **"Gần đây" (Recent Chats)**: Displays past active conversations, loaded from local storage / cache, ordered chronologically by last message.
2. **"Danh bạ" (All Users)**: Displays all registered accounts in the system sorted A-Z.
Both tabs share a top Search Bar for instant filtering.

### Decision
- In `frontend/src/App.tsx` (or dedicated `Sidebar` component in `frontend/src/features/contacts/`):
  - State: `activeTab: 'recent' | 'directory'`
  - Tab Switcher: Tailwind UI segmented button with smooth active transitions.
  - User selection triggers conversation activation and automatically adds/updates the user in the `recentContacts` list in `localStorage`.
  - Empty states designed specifically for both tabs:
    - Recent empty state: "Chưa có cuộc trò chuyện nào. Hãy chọn một người từ tab Danh bạ hoặc tìm kiếm để bắt đầu!"
    - Search empty state: "Không tìm thấy người dùng phù hợp."

### Rationale
- Clear separation of concerns in frontend components adhering to Constitution Principle I & II.
- Delivers a polished, professional user experience matching modern chat applications.

### Alternatives Considered
- *Single combined list*: Can overwhelm users when there are many registered accounts mixed with ongoing conversations.
