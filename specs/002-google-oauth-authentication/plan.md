# Implementation Plan: Authentication — Google OAuth 2.0 & Email/Password

**Branch**: `002-google-oauth-authentication` | **Date**: 2026-08-24 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/002-google-oauth-authentication/spec.md`

---

## Summary

Implement a dual-method authentication system for ChatMessage: Google OAuth 2.0 (Authorization Code flow with PKCE) and Email/Password. The backend uses Java 21 / Spring Boot with Spring Security; the frontend uses React + TypeScript. Key concerns include server-side token validation, CSRF protection, session lifecycle (issue, silent refresh, LRU eviction at 5 concurrent sessions, explicit sign-out), bcrypt/Argon2 password hashing, email verification, password reset with single-use tokens, and rate-limiting. Upon any first-time device authentication, the system triggers cryptographic identity key pair generation (delegated to feature `001-e2ee-1on1-messaging`).

---

## Technical Context

**Language/Version**: Java 21 LTS (backend) · TypeScript 5 / React 18 (frontend)

**Primary Dependencies**:
- Backend: Spring Boot 3.x, Spring Security 6 (OAuth2 Client + form login), Spring Data MongoDB, Spring Data Redis (Lettuce), Spring WebSocket/STOMP, JavaMail / Spring Mail
- Frontend: React 18, React Router v6, Axios (HTTP), Zustand or React Context (auth state)

**Storage**:
- MongoDB — `users`, `password_credentials`, `email_verification_tokens`, `password_reset_tokens`
- Redis — session tokens (TTL-backed), rate-limit counters (sliding window), concurrent session index (sorted set by last-active)

**Testing**:
- Backend: JUnit 5, Mockito, Testcontainers (MongoDB + Redis), Awaitility
- Frontend: Vitest, React Testing Library, Playwright (E2E)

**Target Platform**: Linux server (backend REST API on port 8080) · Browser (React SPA)

**Project Type**: Web service (backend) + Web application (frontend)

**Performance Goals**:
- Google sign-in end-to-end < 3 s (SC-002)
- Email sign-in end-to-end < 3 s (SC-009)
- First-time Google sign-up < 10 s (SC-001)
- Sign-out completes < 1 s (SC-006)
- Password reset email delivered < 60 s (SC-010)

**Constraints**:
- Session tokens max lifetime: 24 h
- Max 5 concurrent active sessions per user (LRU eviction on 6th login)
- Passwords hashed with bcrypt or Argon2 — never stored plaintext
- Google OAuth refresh tokens stored client-side only (FR-009)
- CSRF state parameter validated on every OAuth callback (FR-008)
- Resend verification email rate limit: 3 requests / 10 min / email (FR-014)
- Account lockout after 5 failed sign-in attempts: 15 min (FR-015)
- Email delivery retry: 3 attempts within 5 min on provider failure (FR-022)

**Scale/Scope**: Multi-device (up to 5 sessions/user), external transactional email provider (SendGrid / AWS SES)

---

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-checked after Phase 1 design.*

| Principle | Status | Notes |
|-----------|--------|-------|
| I. Layered Architecture | ✅ PASS | Controllers → Services → Domain → Repository/Infrastructure. Spring Security filter chain is infrastructure. |
| II. Clean Code & SOLID | ✅ PASS | Each auth method gets its own service; shared session management extracted to `SessionService`. |
| III. E2EE by Default | ✅ PASS | Auth only triggers key-pair generation (FR-004); private keys never leave the client. |
| IV. Honest APIs | ✅ PASS | All error responses: HTTP status + `errorCode` + `message` + `traceId`. No stack traces leaked. |
| V. Real-Time First | ✅ N/A | Auth does not use WebSocket; session state changes propagated via REST. |
| VI. Testing Gates | ✅ PASS | Unit + Integration (Testcontainers) + Contract + E2E coverage required. 80% overall / 90% domain. |
| VII. Security | ✅ PASS | PKCE flow, CSRF state param, bcrypt/Argon2, no secrets in code, HTTP-only Secure cookies. |
| VIII. Simplicity | ✅ PASS | No extra framework layers; Redis used only for session + rate-limit (justified). |

**Gate result: PASS — proceed to Phase 0.**

---

## Project Structure

### Documentation (this feature)

```text
specs/002-google-oauth-authentication/
├── plan.md              ← this file
├── research.md          ← Phase 0 output
├── data-model.md        ← Phase 1 output
├── quickstart.md        ← Phase 1 output
├── contracts/           ← Phase 1 output
│   ├── auth-api.md
│   └── frontend-auth-api.md
└── tasks.md             ← Phase 2 output (/speckit-tasks)
```

### Source Code (repository root)

```text
backend/
├── src/main/java/com/chatmessage/
│   ├── presentation/
│   │   └── auth/
│   │       ├── GoogleOAuthController.java
│   │       ├── EmailAuthController.java
│   │       └── dto/
│   ├── application/
│   │   └── auth/
│   │       ├── GoogleOAuthService.java
│   │       ├── EmailAuthService.java
│   │       ├── SessionService.java
│   │       ├── PasswordResetService.java
│   │       └── EmailVerificationService.java
│   ├── domain/
│   │   └── auth/
│   │       ├── User.java
│   │       ├── Session.java
│   │       ├── PasswordCredential.java
│   │       ├── PasswordResetToken.java
│   │       ├── EmailVerificationToken.java
│   │       └── AuthMethod.java  (enum: GOOGLE | EMAIL)
│   └── infrastructure/
│       ├── persistence/
│       │   ├── MongoUserRepository.java
│       │   ├── MongoPasswordResetTokenRepository.java
│       │   └── MongoEmailVerificationTokenRepository.java
│       ├── session/
│       │   └── RedisSessionRepository.java
│       ├── ratelimit/
│       │   └── RedisRateLimiter.java
│       ├── email/
│       │   └── TransactionalEmailService.java
│       └── security/
│           ├── OAuthCallbackFilter.java
│           └── SessionAuthFilter.java
└── src/test/java/com/chatmessage/
    ├── unit/auth/
    ├── integration/auth/
    └── contract/auth/

frontend/
├── src/
│   ├── features/auth/
│   │   ├── components/
│   │   │   ├── LoginPage.tsx
│   │   │   ├── RegisterPage.tsx
│   │   │   ├── ForgotPasswordPage.tsx
│   │   │   └── ResetPasswordPage.tsx
│   │   ├── hooks/
│   │   │   ├── useAuth.ts
│   │   │   ├── useGoogleOAuth.ts
│   │   │   └── useSessionRefresh.ts
│   │   ├── services/
│   │   │   └── authApi.ts
│   │   └── store/
│   │       └── authStore.ts
│   └── shared/
│       └── components/
│           └── ProtectedRoute.tsx
└── src/test/
    ├── unit/auth/
    └── e2e/auth/
```

**Structure Decision**: Web application (Option 2) — backend and frontend are separate modules in the same monorepo as established by the project constitution. Auth code is scoped under a dedicated `auth/` feature directory within each layer.

---

## Complexity Tracking

No constitution violations detected. Table not required.
