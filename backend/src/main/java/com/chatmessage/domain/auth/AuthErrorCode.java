package com.chatmessage.domain.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Error codes for all authentication-related failures.
 * Used in the standard error envelope: {status, errorCode, message, traceId}.
 */
public enum AuthErrorCode {

    // ── Google OAuth ──────────────────────────────────────────────────────────
    /** The CSRF state parameter is missing or does not match the stored value (FR-008). */
    CSRF_STATE_MISMATCH,

    /** The Google-issued ID or access token failed server-side validation (FR-002). */
    GOOGLE_TOKEN_INVALID,

    /** The user's Google account has been suspended or revoked. */
    GOOGLE_ACCOUNT_SUSPENDED,

    /** The Google OAuth refresh token has been revoked by the user. */
    REFRESH_TOKEN_REVOKED,

    /** The Google OAuth refresh token has expired. */
    REFRESH_TOKEN_EXPIRED,

    // ── Email & Password ──────────────────────────────────────────────────────
    /** The provided email or password is incorrect (deliberately opaque — FR-016 anti-enumeration). */
    INVALID_CREDENTIALS,

    /** The email/password account exists but has not yet been verified (FR-014). */
    EMAIL_NOT_VERIFIED,

    /** The account is temporarily locked after 5 consecutive failed sign-in attempts (FR-015). */
    ACCOUNT_LOCKED,

    /** The submitted password does not meet the minimum complexity requirements (FR-011). */
    PASSWORD_TOO_WEAK,

    /** The submitted email is not a valid email address format. */
    INVALID_EMAIL,

    /**
     * Registration attempted with an email already linked to a Google OAuth account (FR-020).
     * The response includes a "Continue with Google" CTA.
     */
    EMAIL_LINKED_TO_GOOGLE,

    /** Registration attempted with an email already linked to an existing email/password account (FR-020). */
    EMAIL_ALREADY_EXISTS,

    /** Resend verification email rate limit exceeded: max 3 requests per 10 minutes (FR-014). */
    RESEND_RATE_LIMIT_EXCEEDED,

    // ── Email Verification Tokens ─────────────────────────────────────────────
    /** The email verification token was not found. */
    VERIFICATION_TOKEN_NOT_FOUND,

    /** The email verification token has expired (valid for 24 hours — FR-013). */
    VERIFICATION_TOKEN_EXPIRED,

    /** The email verification token has already been consumed (single-use — FR-013). */
    VERIFICATION_TOKEN_CONSUMED,

    // ── Password Reset Tokens ─────────────────────────────────────────────────
    /** The password reset token was not found. */
    RESET_TOKEN_NOT_FOUND,

    /** The password reset token has expired (valid for 1 hour — FR-018). */
    RESET_TOKEN_EXPIRED,

    /** The password reset token has already been consumed (single-use — FR-018). */
    RESET_TOKEN_CONSUMED,

    // ── Session ───────────────────────────────────────────────────────────────
    /** The session token is missing, invalid, or has expired. */
    SESSION_EXPIRED,

    /**
     * The session was revoked because the user signed in on a 6th device,
     * triggering LRU eviction (FR-021).
     */
    SESSION_EVICTED
}
