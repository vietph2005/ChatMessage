package com.chatmessage.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SignedPrekey {
    private int id;
    private String publicKey; // Base64 Curve25519
    private String signature; // Base64 Ed25519 signature
    @Builder.Default
    private Instant createdAt = Instant.now();
}
