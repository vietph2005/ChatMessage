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
 * Stores hashed password credentials for EMAIL-authenticated accounts.
 * Passwords must NEVER be stored or logged in plaintext (FR-012).
 */
@Document(collection = "password_credentials")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PasswordCredential {

    @Id
    private String id;

    /** Foreign key to {@link User#getUserId()}. Unique index. */
    @Indexed(unique = true)
    private String userId;

    /** Secure one-way BCrypt hash (work factor 12). */
    private String passwordHash;

    /** Hashing algorithm used (default BCRYPT). */
    @Builder.Default
    private String hashAlgorithm = "BCRYPT";

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
