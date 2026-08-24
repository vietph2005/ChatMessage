# Quickstart Validation Guide: Authentication

**Branch**: `002-google-oauth-authentication` | **Date**: 2026-08-24

This guide documents the runnable validation scenarios that prove the authentication feature works end-to-end. It is not a full test suite — see `tasks.md` for implementation details.

---

## Prerequisites

1. **Docker** installed (for Testcontainers / local stack)
2. **Java 21** and **Maven** installed
3. **Node 20+** and **npm** installed
4. Google OAuth credentials configured:
   ```bash
   export GOOGLE_CLIENT_ID=<your-client-id>
   export GOOGLE_CLIENT_SECRET=<your-client-secret>
   ```
5. Transactional email service configured (or use [MailHog](https://github.com/mailhog/MailHog) locally):
   ```bash
   docker run -d -p 1025:1025 -p 8025:8025 mailhog/mailhog
   export MAIL_HOST=localhost MAIL_PORT=1025
   ```

---

## Starting the Stack

```bash
# Terminal 1 — Backend
cd backend
./mvnw spring-boot:run \
  -Dspring-boot.run.profiles=local \
  -DGOOGLE_CLIENT_ID=$GOOGLE_CLIENT_ID \
  -DGOOGLE_CLIENT_SECRET=$GOOGLE_CLIENT_SECRET \
  -DMAIL_HOST=$MAIL_HOST \
  -DMAIL_PORT=$MAIL_PORT

# Terminal 2 — Frontend
cd frontend
npm install
npm run dev
```

Backend runs on `http://localhost:8080`, frontend on `http://localhost:5173`.

---

## Scenario 1 — Google First-Time Registration (US1 / SC-001)

**Goal**: New user signs up via Google, lands on chat home screen in < 10 s.

```bash
# Automated contract test (mocked Google token):
cd backend
./mvnw test -pl src/test/java/com/chatmessage/contract/auth \
  -Dtest=GoogleOAuthControllerTest#firstTimeRegistration_shouldProvisionUserAndReturnSession
```

**Manual validation**:
1. Open `http://localhost:5173`
2. Click **"Continue with Google"**
3. Complete Google consent screen
4. **Expected**: Redirected to chat home screen. MongoDB `users` collection contains new document with `authMethod=GOOGLE`.

---

## Scenario 2 — Returning Google Sign-In (US2 / SC-002)

**Goal**: Existing user signs in in < 3 s.

```bash
./mvnw test -Dtest=GoogleOAuthControllerTest#returningUser_shouldRestoreSessionAndRedirect
```

**Manual validation**:
1. Complete Scenario 1
2. Clear browser cookies (sign out)
3. Click **"Continue with Google"** again
4. **Expected**: Lands on conversation list within 3 seconds of clicking.

---

## Scenario 3 — Email Registration & Verification (US5 / SC-008)

**Goal**: User registers with email, receives verification email, activates account.

```bash
./mvnw test -Dtest=EmailAuthControllerTest#registration_shouldCreateUnverifiedAccountAndSendEmail
```

**Manual validation**:
1. Click **"Register with Email"**
2. Enter `test@example.com` and password `Test123!`
3. Open MailHog at `http://localhost:8025` → find verification email
4. Click verification link
5. **Expected**: Account activated, user redirected to chat home screen.

---

## Scenario 4 — Account Lockout (US6 / FR-015 / SC-011)

**Goal**: After 5 failed login attempts, account locked for 15 min.

```bash
./mvnw test -Dtest=EmailAuthControllerTest#after5FailedAttempts_accountShouldBeLocked
```

**Expected**: 6th attempt returns `HTTP 423` with `errorCode: ACCOUNT_LOCKED`.

---

## Scenario 5 — Concurrent Session LRU Eviction (FR-021)

**Goal**: 6th device login evicts the oldest session.

```bash
./mvnw test -Dtest=SessionServiceTest#sixthSession_shouldEvictLeastRecentlyActiveSession
```

**Manual validation**:
1. Sign in from 5 different browser profiles (or use curl with different cookies)
2. Sign in from a 6th profile
3. **Expected**: First session's next request returns `HTTP 401` with `errorCode: SESSION_EVICTED`.

---

## Scenario 6 — Silent Session Refresh (US3 / SC-003)

**Goal**: Session refreshes transparently before expiry.

```bash
./mvnw test -Dtest=GoogleOAuthControllerTest#silentRefresh_shouldIssueNewSessionWithoutInterruption
```

**Expected**: No login prompt shown to the user; new session cookie set with fresh TTL.

---

## Scenario 7 — Sign-Out (US4 / SC-006)

**Goal**: Sign-out completes in < 1 s; all authenticated routes inaccessible.

```bash
./mvnw test -Dtest=SessionControllerTest#logout_shouldInvalidateSessionAndClearCookie
```

**Manual validation**:
1. Sign in
2. Click **"Sign out"**
3. Press browser back button to a protected route
4. **Expected**: Redirected to landing page, no authenticated content visible.

---

## Scenario 8 — Password Reset Flow (US7 / SC-010)

**Goal**: Reset link delivered < 60 s; old sessions invalidated after reset.

```bash
./mvnw test -Dtest=PasswordResetControllerTest#resetFlow_shouldInvalidateOldSessionsAndAllowNewLogin
```

**Manual validation**:
1. Click **"Forgot password?"**
2. Enter registered email address
3. Open MailHog → click reset link
4. Enter new password
5. **Expected**: Redirected to chat home, old session cookies rejected with `HTTP 401`.

---

## Running Full Test Suite

```bash
# Backend — all levels
cd backend
./mvnw verify

# Frontend — unit + component tests
cd frontend
npm run test

# E2E (requires full stack running)
cd frontend
npx playwright test --project=chromium
```

**Coverage thresholds** (enforced by CI):
- Overall: ≥ 80% line + branch
- Domain layer: ≥ 90%

---

## Data Model Reference

→ See [data-model.md](../data-model.md)

## API Contract Reference

→ See [contracts/auth-api.md](../contracts/auth-api.md)
