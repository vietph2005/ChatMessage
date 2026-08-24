package com.chatmessage.domain.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Central user record for ChatMessage.
 * Created on first successful authentication via any supported method.
 * Stores no plaintext passwords — see PasswordCredential for hashed credentials.
 */
@Document(collection = "users")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    private String id;

    /** Application-level UUID, stable across devices and sessions. */
    @Indexed(unique = true)
    private String userId;

    /**
     * Authentication method used to create this account. Immutable after creation.
     * Determines whether googleSubjectId or PasswordCredential is relevant.
     */
    private AuthMethod authMethod;

    /** Normalised to lowercase. Unique across all accounts regardless of auth method. */
    @Indexed(unique = true)
    private String email;

    /** Display name sourced from Google (refreshed on every sign-in) or provided at registration. */
    private String displayName;

    /** Google profile picture URL (GOOGLE accounts) or null (EMAIL accounts). */
    private String profilePictureUrl;

    /**
     * Whether the email address has been verified.
     * Always true for GOOGLE accounts; starts false for EMAIL accounts
     * until the verification link is clicked.
     */
    @Builder.Default
    private boolean emailVerified = false;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;

    /**
     * Google's stable subject identifier (the {@code sub} claim from the ID token).
     * Null for EMAIL accounts. Unique and sparse-indexed.
     */
    @Indexed(unique = true, sparse = true)
    private String googleSubjectId;
}
