package com.chatmessage.presentation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserSummaryDto {
    private String userId;
    private String email;
    private String displayName;
    private String profilePictureUrl;
    private Boolean online;
    private Boolean hasPrekeys;
}
