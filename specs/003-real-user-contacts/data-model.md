# Data Model: Real Users Directory & Live Contact List

## Entities

### 1. UserSummary (DTO / Client Entity)
Represents a lightweight public profile of a registered user available to other authenticated users in the directory and search results.

| Field | Type | Required | Description |
|---|---|---|---|
| `userId` | `String` (UUID) | Yes | Unique identifier of the registered user |
| `email` | `String` | Yes | User's registered email address |
| `displayName` | `String` | Yes | Public display name (defaults to email username if unset) |
| `profilePictureUrl` | `String` | No | URL to avatar image |
| `online` | `Boolean` | No | Real-time presence status (true = Online, false = Offline) |
| `hasPrekeys` | `Boolean` | No | Whether the user has uploaded their E2EE public key bundle |

### 2. PresenceSignal (Event / Transport DTO)
WebSocket event payload broadcasted when a user connects or disconnects.

| Field | Type | Required | Description |
|---|---|---|---|
| `userId` | `String` (UUID) | Yes | User whose presence status changed |
| `status` | `String` (`ONLINE` \| `OFFLINE`) | Yes | New presence status |
| `timestamp` | `String` (ISO 8601) | Yes | Event timestamp |

### 3. RecentContact (Client Local Storage Entity)
Represents a conversation entry in the local user's Recent Chats list.

| Field | Type | Required | Description |
|---|---|---|---|
| `id` | `String` (UUID) | Yes | Unique identifier of the contact (matches `userId`) |
| `name` | `String` | Yes | Contact's display name |
| `email` | `String` | No | Contact's email address |
| `avatarUrl` | `String` | No | Contact's avatar picture URL |
| `lastInteractionAt` | `String` (ISO 8601) | No | Timestamp of the last sent/received message |
| `lastMessagePreview` | `String` | No | Optional snippet or status |

---

## State Transitions

### User Presence Lifecycle
```
[User Disconnected / Offline]
       │
       ▼ (STOMP Connect / SessionConnectedEvent)
[User Online] ── Broadcast ONLINE to /topic/presence
       │
       ▼ (STOMP Disconnect / SessionDisconnectEvent)
[User Offline] ── Broadcast OFFLINE to /topic/presence
```

---

## Validation & Business Rules

1. **Self-Exclusion Invariant**: A user MUST NEVER see themselves in `GET /api/v1/users` or `GET /api/v1/users/search`.
2. **Alphabetical Ordering**: The `/api/v1/users` directory endpoint MUST return users sorted A-Z by `displayName` (case-insensitive) as the primary sort key.
3. **Data Protection Invariant**: `UserSummary` MUST NEVER expose sensitive attributes such as hashed passwords, verification tokens, or private encryption keys.
