# Feature Specification: Authentication — Google OAuth 2.0 & Email/Password

**Feature Branch**: `002-google-oauth-authentication`

**Created**: 2026-08-24

**Status**: Draft

**Version**: 0.2 (DRAFT) | **Owner**: @your-name

---

## Clarifications

### Session 2026-08-24

- Q: Khi người dùng cố đăng ký bằng email/password với email đã liên kết tài khoản Google OAuth, hệ thống xử lý thế nào? → A: Reject đăng ký, hiển thị thông báo "An account linked to this email already exists via Google" kèm nút "Continue with Google".
- Q: Khi người dùng yêu cầu gửi lại email xác minh tài khoản (resend verification email), hệ thống nên áp dụng giới hạn tần suất như thế nào? → A: Tối đa 3 lần mỗi 10 phút; vượt ngưỡng thì từ chối với thông báo thời gian chờ.
- Q: Khi người dùng đăng nhập trên hơn 5 thiết bị đồng thời, hệ thống nên xử lý thiết bị thứ 6 trở đi như thế nào? → A: Cho phép đăng nhập, tự động thu hồi session của thiết bị ít hoạt động nhất (LRU eviction) khi vượt ngưỡng 5 session đồng thời và phải thông báo cho người dùng
- Q: Khi dịch vụ email bên ngoài bị gián đoạn, hệ thống không thể gửi email xác minh hoặc reset mật khẩu — người dùng nên nhận được phản hồi gì? → A: Hiển thị optimistic “Email đang được gửi”, retry tự động tối đa 3 lần trong 5 phút; nếu vẫn thất bại thì hiển thị lỗi rõ ràng và cho phép yêu cầu lại.
- Q: Khi display name hoặc ảnh đại diện Google thay đổi giữa các phiên đăng nhập, hệ thống đồng bộ khi nào? → A: Đồng bộ mỗi lần đăng nhập thành công qua Google, tại bước token validation.

---

## User Scenarios & Testing *(mandatory)*

### User Story 1 — First-Time Registration via Google (Priority: P1)

A new user who has never used ChatMessage before clicks "Continue with Google" on the login/registration screen. The system redirects them to Google's consent screen, the user grants permission, and upon returning to the app the user has a fully provisioned account — including a newly generated identity key pair stored securely on their device — and is taken directly into the chat home screen. No separate registration form is required.

**Why this priority**: This is the sole entry point into the system. Without working Google authentication no user can access any other feature, including E2EE messaging.

**Independent Test**: Can be fully tested by launching the app as a new user, completing the Google OAuth flow, and asserting that (a) a new user record is created, (b) a cryptographic identity key pair has been generated and stored locally on the device, and (c) the user is shown the chat home screen without any additional steps.

**Acceptance Scenarios**:

1. **Given** a visitor who has no existing ChatMessage account, **When** they click "Continue with Google" and complete Google's consent screen, **Then** a new ChatMessage account is created, a cryptographic identity key pair is generated on their device, and they are redirected to the chat home screen.
2. **Given** Google returns a valid OAuth token, **When** the system validates the token, **Then** the user's profile (display name, profile picture) is automatically populated from their Google account.
3. **Given** the user closes the browser or cancels the Google consent screen before granting permissions, **When** they return to the app, **Then** no account is created and the user is returned to the landing page with a dismissible error message.
4. **Given** Google returns an invalid or expired token, **When** the system attempts to validate it, **Then** authentication fails gracefully and the user is shown a human-readable error prompt to try again.

---

### User Story 2 — Returning User Sign-In via Google (Priority: P1)

An existing ChatMessage user opens the app and clicks "Continue with Google". The system recognises their Google identity, retrieves their existing account, restores their cryptographic session state, and takes them directly to their conversation list — with no password required.

**Why this priority**: Sign-in is equally as critical as registration; without it returning users cannot access the product.

**Independent Test**: Can be fully tested by completing registration as Story 1, closing and reopening the app, and asserting that clicking "Continue with Google" lands the user on their conversation list with their previous conversations intact.

**Acceptance Scenarios**:

1. **Given** a user with an existing ChatMessage account linked to a Google identity, **When** they click "Continue with Google" and complete Google's consent screen, **Then** they are signed in and redirected to their conversation list within 3 seconds.
2. **Given** a returning user signs in on a new device, **When** authentication succeeds, **Then** a fresh cryptographic identity key pair is generated for the new device and their public key bundle is re-published to the relay server.
3. **Given** a user's Google account has been suspended or revoked, **When** they attempt to sign in, **Then** the system rejects the sign-in and displays a clear, actionable error message.
4. **Given** a successfully authenticated user, **When** the system issues a session token, **Then** the token has a maximum lifetime of 24 hours and can be silently refreshed while the user remains active.

---

### User Story 3 — Session Expiry & Silent Token Refresh (Priority: P2)

An authenticated user keeps the app open across multiple days. The system silently refreshes their session in the background without interrupting their experience. If the refresh fails (e.g., the user revoked app permissions in Google), the user is signed out gracefully and prompted to sign in again.

**Why this priority**: Uninterrupted sessions are essential for a messaging app; unexpected sign-outs break user trust.

**Independent Test**: Can be fully tested by simulating a token expiry event and asserting that (a) an active session silently refreshes, and (b) a revoked session redirects the user to the sign-in screen with a clear message.

**Acceptance Scenarios**:

1. **Given** a user's session token is within 5 minutes of expiry, **When** the user performs any action, **Then** the system silently refreshes the token using the Google refresh token without any visible interruption.
2. **Given** a user has revoked the app's permissions in their Google Account settings, **When** the system attempts a silent refresh, **Then** the refresh fails, the local session is cleared, and the user is redirected to the sign-in screen with the message "Your session has ended. Please sign in again."
3. **Given** the device has no internet connection during a refresh attempt, **When** connectivity is restored, **Then** the system retries the refresh automatically before prompting the user to sign in again.

---

### User Story 4 — Sign-Out (Priority: P2)

A user explicitly chooses to sign out of ChatMessage. The system clears all local session tokens, marks the server-side session as invalidated, and returns the user to the landing page. The user's cryptographic key material is not deleted from the device (they can sign back in on the same device).

**Why this priority**: Sign-out is a basic security hygiene feature; users must be able to end their session explicitly.

**Independent Test**: Can be fully tested by signing in, clicking "Sign out", and asserting that (a) the server-side session is invalidated, (b) local session tokens are cleared, and (c) attempting to access any authenticated screen redirects to the landing page.

**Acceptance Scenarios**:

1. **Given** a signed-in user, **When** they click "Sign out", **Then** their session is terminated on the server, all local session tokens are cleared, and they are redirected to the landing page within 1 second.
2. **Given** a user signs out, **When** they press the browser back button or navigate directly to a protected route, **Then** they are redirected to the landing page and are not shown any authenticated content.
3. **Given** a user signs out while offline, **When** they reconnect, **Then** the local session is still cleared; the invalidation is queued and sent to the server upon reconnection.

---

### User Story 5 — Email & Password Registration (Priority: P1)

A new user who prefers not to use Google clicks "Register with Email" on the sign-in screen. They enter their email address, choose a password, and submit the form. The system validates the input, sends a verification email, and upon the user clicking the confirmation link, provisions a fully activated account — including a generated identity key pair — and redirects them to the chat home screen.

**Why this priority**: Email/password registration is the fallback for users without a Google account or those who prefer not to link a social identity; without it, a segment of users cannot onboard at all.

**Independent Test**: Can be fully tested by registering with a test email address, clicking the verification link, and asserting that (a) a user account is created, (b) a cryptographic identity key pair is generated on device, and (c) the user lands on the chat home screen.

**Acceptance Scenarios**:

1. **Given** a visitor who provides a valid email and password meeting complexity requirements, **When** they submit the registration form, **Then** the system creates an unverified account and sends a verification email to the provided address within 30 seconds.
2. **Given** the user clicks the verification link in the email, **When** the link is valid and not expired (valid for 24 hours), **Then** the account is activated, a cryptographic identity key pair is generated on the device, and the user is redirected to the chat home screen.
3. **Given** a visitor who submits a password that does not meet the minimum complexity requirements (at least 8 characters, at least one number or symbol), **When** the form is submitted, **Then** the system rejects the submission with a specific, inline error message and does not create any account.
4. **Given** a visitor who attempts to register with an email address already linked to an existing account (either email/password or Google), **When** they submit the registration form, **Then** the system rejects the submission with the message "An account with this email already exists" and offers a sign-in link.
5. **Given** the user clicks an expired verification link (older than 24 hours), **When** the system evaluates the link, **Then** the link is rejected, the unverified account is not activated, and the user is offered a button to request a new verification email.

---

### User Story 6 — Email & Password Sign-In (Priority: P1)

A registered user who signed up with email and password returns to the app and clicks "Sign in with Email". They enter their credentials and are taken directly to their conversation list.

**Why this priority**: Users who registered via email must be able to sign back in; without this, their account is inaccessible.

**Independent Test**: Can be fully tested by registering and verifying an email account (Story 5), then signing in with the same credentials and asserting that the user lands on their conversation list.

**Acceptance Scenarios**:

1. **Given** a user with a verified email/password account, **When** they enter correct credentials and submit, **Then** they are signed in and redirected to their conversation list within 3 seconds.
2. **Given** a user who enters an incorrect password, **When** they submit the sign-in form, **Then** the system rejects the attempt with the message "Incorrect email or password" without revealing which field is wrong.
3. **Given** a user who submits incorrect credentials 5 times in a row, **When** the 5th attempt fails, **Then** their account is temporarily locked for 15 minutes and they are shown a clear message with the lockout duration.
4. **Given** a user attempts to sign in with an email that has not been verified, **When** they submit the form, **Then** the system rejects the sign-in and offers to resend the verification email.

---

### User Story 7 — Forgot Password / Password Reset (Priority: P2)

A registered user has forgotten their password. They click "Forgot password?" on the sign-in screen, enter their email address, and receive an email containing a one-time reset link. They click the link, enter and confirm a new password, and are automatically signed in and taken to their conversation list.

**Why this priority**: Password recovery is essential for any email/password system; without it, users who forget their password permanently lose access to their account.

**Independent Test**: Can be fully tested by triggering a password reset for a test account, clicking the reset link, setting a new password, and asserting that (a) the old password no longer works and (b) the new password grants access.

**Acceptance Scenarios**:

1. **Given** a user clicks "Forgot password?" and enters a registered email address, **When** they submit the form, **Then** the system sends a password reset email containing a one-time reset link within 60 seconds, and displays the message "If an account exists for this email, a reset link has been sent."
2. **Given** a user enters an email address that is not registered, **When** they submit the forgot-password form, **Then** the system displays the same confirmation message as for a valid email (to prevent account enumeration) and sends no email.
3. **Given** the user clicks a valid, unexpired reset link (valid for 1 hour), **When** they submit a new password meeting complexity requirements, **Then** the password is updated, all existing sessions for that account are invalidated, the user is automatically signed in with the new password, and they are redirected to the chat home screen.
4. **Given** a user attempts to use a reset link that has already been consumed (single-use), **When** they follow the link, **Then** the system rejects it with an error and offers the option to request a new reset link.
5. **Given** a user attempts to use a reset link that has expired (older than 1 hour), **When** they follow the link, **Then** the system rejects it and offers the option to request a new reset link.
6. **Given** a user submits a new password that does not meet complexity requirements on the reset form, **When** they submit, **Then** the system rejects it with an inline error message and the reset link remains valid for the remainder of its 1-hour window.

---

### Edge Cases

- What happens when a user's email address is already associated with a Google OAuth account and they try to register with email/password using the same email?
- What happens when the Google OAuth callback URL is tampered with (CSRF attack)?
- What happens when Google's OAuth service is temporarily unavailable?
- What happens when a user attempts to sign in on more than 5 simultaneous devices? *(Resolved: the system permits the new sign-in and silently evicts the least-recently-active session — see FR-021.)*
- How does the system handle a Google account whose display name or avatar changes between sessions? *(Resolved: display name and profile picture are refreshed from the Google identity token on every successful sign-in — see FR-003.)*
- What happens if a user requests multiple password reset emails in quick succession (rate limiting)?
- What happens when a verification email is never received (spam filter, bounce)?
- What happens when a user tries to reset the password of a Google-linked account (which has no password)?

---

## Requirements *(mandatory)*

### Functional Requirements

#### Google OAuth

- **FR-001**: The system MUST provide "Continue with Google" as an authentication method on the sign-in and registration screen, using the standard OAuth 2.0 Authorization Code flow with PKCE.
- **FR-002**: The system MUST validate all Google-issued tokens server-side against Google's public key infrastructure before creating or resuming any user session.
- **FR-003**: Upon successful first-time Google authentication, the system MUST automatically provision a new ChatMessage user account using the display name and profile picture sourced from the Google identity — no manual registration form is required. On every subsequent successful Google sign-in, the system MUST refresh the stored display name and profile picture URL from the latest Google identity token.
- **FR-004**: Upon successful first-time authentication on a device (via either method), the system MUST trigger the generation of a cryptographic identity key pair on the client device and publish the resulting public key bundle to the relay server, making the user discoverable for E2EE conversations.
- **FR-005**: The system MUST issue a short-lived session token (maximum lifetime: 24 hours) to authenticated clients and MUST support silent background refresh using the OAuth refresh token for Google-authenticated users, provided the user's Google permissions remain valid.
- **FR-006**: The system MUST immediately invalidate the server-side session and clear all client-side session tokens when a user explicitly signs out.
- **FR-007**: If a silent token refresh fails for any reason (permission revoked, refresh token expired, network error after retries), the system MUST clear the local session and redirect the user to the sign-in screen with a human-readable explanation.
- **FR-008**: The system MUST implement CSRF protection on all OAuth callback endpoints, using state parameter validation per the OAuth 2.0 specification.
- **FR-009**: The system MUST NOT store Google OAuth refresh tokens in any server-side database. Refresh tokens are managed client-side only.
- **FR-010**: The system MUST allow a user to sign in from a new device without losing their existing account; on a new device, a fresh cryptographic identity key pair MUST be generated and the previous device's key bundle updated accordingly.
- **FR-021**: The system MUST support a maximum of **5 concurrent active sessions** per user account. When a 6th session is created, the system MUST revoke the least-recently-active session (LRU eviction) before issuing the new session token. The evicted device MUST be notified: on its next authenticated request it MUST receive a sign-out response with the message "Your session was ended because you signed in on another device." and be redirected to the sign-in screen.

#### Email & Password

- **FR-011**: The system MUST allow a user to register with an email address and password. Passwords MUST meet a minimum complexity requirement of at least 8 characters containing at least one number or symbol.
- **FR-012**: The system MUST store passwords as a secure one-way hash (e.g., bcrypt or Argon2); plaintext passwords MUST NEVER be stored or logged.
- **FR-013**: Upon email/password registration, the system MUST send a verification email containing a one-time activation link. The link MUST expire after 24 hours. The account MUST remain in an unverified state and sign-in MUST be blocked until the link is clicked.
- **FR-014**: The system MUST reject sign-in attempts for unverified email/password accounts and MUST offer the user the option to resend the verification email. Resend requests MUST be rate-limited to a maximum of **3 requests per 10-minute window** per email address. If the limit is exceeded, the system MUST reject further resend requests with a message indicating the user must wait before trying again.

- **FR-015**: After 5 consecutive failed sign-in attempts for a single email address, the system MUST temporarily lock that account for 15 minutes before allowing further attempts.
- **FR-016**: The system MUST provide a "Forgot password?" flow: upon receiving a valid registered email, the system MUST send a password reset email containing a single-use, time-limited reset link (valid for 1 hour) within 60 seconds.
- **FR-017**: The system MUST respond identically to forgot-password requests for both registered and unregistered email addresses, to prevent account enumeration attacks.
- **FR-018**: Password reset links MUST be single-use and time-limited (1 hour). Upon successful password reset, all active sessions for that account MUST be immediately invalidated.
- **FR-019**: The system MUST reject attempts to use a reset link that has already been consumed or has expired, and MUST offer the user the option to request a new reset link.
- **FR-020**: The system MUST prevent a user from registering with an email address already linked to an existing account. If the email is linked to a **Google OAuth account**, the system MUST reject the registration and display the message "An account linked to this email already exists via Google" together with a clearly labelled "Continue with Google" call-to-action button. If the email is linked to an **existing email/password account**, the system MUST reject the registration and display "An account with this email already exists" with a sign-in link. In neither case shall a new account be created.
- **FR-022**: When an email delivery request (verification email or password reset email) cannot be dispatched due to an external email provider failure, the system MUST respond to the user with an optimistic message (e.g., "Email is on its way — check your inbox shortly.") and retry delivery automatically in the background for up to **3 attempts within a 5-minute window**. If all retry attempts fail, the system MUST surface a clear error message to the user and offer the option to request a new email.

### Key Entities *(include if feature involves data)*

- **Google Identity**: The verified Google account profile associated with a ChatMessage user (for Google-authenticated accounts). Contains: stable Google Subject ID (`sub` claim), email address, display name, and profile picture URL. The Google Subject ID uniquely links a Google account to a ChatMessage account across sessions and devices.
- **ChatMessage Account**: The internal user record. Contains: internal user ID, authentication method (`GOOGLE` or `EMAIL`), email address, display name, profile picture URL, account creation timestamp, and email verification status. Stores no plaintext passwords.
- **Password Credential**: The hashed password stored for email/password accounts. Contains: secure one-way hash of the password, hash algorithm identifier, and creation timestamp. Never stored or transmitted in plaintext.
- **Password Reset Token**: A single-use, time-limited token generated when a user requests a password reset. Contains: opaque token value, linked account ID, expiry timestamp (1 hour from issuance), and consumed status. Invalidated immediately upon use or expiry.
- **Email Verification Token**: A single-use, time-limited token sent when a new email/password account is registered. Contains: opaque token value, linked account ID, and expiry timestamp (24 hours from issuance). Invalidated immediately upon use or expiry.
- **Session Token**: A short-lived credential issued by the ChatMessage server after any successful authentication. Used by the client to authenticate all subsequent API and WebSocket requests. Maximum lifetime: 24 hours.
- **OAuth State Parameter**: A one-time random value generated at the start of the Google OAuth flow and validated on callback to prevent CSRF attacks. Discarded after a single use.

---

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A new user can complete the full Google sign-up flow — from clicking "Continue with Google" to landing on the chat home screen — in under 10 seconds under normal network conditions.
- **SC-002**: A returning user can complete Google sign-in in under 3 seconds (from clicking "Continue with Google" to landing on their conversation list) under normal network conditions.
- **SC-003**: Silent session refresh is invisible to the user in 100% of cases where the Google refresh token remains valid, producing no loading screen or interruption.
- **SC-004**: 100% of Google OAuth callback requests are validated against a CSRF state parameter; any request with a missing or mismatched state parameter is rejected with no session created.
- **SC-005**: Session tokens issued by the system expire after a maximum of 24 hours; no expired token grants access to authenticated resources.
- **SC-006**: Sign-out completes and all authenticated routes become inaccessible within 1 second of the user initiating sign-out.
- **SC-007**: The system correctly provisions a cryptographic identity key pair for 100% of new user registrations (via any auth method), verified by the public key bundle being present on the relay server immediately after first sign-in.
- **SC-008**: A new user who registers via email can complete the full sign-up flow — from submitting the registration form to landing on the chat home screen (after email verification) — in under 5 minutes under normal conditions.
- **SC-009**: A returning email/password user can sign in and land on their conversation list in under 3 seconds under normal network conditions.
- **SC-010**: Password reset emails are delivered and the reset link is functional within 60 seconds of the user submitting the forgot-password form under normal network conditions.
- **SC-011**: After 5 consecutive failed sign-in attempts, an account is locked within 1 second of the 5th failure and all subsequent attempts are blocked for at least 15 minutes.
- **SC-012**: 100% of password reset links are invalidated immediately after a single successful use; no link can be used twice.

---

## Assumptions

- The system supports two authentication methods in v1: Google OAuth 2.0 (Authorization Code flow with PKCE) and email/password. Other social providers are out of scope.
- For Google-authenticated users, account recovery for lost Google access is handled by Google and is out of scope for this system.
- For email/password users, account recovery is handled exclusively via the Forgot Password flow defined in this spec; no admin-assisted reset is in scope for v1.
- An email address can only be linked to one authentication method; linking the same email to both Google and email/password in the same account is out of scope for v1.
- The backend is implemented with Java 21 / Spring Boot and Spring Security (OAuth2 Client + form login), consistent with the project constitution; the frontend is implemented with React + TypeScript.
- Cryptographic identity key generation (as required by FR-004) is handled by the E2EE 1-on-1 Messaging feature (`001-e2ee-1on1-messaging`) — this feature only triggers that flow; it does not define the cryptographic protocol.
- Multi-device session management is supported in v1: each device receives an independent session token and cryptographic key pair. A maximum of 5 concurrent active sessions per account is enforced; when this limit is exceeded, the least-recently-active session is automatically evicted (LRU policy). Unified cross-device session orchestration beyond this limit is out of scope.
- Google OAuth client credentials (client ID, client secret) are managed as environment secrets and are never committed to version control, consistent with Constitution Principle VII.
- Email delivery (verification emails, password reset emails) depends on an external transactional email service (e.g., SendGrid, AWS SES); the choice of provider is an infrastructure concern outside this spec.
- The relay server is treated as a trusted internal service for the purpose of publishing key bundles after authentication; however, it still has zero access to private key material (private keys never leave the client device).
- Profile picture URLs sourced from Google are stored as external references; email/password users may not have a profile picture at registration — a default avatar is shown.
- Session tokens are stored in HTTP-only, Secure cookies on the web client; the exact storage mechanism on mobile clients is governed by the platform's secure storage guidelines.
- This specification is a prerequisite for `001-e2ee-1on1-messaging`: the E2EE messaging feature assumes all users are already authenticated via one of the mechanisms defined here.
