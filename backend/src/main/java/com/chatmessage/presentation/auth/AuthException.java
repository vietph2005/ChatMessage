package com.chatmessage.presentation.auth;

import com.chatmessage.domain.auth.AuthErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Base exception for all authentication domain errors.
 * Carries an {@link AuthErrorCode} for structured client responses
 * and an {@link HttpStatus} for the HTTP response code.
 */
@Getter
public class AuthException extends RuntimeException {

    private final AuthErrorCode errorCode;
    private final HttpStatus httpStatus;

    public AuthException(AuthErrorCode errorCode, HttpStatus httpStatus, String message) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    // ── Convenience factories ─────────────────────────────────────────────────

    public static AuthException csrfStateMismatch() {
        return new AuthException(AuthErrorCode.CSRF_STATE_MISMATCH, HttpStatus.BAD_REQUEST,
                "Invalid or missing OAuth state parameter.");
    }

    public static AuthException googleTokenInvalid() {
        return new AuthException(AuthErrorCode.GOOGLE_TOKEN_INVALID, HttpStatus.UNAUTHORIZED,
                "The Google token could not be validated. Please try signing in again.");
    }

    public static AuthException invalidCredentials() {
        return new AuthException(AuthErrorCode.INVALID_CREDENTIALS, HttpStatus.UNAUTHORIZED,
                "Incorrect email or password.");
    }

    public static AuthException emailNotVerified() {
        return new AuthException(AuthErrorCode.EMAIL_NOT_VERIFIED, HttpStatus.FORBIDDEN,
                "Please verify your email address before signing in.");
    }

    public static AuthException accountLocked() {
        return new AuthException(AuthErrorCode.ACCOUNT_LOCKED, HttpStatus.LOCKED,
                "Your account is temporarily locked due to too many failed sign-in attempts. Please try again in 15 minutes.");
    }

    public static AuthException passwordTooWeak() {
        return new AuthException(AuthErrorCode.PASSWORD_TOO_WEAK, HttpStatus.UNPROCESSABLE_ENTITY,
                "Password must be at least 8 characters and contain at least one number or symbol.");
    }

    public static AuthException emailLinkedToGoogle() {
        return new AuthException(AuthErrorCode.EMAIL_LINKED_TO_GOOGLE, HttpStatus.CONFLICT,
                "An account linked to this email already exists via Google. Please continue with Google to sign in.");
    }

    public static AuthException emailAlreadyExists() {
        return new AuthException(AuthErrorCode.EMAIL_ALREADY_EXISTS, HttpStatus.CONFLICT,
                "An account with this email already exists. Please sign in instead.");
    }

    public static AuthException resendRateLimitExceeded() {
        return new AuthException(AuthErrorCode.RESEND_RATE_LIMIT_EXCEEDED, HttpStatus.TOO_MANY_REQUESTS,
                "Too many resend requests. Please wait a few minutes before trying again.");
    }

    public static AuthException verificationTokenNotFound() {
        return new AuthException(AuthErrorCode.VERIFICATION_TOKEN_NOT_FOUND, HttpStatus.NOT_FOUND,
                "Verification link not found.");
    }

    public static AuthException verificationTokenExpired() {
        return new AuthException(AuthErrorCode.VERIFICATION_TOKEN_EXPIRED, HttpStatus.GONE,
                "This verification link has expired. Please request a new one.");
    }

    public static AuthException verificationTokenConsumed() {
        return new AuthException(AuthErrorCode.VERIFICATION_TOKEN_CONSUMED, HttpStatus.CONFLICT,
                "This verification link has already been used.");
    }

    public static AuthException resetTokenNotFound() {
        return new AuthException(AuthErrorCode.RESET_TOKEN_NOT_FOUND, HttpStatus.NOT_FOUND,
                "Password reset link not found.");
    }

    public static AuthException resetTokenExpired() {
        return new AuthException(AuthErrorCode.RESET_TOKEN_EXPIRED, HttpStatus.GONE,
                "This password reset link has expired. Please request a new one.");
    }

    public static AuthException resetTokenConsumed() {
        return new AuthException(AuthErrorCode.RESET_TOKEN_CONSUMED, HttpStatus.CONFLICT,
                "This password reset link has already been used.");
    }
}
