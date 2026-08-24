# Tasks: Authentication — Google OAuth 2.0 & Email/Password

**Branch**: `002-google-oauth-authentication` | **Date**: 2026-08-24
**Spec**: [spec.md](./spec.md) | **Plan**: [plan.md](./plan.md) | **Data Model**: [data-model.md](./data-model.md) | **Contracts**: [contracts/auth-api.md](./contracts/auth-api.md)

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Configure Spring Security, Redis, MongoDB, and email for the auth feature.

- [x] T001 Add Spring Security OAuth2 Client, Spring Data Redis, Spring Mail, Spring Retry dependencies to `backend/pom.xml`
- [x] T002 [P] Create `backend/src/main/java/com/chatmessage/infrastructure/security/` package structure
- [x] T003 [P] Create `backend/src/main/java/com/chatmessage/domain/auth/` package structure
- [x] T004 [P] Create `backend/src/main/java/com/chatmessage/application/auth/` package structure
- [x] T005 [P] Create `backend/src/main/java/com/chatmessage/presentation/auth/` package structure
- [x] T006 [P] Create `backend/src/main/java/com/chatmessage/infrastructure/session/` package structure
- [x] T007 [P] Create `backend/src/main/java/com/chatmessage/infrastructure/ratelimit/` package structure
- [x] T008 [P] Create `backend/src/main/java/com/chatmessage/infrastructure/email/` package structure
- [x] T009 [P] Add `frontend/src/features/auth/` directory structure (components/, hooks/, services/, store/)
- [x] T010 Configure `application-local.yml` with Google OAuth client-id/secret placeholders, Redis, MongoDB, and Mail connection properties in `backend/src/main/resources/`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Core domain entities, Redis session infrastructure, and Spring Security config that ALL user stories depend on. No user story can begin until this phase is complete.

> **⚠️ CRITICAL**: Complete this phase entirely before starting any Phase 3+ user story.

- [x] T011 Create `AuthMethod.java` enum (`GOOGLE`, `EMAIL`) in `backend/src/main/java/com/chatmessage/domain/auth/AuthMethod.java`
- [x] T012 [P] Create `User.java` MongoDB `@Document` entity with all fields (userId, authMethod, email, displayName, profilePictureUrl, emailVerified, createdAt, updatedAt, googleSubjectId) in `backend/src/main/java/com/chatmessage/domain/auth/User.java`
- [x] T013 [P] Create `Session.java` value object (token, userId, createdAt, lastActiveAt, deviceHint) in `backend/src/main/java/com/chatmessage/domain/auth/Session.java`
- [x] T014 Create `MongoAuthUserRepository.java` Spring Data repository with finders: `findByEmail`, `findByGoogleSubjectId`, `findByUserId` in `backend/src/main/java/com/chatmessage/infrastructure/persistence/MongoAuthUserRepository.java`
- [x] T015 Implement `RedisSessionRepository.java` with methods: `save(Session)`, `findByToken(String)`, `delete(String)`, `getActiveSessions(String userId)`, `evictLRU(String userId)` using sorted set + hash pattern in `backend/src/main/java/com/chatmessage/infrastructure/session/RedisSessionRepository.java`
- [x] T016 Implement LRU eviction Lua script in `RedisSessionRepository` — atomic `ZADD` + `ZCARD` + `ZPOPMIN` + `DEL` when count > 5 (FR-021)
- [x] T017 Implement `SessionService.java` with `createSession`, `validateSession`, `refreshSession`, `invalidateSession`, `invalidateAllSessions` in `backend/src/main/java/com/chatmessage/application/auth/SessionService.java`
- [x] T018 Implement `SessionAuthFilter.java` (extends `OncePerRequestFilter`) that reads session cookie, validates via `SessionService`, and populates `SecurityContextHolder` in `backend/src/main/java/com/chatmessage/infrastructure/security/SessionAuthFilter.java`
- [x] T019 Configure `SecurityFilterChain` bean: register `SessionAuthFilter`, permit `/auth/**` endpoints, require auth for all others, disable CSRF (using state-param instead), configure OAuth2 login with PKCE in `backend/src/main/java/com/chatmessage/infrastructure/security/SecurityConfig.java`
- [x] T020 [P] Implement `RedisRateLimiter.java` with sliding-window counter using sorted set + Lua script for configurable `(key, windowSeconds, maxRequests)` in `backend/src/main/java/com/chatmessage/infrastructure/ratelimit/RedisRateLimiter.java`
- [x] T021 [P] Implement `TransactionalEmailService.java` with `sendVerificationEmail(email, token)` and `sendPasswordResetEmail(email, token)` using Spring Mail + `@Async` + `@Retryable(maxAttempts=3)` in `backend/src/main/java/com/chatmessage/infrastructure/email/TransactionalEmailService.java`
- [x] T022 Create global `AuthErrorCode.java` enum with all error codes (`CSRF_STATE_MISMATCH`, `GOOGLE_TOKEN_INVALID`, `INVALID_CREDENTIALS`, `ACCOUNT_LOCKED`, `EMAIL_NOT_VERIFIED`, `SESSION_EVICTED`, `SESSION_EXPIRED`, `EMAIL_LINKED_TO_GOOGLE`, `EMAIL_ALREADY_EXISTS`, `PASSWORD_TOO_WEAK`, `RESEND_RATE_LIMIT_EXCEEDED`, etc.) in `backend/src/main/java/com/chatmessage/domain/auth/AuthErrorCode.java`
- [x] T023 Create `AuthExceptionHandler.java` (`@RestControllerAdvice`) mapping all auth exceptions to standard `{status, errorCode, message, traceId}` JSON envelope in `backend/src/main/java/com/chatmessage/presentation/auth/AuthExceptionHandler.java`
- [x] T024 [P] Create `authStore.ts` (Zustand store or React Context + useReducer) with state: `{user, isAuthenticated, isLoading}` and actions: `setUser`, `clearUser` in `frontend/src/features/auth/store/authStore.ts`
- [x] T025 [P] Create `authApi.ts` Axios instance with interceptor: on `401 SESSION_EVICTED` or `401 SESSION_EXPIRED` → clear auth store + redirect to `/login` in `frontend/src/features/auth/services/authApi.ts`
- [x] T026 Create `ProtectedRoute.tsx` component that redirects to `/login` when `isAuthenticated=false` in `frontend/src/shared/components/ProtectedRoute.tsx`

**Checkpoint**: Infrastructure complete — session lifecycle, rate limiting, email delivery, and security filter chain are operational. User story implementation can now begin.

---

## Phase 3: User Story 1 — First-Time Google Registration (Priority: P1) 🏆 MVP

**Goal**: New user clicks "Continue with Google", completes consent, and lands on chat home screen with a fully provisioned account.

**Independent Test**: Launch app as new user → complete Google OAuth flow → assert (a) `users` document created with `authMethod=GOOGLE`, (b) session cookie set, (c) user redirected to chat home.

### Implementation for US1

- [x] T027 [US1] Configure Spring Security `OAuth2LoginAuthenticationFilter` with Google provider (issuer-uri, client-id, client-secret, scope: openid, profile, email, redirect-uri) in `backend/src/main/resources/application.yml`
- [x] T028 [US1] Implement `CustomOAuth2UserService.java` (extends `DefaultOAuth2UserService`) that extracts `sub`, `email`, `name`, `picture` claims and calls `GoogleOAuthService.provisionOrUpdateUser()` in `backend/src/main/java/com/chatmessage/application/auth/CustomOAuth2UserService.java`
- [x] T029 [US1] Implement `GoogleOAuthService.java` with `provisionOrUpdateUser(sub, email, displayName, pictureUrl): User` — upsert by `googleSubjectId`, refresh `displayName`+`profilePictureUrl` on every sign-in (FR-003) in `backend/src/main/java/com/chatmessage/application/auth/GoogleOAuthService.java`
- [x] T030 [US1] Implement `OAuth2SuccessHandler.java` (`AuthenticationSuccessHandler`): calls `SessionService.createSession()`, sets `HttpOnly; Secure; SameSite=Strict` session cookie, redirects to frontend `/home` with `isNewUser` query param in `backend/src/main/java/com/chatmessage/infrastructure/security/OAuth2SuccessHandler.java`
- [x] T031 [US1] Add `GET /auth/google/login` redirect endpoint (handled by Spring Security auto-redirect) — document in `backend/src/main/java/com/chatmessage/presentation/auth/GoogleOAuthController.java`
- [x] T032 [US1] Add `GET /auth/google/callback` contract stub (Spring Security handles internally); add `GET /auth/me` endpoint returning current user from session in `GoogleOAuthController.java`
- [x] T033 [US1] Implement `useGoogleOAuth.ts` hook: `initiateGoogleLogin()` redirects to `/auth/google/login` in `frontend/src/features/auth/hooks/useGoogleOAuth.ts`
- [x] T034 [US1] Create `LoginPage.tsx` with "Continue with Google" button wired to `useGoogleOAuth.initiateGoogleLogin()` in `frontend/src/features/auth/components/LoginPage.tsx`
- [x] T035 [US1] Handle OAuth callback on frontend: parse `isNewUser` param, call `authApi.getMe()`, populate auth store, redirect to `/home` in `frontend/src/features/auth/components/OAuthCallbackHandler.tsx`
- [x] T036 [US1] Write contract test: `GoogleOAuthControllerTest#firstTimeRegistration_shouldProvisionUserAndReturnSession` — mock Google token, assert user created + session cookie set in `backend/src/test/java/com/chatmessage/contract/auth/GoogleOAuthControllerTest.java`
- [x] T037 [US1] Write integration test: `MongoUserRepositoryIT#googleUser_shouldBePersistedAndRetrievableBySubjectId` using Testcontainers MongoDB in `backend/src/test/java/com/chatmessage/integration/auth/MongoUserRepositoryIT.java`

**Checkpoint**: Google registration fully functional. New users can sign up and land on home screen.

---

## Phase 4: User Story 2 — Returning Google Sign-In (Priority: P1)

**Goal**: Existing Google user signs in and lands on conversation list within 3 seconds.

**Independent Test**: Complete US1 registration → clear session → click "Continue with Google" → assert user lands on conversation list with `authMethod=GOOGLE` and same `userId`.

### Implementation for US2

- [x] T038 [US2] Extend `GoogleOAuthService.provisionOrUpdateUser()` to detect existing user by `googleSubjectId` and return existing `User` without creating duplicate — verify `isNewUser=false` path in `backend/src/main/java/com/chatmessage/application/auth/GoogleOAuthService.java`
- [x] T039 [US2] Implement `POST /auth/google/refresh` endpoint: validate Google refresh token (from cookie/body), call Google token endpoint, issue new session token in `backend/src/main/java/com/chatmessage/presentation/auth/GoogleOAuthController.java`
- [x] T040 [US2] Implement `useSessionRefresh.ts` hook: intercept 401 → call `/auth/google/refresh` → retry original request in `frontend/src/features/auth/hooks/useSessionRefresh.ts`
- [x] T041 [US2] Write contract test: `GoogleOAuthControllerTest#returningUser_shouldRestoreSessionAndRedirectToConversationList` in `backend/src/test/java/com/chatmessage/contract/auth/GoogleOAuthControllerTest.java`
- [x] T042 [US2] Write unit test: `GoogleOAuthServiceTest#existingGoogleUser_shouldUpdateProfileOnSignIn` — assert displayName + profilePictureUrl refreshed in `backend/src/test/java/com/chatmessage/unit/auth/GoogleOAuthServiceTest.java`

**Checkpoint**: Returning Google sign-in works. US1 + US2 both independently functional.

---

## Phase 5: User Story 5 — Email & Password Registration (Priority: P1)

**Goal**: New user registers with email + password, receives verification email, activates account, and lands on home screen.

**Independent Test**: Register with test email → check MailHog → click verification link → assert `emailVerified=true` and user lands on home screen.

### Implementation for US5

- [x] T043 [P] [US5] Create `PasswordCredential.java` MongoDB `@Document` entity (userId, passwordHash, hashAlgorithm, createdAt, updatedAt) in `backend/src/main/java/com/chatmessage/domain/auth/PasswordCredential.java`
- [x] T044 [P] [US5] Create `EmailVerificationToken.java` MongoDB `@Document` entity (tokenValue, userId, email, expiresAt, consumed, createdAt) in `backend/src/main/java/com/chatmessage/domain/auth/EmailVerificationToken.java`
- [x] T045 [P] [US5] Create `MongoPasswordCredentialRepository.java` with `findByUserId` in `backend/src/main/java/com/chatmessage/infrastructure/persistence/MongoPasswordCredentialRepository.java`
- [x] T046 [P] [US5] Create `MongoEmailVerificationTokenRepository.java` with `findByTokenValue`, `findByUserId` in `backend/src/main/java/com/chatmessage/infrastructure/persistence/MongoEmailVerificationTokenRepository.java`
- [x] T047 [US5] Implement `EmailVerificationService.java`: `generateAndSendVerificationEmail(userId, email)`, `verifyToken(tokenValue): User`, `resendVerificationEmail(email)` with rate limit check (3/10 min via `RedisRateLimiter`) in `backend/src/main/java/com/chatmessage/application/auth/EmailVerificationService.java`
- [x] T048 [US5] Implement `EmailAuthService.register(email, password): void` — validate password complexity, check email uniqueness (FR-020), create unverified `User` + `PasswordCredential` (BCrypt work=12), call `EmailVerificationService.generateAndSendVerificationEmail()` in `backend/src/main/java/com/chatmessage/application/auth/EmailAuthService.java`
- [x] T049 [US5] Implement `POST /auth/register` endpoint wired to `EmailAuthService.register()` in `backend/src/main/java/com/chatmessage/presentation/auth/EmailAuthController.java`
- [x] T050 [US5] Implement `POST /auth/verify-email` endpoint wired to `EmailVerificationService.verifyToken()` in `EmailAuthController.java`
- [x] T051 [US5] Implement `POST /auth/resend-verification` endpoint wired to `EmailVerificationService.resendVerificationEmail()` in `EmailAuthController.java`
- [x] T052 [US5] Create `RegisterPage.tsx` with email/password form, client-side validation (≥8 chars, ≥1 number or symbol), and submission wired to `authApi.register()` in `frontend/src/features/auth/components/RegisterPage.tsx`
- [x] T053 [US5] Create `EmailVerificationPending.tsx` page showing "Check your inbox" message with resend button wired to `authApi.resendVerification()` in `frontend/src/features/auth/components/EmailVerificationPending.tsx`
- [x] T054 [US5] Write contract test: `EmailAuthControllerTest#registration_shouldCreateUnverifiedAccountAndReturn201` in `backend/src/test/java/com/chatmessage/contract/auth/EmailAuthControllerTest.java`
- [x] T055 [US5] Write contract test: `EmailAuthControllerTest#register_withExistingGoogleEmail_shouldReturn409WithLinkedToGoogleCode` in `EmailAuthControllerTest.java`
- [x] T056 [US5] Write integration test: `EmailVerificationServiceIT#verifyToken_shouldActivateAccountAndSetEmailVerifiedTrue` using Testcontainers in `backend/src/test/java/com/chatmessage/integration/auth/EmailVerificationServiceIT.java`

**Checkpoint**: Email registration + verification fully functional.

---

## Phase 6: User Story 6 — Email & Password Sign-In (Priority: P1)

**Goal**: Verified email/password user signs in and reaches conversation list in < 3 seconds.

**Independent Test**: Register + verify US5 account → sign in with correct credentials → assert session cookie set and user lands on conversation list.

### Implementation for US6

- [x] T057 [US6] Implement `EmailAuthService.login(email, password): Session` — load user, check `emailVerified`, check lockout (Redis rate limit), verify BCrypt hash, create session in `backend/src/main/java/com/chatmessage/application/auth/EmailAuthService.java`
- [x] T058 [US6] Implement account lockout: after 5 failed attempts in Redis (`ratelimit:login:{email}`), lock for 15 min — return `ACCOUNT_LOCKED` on further attempts (FR-015) in `EmailAuthService.java`
- [x] T059 [US6] Implement `POST /auth/login` endpoint wired to `EmailAuthService.login()` in `backend/src/main/java/com/chatmessage/presentation/auth/EmailAuthController.java`
- [x] T060 [US6] Create `SignInPage.tsx` with email/password form, error messages for `INVALID_CREDENTIALS`, `ACCOUNT_LOCKED`, `EMAIL_NOT_VERIFIED` in `frontend/src/features/auth/components/SignInPage.tsx`
- [x] T061 [US6] Wire "Resend verification" link on `EMAIL_NOT_VERIFIED` error in `SignInPage.tsx`
- [x] T062 [US6] Write contract test: `EmailAuthControllerTest#login_withCorrectCredentials_shouldReturn200AndSetCookie` in `EmailAuthControllerTest.java`
- [x] T063 [US6] Write contract test: `EmailAuthControllerTest#login_after5FailedAttempts_shouldReturn423WithAccountLockedCode` in `EmailAuthControllerTest.java`
- [x] T064 [US6] Write unit test: `EmailAuthServiceTest#login_withUnverifiedAccount_shouldThrowEmailNotVerifiedException` in `backend/src/test/java/com/chatmessage/unit/auth/EmailAuthServiceTest.java`

**Checkpoint**: Email sign-in + lockout fully functional. All P1 user stories complete.

---

## Phase 7: User Story 3 — Session Expiry & Silent Refresh (Priority: P2)

**Goal**: Active session silently refreshes; revoked session redirects to sign-in screen with clear message.

**Independent Test**: Simulate token expiry event → assert (a) active Google session refreshes silently, (b) revoked Google session redirects to sign-in with message "Your session has ended. Please sign in again."

### Implementation for US3

- [x] T065 [US3] Implement `GET /auth/google/refresh` endpoint that accepts refresh token, calls Google token endpoint, issues new session cookie in `backend/src/main/java/com/chatmessage/presentation/auth/GoogleOAuthController.java`
- [x] T066 [US3] Implement `SessionService.handleRefreshFailure()`: clear local session, return `REFRESH_TOKEN_REVOKED` or `REFRESH_TOKEN_EXPIRED` error code in `backend/src/main/java/com/chatmessage/application/auth/SessionService.java`
- [x] T067 [US3] Implement `useSessionRefresh.ts` hook: check `lastActiveAt` on mount and on user action — if within 5 min of expiry, call `/auth/google/refresh` silently in `frontend/src/features/auth/hooks/useSessionRefresh.ts`
- [x] T068 [US3] Handle `REFRESH_TOKEN_REVOKED` in Axios interceptor: clear auth store + show message "Your session has ended. Please sign in again." + redirect to `/login` in `frontend/src/features/auth/services/authApi.ts`
- [x] T069 [US3] Write contract test: `GoogleOAuthControllerTest#silentRefresh_withValidRefreshToken_shouldIssueNewSessionCookie` in `GoogleOAuthControllerTest.java`
- [x] T070 [US3] Write contract test: `GoogleOAuthControllerTest#silentRefresh_withRevokedToken_shouldReturn401WithRevocationCode` in `GoogleOAuthControllerTest.java`

**Checkpoint**: Silent refresh and revocation handling complete.

---

## Phase 8: User Story 4 — Sign-Out (Priority: P2)

**Goal**: User signs out; server session invalidated; all authenticated routes become inaccessible within 1 second.

**Independent Test**: Sign in → call POST /auth/logout → assert session cookie cleared + next authenticated request returns 401.

### Implementation for US4

- [x] T071 [US4] Implement `POST /auth/logout` endpoint: call `SessionService.invalidateSession(token)`, clear `session` cookie, return `204 No Content` in `backend/src/main/java/com/chatmessage/presentation/auth/SessionController.java`
- [x] T072 [US4] Handle offline sign-out: if server call fails, clear local session anyway + queue invalidation for next reconnect using `localStorage` flag in `frontend/src/features/auth/services/authApi.ts`
- [x] T073 [US4] Add "Sign out" button in app navbar wired to `authApi.logout()` + clear auth store + redirect to `/` in `frontend/src/shared/components/NavBar.tsx`
- [x] T074 [US4] Write contract test: `SessionControllerTest#logout_shouldInvalidateSessionAndClearCookie` in `backend/src/test/java/com/chatmessage/contract/auth/SessionControllerTest.java`
- [x] T075 [US4] Write contract test: `SessionControllerTest#accessProtectedRoute_afterLogout_shouldReturn401` in `SessionControllerTest.java`

**Checkpoint**: Sign-out fully functional.

---

## Phase 9: User Story 7 — Forgot Password / Password Reset (Priority: P2)

**Goal**: User resets password via email link; old sessions invalidated; new password grants access.

**Independent Test**: Trigger forgot password → click reset link in MailHog → set new password → assert old password rejected + new password works + old sessions return 401.

### Implementation for US7

- [x] T076 [P] [US7] Create `PasswordResetToken.java` MongoDB `@Document` entity (tokenValue, userId, expiresAt, consumed, createdAt) in `backend/src/main/java/com/chatmessage/domain/auth/PasswordResetToken.java`
- [x] T077 [P] [US7] Create `MongoPasswordResetTokenRepository.java` with `findByTokenValue` in `backend/src/main/java/com/chatmessage/infrastructure/persistence/MongoPasswordResetTokenRepository.java`
- [x] T078 [US7] Implement `PasswordResetService.java`: `initiateReset(email)` — always returns same response (FR-017), `resetPassword(token, newPassword)` — validate token, hash new password, invalidate all sessions (FR-018) in `backend/src/main/java/com/chatmessage/application/auth/PasswordResetService.java`
- [x] T079 [US7] Implement `POST /auth/forgot-password` endpoint (always 202 regardless of email existence) in `backend/src/main/java/com/chatmessage/presentation/auth/EmailAuthController.java`
- [x] T080 [US7] Implement `POST /auth/reset-password` endpoint wired to `PasswordResetService.resetPassword()` in `EmailAuthController.java`
- [x] T081 [US7] Create `ForgotPasswordPage.tsx` with email input form and confirmation message in `frontend/src/features/auth/components/ForgotPasswordPage.tsx`
- [x] T082 [US7] Create `ResetPasswordPage.tsx` with new password + confirm fields, complexity validation, error handling for expired/consumed token in `frontend/src/features/auth/components/ResetPasswordPage.tsx`
- [x] T083 [US7] Write contract test: `EmailAuthControllerTest#forgotPassword_withUnregisteredEmail_shouldReturn202SameAsRegistered` (anti-enumeration) in `EmailAuthControllerTest.java`
- [x] T084 [US7] Write contract test: `EmailAuthControllerTest#resetPassword_withConsumedToken_shouldReturn409` in `EmailAuthControllerTest.java`
- [x] T085 [US7] Write integration test: `PasswordResetServiceIT#resetPassword_shouldInvalidateAllExistingSessions` using Testcontainers in `backend/src/test/java/com/chatmessage/integration/auth/PasswordResetServiceIT.java`

**Checkpoint**: Full password reset flow functional. All P2 user stories complete.

---

## Phase 10: Polish & Cross-Cutting Concerns

**Purpose**: Security hardening, observability, and final validation across all stories.

- [x] T086 [P] Add MDC `traceId` to all auth exception responses via `AuthExceptionHandler` in `backend/src/main/java/com/chatmessage/presentation/auth/AuthExceptionHandler.java`
- [x] T087 [P] Add structured logging (SLF4J) for all auth events: sign-in success/failure, session created/evicted/expired, sign-out, password reset in `GoogleOAuthService.java`, `EmailAuthService.java`, `SessionService.java`
- [x] T088 [P] Configure MongoDB TTL index on `email_verification_tokens.expiresAt` and `password_reset_tokens.expiresAt` in `backend/src/main/java/com/chatmessage/infrastructure/persistence/MongoIndexConfig.java`
- [x] T089 [P] Add `redis:errors` queue consumer that logs failed email delivery events to observability system in `backend/src/main/java/com/chatmessage/infrastructure/email/EmailErrorConsumer.java`
- [x] T090 Write unit test: `RedisRateLimiterTest#slidingWindow_shouldRejectRequestsAboveLimit` in `backend/src/test/java/com/chatmessage/unit/auth/RedisRateLimiterTest.java`
- [x] T091 Write unit test: `SessionServiceTest#sixthSession_shouldEvictLeastRecentlyActiveSession` in `backend/src/test/java/com/chatmessage/unit/auth/SessionServiceTest.java`
- [x] T092 [P] Write Playwright E2E test: `auth.spec.ts` covering Google sign-up happy path (mock Google provider) in `frontend/src/test/e2e/auth/auth.spec.ts`
- [x] T093 [P] Write Playwright E2E test: `auth.spec.ts` covering email register → verify → sign-in → sign-out flow in `frontend/src/test/e2e/auth/auth.spec.ts`
- [x] T094 Run `quickstart.md` validation scenarios against local stack and confirm all 8 scenarios pass
- [x] T095 Verify JaCoCo coverage report: overall ≥ 80%, domain layer ≥ 90% in `backend/` (`./mvnw verify`)

---

## Dependencies & Execution Order

### Phase Dependencies

```
Phase 1 (Setup)
    └── Phase 2 (Foundational)  ← BLOCKS all user stories
            ├── Phase 3 (US1 Google Registration) [P1] ← MVP
            ├── Phase 4 (US2 Google Sign-In)      [P1]
            ├── Phase 5 (US5 Email Registration)  [P1]
            ├── Phase 6 (US6 Email Sign-In)       [P1] ← depends on US5 entities
            ├── Phase 7 (US3 Silent Refresh)      [P2]
            ├── Phase 8 (US4 Sign-Out)             [P2]
            └── Phase 9 (US7 Password Reset)       [P2] ← depends on US5/US6 entities
                    └── Phase 10 (Polish)
```

### User Story Dependencies

| Story | Priority | Depends On | Can Parallel With |
|-------|----------|------------|-------------------|
| US1 Google Registration | P1 | Phase 2 | US5 |
| US2 Google Sign-In | P1 | Phase 2, US1 entities | US5, US6 |
| US5 Email Registration | P1 | Phase 2 | US1, US2 |
| US6 Email Sign-In | P1 | Phase 2, US5 entities | US1, US2 |
| US3 Silent Refresh | P2 | US1, US2 complete | US4, US5, US6 |
| US4 Sign-Out | P2 | Phase 2 | US3, US7 |
| US7 Password Reset | P2 | US5, US6 complete | US3, US4 |

### Parallel Opportunities

- **Phase 2**: T012, T013, T020, T021, T022, T023, T024, T025, T026 can run in parallel
- **Within US5**: T043, T044, T045, T046 can run in parallel (different files)
- **Within Polish**: T086, T087, T088, T089, T090, T091, T092, T093 can run in parallel

---

## Parallel Example: Phase 2 Foundation

```bash
# Can run simultaneously (different files, no dependencies):
Task: "T012 Create User.java entity"
Task: "T013 Create Session.java value object"
Task: "T020 Implement RedisRateLimiter.java"
Task: "T021 Implement TransactionalEmailService.java"
Task: "T024 Create authStore.ts"
Task: "T025 Create authApi.ts"
```

---

## Implementation Strategy

### MVP First — P1 Stories Only

1. ✅ Complete **Phase 1** (Setup)
2. ✅ Complete **Phase 2** (Foundational — critical blocker)
3. ✅ Complete **Phase 3** (US1 — Google Registration)
4. **STOP & VALIDATE**: New user can sign up via Google and reach home screen
5. Complete **Phase 4** (US2 — Google Sign-In)
6. Complete **Phase 5** (US5 — Email Registration)
7. Complete **Phase 6** (US6 — Email Sign-In)
8. **STOP & VALIDATE**: All P1 authentication paths functional → **Deploy MVP**

### Incremental P2 Delivery

9. Complete Phase 7 (US3) → Phase 8 (US4) → Phase 9 (US7)
10. Complete Phase 10 (Polish)
11. **Final validation**: Run all quickstart.md scenarios

### Parallel Team Strategy (3 developers)

After Phase 2 complete:
- **Dev A**: Phase 3 (US1) + Phase 4 (US2) — Google OAuth flows
- **Dev B**: Phase 5 (US5) + Phase 6 (US6) — Email auth flows
- **Dev C**: Phase 7 (US3) + Phase 8 (US4) + Phase 9 (US7) — Session lifecycle + password reset

---

## Notes

- `[P]` tasks = different files, no in-flight dependencies — safe to run in parallel
- `[US#]` label maps each task to its user story for traceability
- Commit after each completed phase checkpoint
- Verify coverage after each phase: `./mvnw verify` (backend), `npm run test -- --coverage` (frontend)
- Never store plaintext passwords or Google refresh tokens server-side
- All secrets (GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET, MAIL credentials) via environment variables only
