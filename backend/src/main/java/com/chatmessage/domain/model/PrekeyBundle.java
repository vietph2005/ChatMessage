package com.chatmessage.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrekeyBundle {
    private String userId;
    private String identityPublicKey;
    private SignedPrekey signedPrekey;
    private OTPKey oneTimePrekey; // null if pool exhausted
}
