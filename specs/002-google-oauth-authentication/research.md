# Research: Authentication — Google OAuth 2.0 & Email/Password

**Branch**: `002-google-oauth-authentication` | **Date**: 2026-08-24

---

## 1. Google OAuth 2.0 with PKCE in Spring Boot

**Decision**: Use Spring Security 6's built-in `spring-boot-starter-oauth2-client` with Authorization Code + PKCE flow. The `OAuth2LoginAuthenticationFilter` handles the redirect and callback automatically. Custom `OAuth2UserService` extracts claims and provisions/updates the ChatMessage user account.

**Rationale**: Native Spring Security support minimises boilerplate, is well-tested, and handles PKCE (`code_challenge` / `code_verifier`) transparently since Spring Security 5.7. No third-party library needed.

**Alternatives considered**:
- Manual token exchange using `RestTemplate` — rejected (more error-prone, no built-in PKCE).
- Nimbus JOSE+JWT directly — rejected (overkill; Spring Security wraps it already).

---

## 2. Server-Side Token Validation (FR-002)

**Decision**: Validate Google ID tokens using Google's public JWKS endpoint (`https://www.googleapis.com/oauth2/v3/certs`). Spring Security's `NimbusJwtDecoder` fetches and caches the JWKS automatically. Additional claim validation: `iss`, `aud` (must match client ID), `exp`.

**Rationale**: Server-side validation prevents token forgery. JWKS caching reduces latency. This is the Google-recommended approach.

**Alternatives considered**:
- Calling Google's `tokeninfo` endpoint per request — rejected (network call per auth adds latency, not scalable).

---

## 3. Session Token Storage & Lifecycle

**Decision**: Session tokens are opaque random UUIDs (128-bit, URL-safe base64). Stored in Redis as `session:{token}` with TTL = 24 h. A sorted set `sessions:user:{userId}` tracks all active sessions, scored by last-active timestamp, enabling O(log N) LRU eviction. Served to web clients as `HttpOnly; Secure; SameSite=Strict` cookies.

**Rationale**: Redis TTL-based expiry is atomic and requires no cleanup jobs. Sorted sets enable efficient LRU lookup without full scan. HttpOnly cookies prevent XSS token theft.

**Alternatives considered**:
- JWT (stateless) — rejected: can't revoke individual sessions or enforce concurrent session limit without a denylist (which reintroduces server-side state).
- MongoDB for session storage — rejected: Redis provides sub-millisecond reads and native TTL, better suited for hot-path auth.

---

## 4. Google Refresh Token — Client-Side Only (FR-009)

**Decision**: The Google OAuth refresh token is stored exclusively in the browser's `HttpOnly` cookie alongside the session token, or in the platform's secure enclave on mobile. The backend never persists it. Silent refresh is triggered by the client when the session token is within 5 minutes of expiry; the client sends the refresh token to the backend's `/auth/google/refresh` endpoint, which calls Google's token endpoint and issues a new session token.

**Rationale**: Aligns with FR-009 (no server-side storage of refresh tokens) and reduces breach impact — a database leak does not expose refresh tokens.

**Alternatives considered**:
- Server-side refresh token store encrypted at rest — rejected: violates FR-009 explicitly.

---

## 5. Password Hashing — bcrypt vs Argon2 (FR-012)

**Decision**: Use **BCrypt** with work factor 12 via Spring Security's `BCryptPasswordEncoder`. Argon2 is available via `Argon2PasswordEncoder` if the team upgrades.

**Rationale**: BCrypt work factor 12 provides ~250 ms hash time on modern hardware — strong enough for v1 and well-supported in Spring Security without native library dependencies. Argon2 is theoretically stronger (memory-hard) but requires `bouncycastle` or native bindings; defer to v2.

**Alternatives considered**:
- PBKDF2 — rejected: not memory-hard, weaker against GPU attacks.
- Argon2 (Spring Security 5.8+) — deferred: requires additional native dependency; worth upgrading in v2.

---

## 6. Email Delivery & Retry (FR-013, FR-016, FR-022)

**Decision**: Use Spring Mail with an async `@Async` wrapper backed by a bounded `ThreadPoolTaskExecutor`. On failure, retry up to 3 times with exponential backoff (1 s, 2 s, 4 s) within a 5-minute window using Spring Retry (`@Retryable`). If all retries fail, push the failure event to an internal error queue (Redis List) for observability and alert.

**Rationale**: Spring Retry integrates cleanly with Spring Boot and requires no additional broker. Exponential backoff reduces thundering-herd on transient provider outages. The Redis error queue enables operational alerting without a full message broker for v1.

**Alternatives considered**:
- RabbitMQ / Kafka for email queue — deferred: too heavy for v1; Redis list is sufficient.
- Synchronous send with user-facing wait — rejected: blocks HTTP thread and degrades perceived latency.

---

## 7. Rate Limiting (FR-014, FR-015)

**Decision**: Implement a **sliding-window counter** in Redis using a sorted set per key (e.g., `ratelimit:resend:{email}`, `ratelimit:login:{email}`). Each request adds a timestamped member; expired members (outside the window) are pruned with `ZREMRANGEBYSCORE`. Count remaining members to enforce the limit.

**Rationale**: Sliding window is more accurate than fixed-window (no boundary-burst attacks). Redis sorted sets are atomic with Lua scripts, eliminating race conditions. No external rate-limit library needed.

**Alternatives considered**:
- Token bucket with Redis — more complex to implement correctly; overkill for v1.
- In-memory `ConcurrentHashMap` — rejected: doesn't survive restarts and doesn't work in clustered deployments.

---

## 8. CSRF Protection for OAuth Callback (FR-008)

**Decision**: Generate a cryptographically random `state` parameter (32-byte URL-safe base64) at the start of the OAuth flow, store it in the session (Redis), and validate it on callback. Spring Security's `OAuth2AuthorizationRequestRepository` handles this automatically with `HttpSessionOAuth2AuthorizationRequestRepository`.

**Rationale**: Built-in Spring Security behavior; no custom code needed beyond configuration. Per RFC 6749 §10.12.

**Alternatives considered**:
- Custom HMAC-signed state — not needed; Spring's built-in implementation is sufficient and audited.

---

## 9. Concurrent Session LRU Eviction (FR-021)

**Decision**: When a new session is created, run a Lua script atomically on Redis:
1. `ZADD sessions:user:{userId} {now} {token}` — add new session.
2. `ZCARD sessions:user:{userId}` — check count.
3. If count > 5: `ZPOPMIN sessions:user:{userId}` — remove oldest (LRU).
4. `DEL session:{evictedToken}` — invalidate evicted session.

The evicted session's next API call returns `HTTP 401` with error code `SESSION_EVICTED` and message "Your session was ended because you signed in on another device."

**Rationale**: Lua script guarantees atomicity without distributed locks. Redis sorted set by last-active timestamp enables O(log N) LRU with a single command. The 401 + `SESSION_EVICTED` code lets the frontend display a targeted message.

---

## 10. Frontend Auth State Management

**Decision**: Use **React Context + useReducer** (or lightweight Zustand store) for auth state. `ProtectedRoute` wraps authenticated pages and redirects to `/login` on `401`. Silent refresh is handled by an Axios interceptor that detects 401 on session expiry and calls `/auth/google/refresh` before retrying the original request.

**Rationale**: Avoids heavy state libraries for a well-scoped feature. Axios interceptor pattern is standard and testable with mocked adapters.

**Alternatives considered**:
- Redux Toolkit — rejected: overkill for auth state alone; can adopt project-wide later if needed.
