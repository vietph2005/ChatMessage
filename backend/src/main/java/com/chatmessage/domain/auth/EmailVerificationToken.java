package com.chatmessage.domain.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Single-use, time-limited token (24h) for email activation (FR-013).
 */
@Document(collection = "email_verification_tokens")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailVerificationToken {

    @Id
    private String id;

    /** Cryptographically random URL-safe base64 token string. Unique indexed. */
    @Indexed(unique = true)
    private String tokenValue;

    /** Associated internal userId. */
    @Indexed
    private String userId;

    /** Email address to verify. */
    private String email;

    /** Expiration timestamp (24 hours after creation). */
    private Instant expiresAt;

    /** Whether the token has already been consumed. */
    @Builder.Default
    private boolean consumed = false;

    @CreatedDate
    private Instant createdAt;
}
