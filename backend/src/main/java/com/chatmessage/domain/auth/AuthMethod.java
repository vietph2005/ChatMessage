package com.chatmessage.domain.auth;

/**
 * Represents the authentication method used by a ChatMessage user account.
 * Immutable after account creation.
 */
public enum AuthMethod {
    /** Account authenticated via Google OAuth 2.0 Authorization Code flow with PKCE. */
    GOOGLE,

    /** Account authenticated via email address and password. */
    EMAIL
}
