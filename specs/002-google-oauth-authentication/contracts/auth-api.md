# API Contracts: Authentication

**Branch**: `002-google-oauth-authentication` | **Date**: 2026-08-24

Base URL: `https://{host}/api/v1`

All error responses follow the standard envelope:
```json
{
  "status": 401,
  "errorCode": "SESSION_EVICTED",
  "message": "Your session was ended because you signed in on another device.",
  "traceId": "abc-123"
}
```

---

## Google OAuth

### `GET /auth/google/login`
Initiates the OAuth 2.0 Authorization Code + PKCE flow.

**Response**: `302 Redirect` → Google consent screen URL (with `state`, `code_challenge`, `code_challenge_method=S256` parameters).

---

### `GET /auth/google/callback`
OAuth callback endpoint. Validates `state` (CSRF), exchanges `code` for tokens, provisions or updates user, issues session token.

**Query params**: `code`, `state`

**Success response** `200 OK`:
```json
{
  "userId": "uuid-string",
  "displayName": "Nguyen Van A",
  "profilePictureUrl": "https://lh3.googleusercontent.com/...",
  "isNewUser": true
}
```
Sets `Set-Cookie: session={token}; HttpOnly; Secure; SameSite=Strict; Max-Age=86400`

**Error responses**:

| Scenario | Status | `errorCode` |
|----------|--------|-------------|
| Missing/invalid `state` | `400` | `CSRF_STATE_MISMATCH` |
| Invalid/expired Google token | `401` | `GOOGLE_TOKEN_INVALID` |
| Google account suspended | `403` | `GOOGLE_ACCOUNT_SUSPENDED` |

---

### `POST /auth/google/refresh`
Silently refreshes session using the client-held Google refresh token.

**Request body**:
```json
{ "refreshToken": "<google-refresh-token>" }
```

**Success** `200 OK`:
```json
{ "expiresAt": "2026-08-25T22:00:00Z" }
```
Sets new `session` cookie.

**Error responses**:

| Scenario | Status | `errorCode` |
|----------|--------|-------------|
| Refresh token revoked | `401` | `REFRESH_TOKEN_REVOKED` |
| Refresh token expired | `401` | `REFRESH_TOKEN_EXPIRED` |

---

## Email & Password

### `POST /auth/register`
Register a new EMAIL account.

**Request body**:
```json
{
  "email": "user@example.com",
  "password": "S3cur3Pa$$"
}
```

**Success** `201 Created`:
```json
{ "message": "Verification email sent. Please check your inbox." }
```

**Error responses**:

| Scenario | Status | `errorCode` |
|----------|--------|-------------|
| Email already linked to Google account | `409` | `EMAIL_LINKED_TO_GOOGLE` |
| Email already linked to email/password account | `409` | `EMAIL_ALREADY_EXISTS` |
| Password too weak | `422` | `PASSWORD_TOO_WEAK` |
| Invalid email format | `422` | `INVALID_EMAIL` |

---

### `POST /auth/login`
Sign in with email and password.

**Request body**:
```json
{
  "email": "user@example.com",
  "password": "S3cur3Pa$$"
}
```

**Success** `200 OK`:
```json
{
  "userId": "uuid-string",
  "displayName": "Nguyen Van A"
}
```
Sets `session` cookie.

**Error responses**:

| Scenario | Status | `errorCode` |
|----------|--------|-------------|
| Wrong credentials | `401` | `INVALID_CREDENTIALS` |
| Account not verified | `403` | `EMAIL_NOT_VERIFIED` |
| Account locked | `423` | `ACCOUNT_LOCKED` |

---

### `POST /auth/verify-email`
Activate account via email verification link.

**Request body**:
```json
{ "token": "<verification-token>" }
```

**Success** `200 OK`:
```json
{ "message": "Email verified. You can now sign in." }
```

**Error responses**:

| Scenario | Status | `errorCode` |
|----------|--------|-------------|
| Token expired | `410` | `VERIFICATION_TOKEN_EXPIRED` |
| Token already used | `409` | `VERIFICATION_TOKEN_CONSUMED` |
| Token not found | `404` | `VERIFICATION_TOKEN_NOT_FOUND` |

---

### `POST /auth/resend-verification`
Resend verification email. Rate-limited to 3 requests / 10 min / email.

**Request body**:
```json
{ "email": "user@example.com" }
```

**Success** `202 Accepted`:
```json
{ "message": "If your account is pending verification, a new email has been sent." }
```

**Error responses**:

| Scenario | Status | `errorCode` |
|----------|--------|-------------|
| Rate limit exceeded | `429` | `RESEND_RATE_LIMIT_EXCEEDED` |

---

### `POST /auth/forgot-password`
Request a password reset email. Always returns the same response regardless of whether the email is registered (anti-enumeration — FR-017).

**Request body**:
```json
{ "email": "user@example.com" }
```

**Success** `202 Accepted`:
```json
{ "message": "If an account exists for this email, a reset link has been sent." }
```
_(No error variants exposed; always 202 to prevent account enumeration.)_

---

### `POST /auth/reset-password`
Set a new password using a valid reset token.

**Request body**:
```json
{
  "token": "<reset-token>",
  "newPassword": "N3wS3cur3Pa$$"
}
```

**Success** `200 OK`:
```json
{ "message": "Password reset successful. Please sign in with your new password." }
```

**Error responses**:

| Scenario | Status | `errorCode` |
|----------|--------|-------------|
| Token expired | `410` | `RESET_TOKEN_EXPIRED` |
| Token already used | `409` | `RESET_TOKEN_CONSUMED` |
| Token not found | `404` | `RESET_TOKEN_NOT_FOUND` |
| New password too weak | `422` | `PASSWORD_TOO_WEAK` |

---

## Session Management

### `POST /auth/logout`
Invalidate the current session.

**Request**: No body. Session identified via `session` cookie.

**Success** `204 No Content`. Clears `session` cookie.

---

## Common Headers

All authenticated endpoints require:
```
Cookie: session={token}
```

On `401 SESSION_EVICTED` or `401 SESSION_EXPIRED`, the client MUST clear local state and redirect to `/login`.
