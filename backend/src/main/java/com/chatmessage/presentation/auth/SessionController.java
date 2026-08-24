package com.chatmessage.presentation.auth;

import com.chatmessage.application.auth.SessionService;
import com.chatmessage.domain.auth.Session;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;

/**
 * Controller managing explicit session invalidation (sign-out — FR-006).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;

    /**
     * Signs out the user by deleting the active session from Redis and clearing the cookie.
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request,
                                       HttpServletResponse response,
                                       Authentication authentication) {
        String token = extractSessionToken(request);
        String userId = (authentication != null) ? authentication.getName() : null;

        if (token != null && userId != null) {
            sessionService.invalidateSession(token, userId);
        }

        // Clear session cookie
        ResponseCookie clearedCookie = ResponseCookie.from("session", "")
                .httpOnly(true)
                .secure(request.isSecure() || "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto")))
                .path("/")
                .maxAge(0) // Expire immediately
                .sameSite("Lax")
                .build();

        response.addHeader(HttpHeaders.SET_COOKIE, clearedCookie.toString());
        log.info("User signed out: userId={}", userId);

        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    private String extractSessionToken(HttpServletRequest request) {
        if (request.getCookies() == null) return null;
        return Arrays.stream(request.getCookies())
                .filter(c -> "session".equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
    }
}
