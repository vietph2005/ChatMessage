package com.chatmessage.presentation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiErrorResponse {
    private int status;
    private String errorCode;
    private String message;
    private String traceId;
    @Builder.Default
    private Instant timestamp = Instant.now();
}
