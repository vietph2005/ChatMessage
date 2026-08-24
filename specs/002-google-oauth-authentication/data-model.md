# Data Model: Authentication — Google OAuth 2.0 & Email/Password

**Branch**: `002-google-oauth-authentication` | **Date**: 2026-08-24

---

## Overview

The authentication feature introduces the following persistent entities (MongoDB) and ephemeral state (Redis). All MongoDB collections use `_id` as the internal MongoDB ObjectId; domain IDs are separate application-level UUIDs.

---

## MongoDB Collections

### `users`

Central user record. Created on first successful authentication (either method).

| Field | Type | Constraints | Notes |
|-------|------|-------------|-------|
| `_id` | `ObjectId` | PK | MongoDB internal |
| `userId` | `String` (UUID) | Unique, indexed | Application-level user ID |
| `authMethod` | `String` (enum) | `GOOGLE` \| `EMAIL` | Authentication method; immutable after creation |
| `email` | `String` | Unique, indexed, lowercase | Normalised to lowercase |
| `displayName` | `String` | Max 255 chars | Synced from Google on every sign-in (GOOGLE) or set at registration (EMAIL) |
| `profilePictureUrl` | `String` | Nullable | Google profile picture URL (GOOGLE) or null (EMAIL) |
| `emailVerified` | `Boolean` | Default `false` | `true` after email verification (EMAIL) or always `true` (GOOGLE) |
| `createdAt` | `Instant` | Immutable | UTC, set at account creation |
| `updatedAt` | `Instant` | Auto-updated | UTC, updated on any profile change |
| `googleSubjectId` | `String` | Unique, sparse, indexed | Google `sub` claim; null for EMAIL accounts |

**Indexes**:
- `userId` — unique
- `email` — unique
- `googleSubjectId` — unique, sparse

---

### `password_credentials`

Stores hashed passwords for EMAIL accounts only. One-to-one with `users` (EMAIL accounts).

| Field | Type | Constraints | Notes |
|-------|------|-------------|-------|
| `_id` | `ObjectId` | PK | |
| `userId` | `String` (UUID) | Unique, indexed | FK → `users.userId` |
| `passwordHash` | `String` | Non-null | BCrypt hash (work factor 12) |
| `hashAlgorithm` | `String` | Default `BCRYPT` | Supports future migration to Argon2 |
| `createdAt` | `Instant` | Immutable | |
| `updatedAt` | `Instant` | Auto-updated | Updated on password reset |

**Invariant**: Never stored or logged in plaintext. Collection is excluded from all logs and debug outputs.

---

### `email_verification_tokens`

Single-use tokens for email address verification after EMAIL registration.

| Field | Type | Constraints | Notes |
|-------|------|-------------|-------|
| `_id` | `ObjectId` | PK | |
| `tokenValue` | `String` | Unique, indexed | Cryptographically random, URL-safe base64 (32 bytes) |
| `userId` | `String` (UUID) | Indexed | FK → `users.userId` |
| `email` | `String` | | Email address to verify |
| `expiresAt` | `Instant` | | Now + 24 h at issuance |
| `consumed` | `Boolean` | Default `false` | Set to `true` on use; never deleted |
| `createdAt` | `Instant` | Immutable | |

**State transitions**: `consumed=false` → `consumed=true` (terminal; irreversible).

**TTL index**: MongoDB TTL index on `expiresAt` with `expireAfterSeconds=0` purges expired unconsumed tokens automatically.

---

### `password_reset_tokens`

Single-use, time-limited tokens for the Forgot Password flow.

| Field | Type | Constraints | Notes |
|-------|------|-------------|-------|
| `_id` | `ObjectId` | PK | |
| `tokenValue` | `String` | Unique, indexed | Cryptographically random, URL-safe base64 (32 bytes) |
| `userId` | `String` (UUID) | Indexed | FK → `users.userId` |
| `expiresAt` | `Instant` | | Now + 1 h at issuance |
| `consumed` | `Boolean` | Default `false` | Set to `true` on use; never deleted |
| `createdAt` | `Instant` | Immutable | |

**State transitions**: `consumed=false` → `consumed=true` (terminal; irreversible).

**TTL index**: MongoDB TTL index on `expiresAt` purges expired unconsumed tokens.

**Invariant**: A token that is `consumed=true` MUST be rejected even if `expiresAt` has not passed.

---

## Redis Keys (Ephemeral State)

### Session Tokens

| Key Pattern | Type | TTL | Value |
|-------------|------|-----|-------|
| `session:{token}` | Hash | 24 h | `userId`, `createdAt`, `lastActiveAt`, `deviceHint` |
| `sessions:user:{userId}` | Sorted Set | no expiry | Member = token, Score = `lastActiveAt` epoch ms |

- **LRU eviction**: When `ZCARD sessions:user:{userId}` > 5, `ZPOPMIN` removes the lowest-scored (oldest) session and its `session:{token}` key is deleted.
- **Session refresh**: On successful silent refresh, update `lastActiveAt` in the hash and update the score in the sorted set (`ZADD ... XX`).

---

### Rate-Limit Counters (Sliding Window)

| Key Pattern | Window | Limit | Purpose |
|-------------|--------|-------|---------|
| `ratelimit:resend:{email}` | 10 min | 3 requests | Verification email resend (FR-014) |
| `ratelimit:login:{email}` | 15 min lockout (5 strikes) | 5 failures | Account lockout (FR-015) |

Implemented as Redis Sorted Sets with timestamp-scored members. Lua script atomically prunes expired members and checks count.

---

### Email Delivery Error Queue

| Key Pattern | Type | Purpose |
|-------------|------|---------|
| `email:errors` | Redis List (RPUSH / BLPOP) | Stores failed email events after 3 retries for operational alerting |

---

## Entity Relationships

```
users (1) ──── (0..1) password_credentials   [EMAIL accounts only]
users (1) ──── (0..*) email_verification_tokens
users (1) ──── (0..*) password_reset_tokens
users (1) ──── (0..5) [Redis] session tokens  [LRU-bounded]
```

---

## Validation Rules Summary

| Rule | Entity | Spec Ref |
|------|--------|----------|
| Password ≥ 8 chars, ≥ 1 number or symbol | `password_credentials` | FR-011 |
| Email unique across all auth methods | `users.email` | FR-020 |
| `googleSubjectId` unique (sparse) | `users` | FR-003 |
| Verification token valid for 24 h, single-use | `email_verification_tokens` | FR-013 |
| Reset token valid for 1 h, single-use | `password_reset_tokens` | FR-018 |
| Max 5 active sessions per user | Redis sorted set | FR-021 |
| Resend verification: max 3 / 10 min | Redis rate-limit | FR-014 |
| Login lockout: 5 failures → 15 min | Redis rate-limit | FR-015 |
