package com.chatmessage.presentation.auth;

import com.chatmessage.domain.auth.AuthErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Controller advice scoped specifically to authentication endpoints.
 * Maps auth domain exceptions to the standard error envelope:
 * {@code {status, errorCode, message, traceId}}.
 */
@Slf4j
@RestControllerAdvice(basePackages = "com.chatmessage.presentation.auth")
public class AuthExceptionHandler {

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<Map<String, Object>> handleAuthException(AuthException ex) {
        log.warn("Auth error [{}]: {}", ex.getErrorCode(), ex.getMessage());
        return buildResponse(ex.getHttpStatus(), ex.getErrorCode(), ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("Auth validation error: {}", ex.getMessage());
        return buildResponse(HttpStatus.BAD_REQUEST, null, ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        log.error("Unexpected error in auth flow", ex);
        return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, null,
                "An unexpected error occurred. Please try again.");
    }

    private ResponseEntity<Map<String, Object>> buildResponse(HttpStatus status,
                                                               AuthErrorCode errorCode,
                                                               String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status.value());
        if (errorCode != null) {
            body.put("errorCode", errorCode.name());
        }
        body.put("message", message);
        body.put("traceId", UUID.randomUUID().toString());
        return ResponseEntity.status(status).body(body);
    }
}
