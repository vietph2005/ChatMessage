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
 * Single-use, time-limited token (1h) for password reset flow (FR-016, FR-018).
 */
@Document(collection = "password_reset_tokens")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PasswordResetToken {

    @Id
    private String id;

    @Indexed(unique = true)
    private String tokenValue;

    @Indexed
    private String userId;

    private Instant expiresAt;

    @Builder.Default
    private boolean consumed = false;

    @CreatedDate
    private Instant createdAt;
}
