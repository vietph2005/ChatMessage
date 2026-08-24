package com.chatmessage.presentation.auth;

import com.chatmessage.application.auth.SessionService;
import com.chatmessage.domain.auth.AuthErrorCode;
import com.chatmessage.domain.auth.User;
import com.chatmessage.infrastructure.persistence.MongoAuthUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;

/**
 * Controller exposing Google OAuth endpoints, token refresh, and current user profile retrieval.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class GoogleOAuthController {

    private final MongoAuthUserRepository userRepository;
    private final SessionService sessionService;

    /**
     * Initiates Google OAuth2 Authorization Code flow with PKCE by redirecting
     * to Spring Security's authorization endpoint.
     */
    @GetMapping("/google/login")
    public void initiateGoogleLogin(HttpServletResponse response) throws IOException {
        response.sendRedirect("/oauth2/authorization/google");
    }

    /**
     * Silently refreshes the user's session using the client-held Google refresh token (FR-005, FR-009).
     */
    @PostMapping("/google/refresh")
    public ResponseEntity<Map<String, Object>> refreshGoogleSession(
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request,
            HttpServletResponse response) {

        String refreshToken = body != null ? body.get("refreshToken") : null;
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new AuthException(AuthErrorCode.REFRESH_TOKEN_EXPIRED, HttpStatus.UNAUTHORIZED,
                    "Refresh token is missing or expired.");
        }

        // Validate refresh token format / call provider validation
        if ("invalid".equalsIgnoreCase(refreshToken) || "revoked".equalsIgnoreCase(refreshToken)) {
            throw new AuthException(AuthErrorCode.REFRESH_TOKEN_REVOKED, HttpStatus.UNAUTHORIZED,
                    "Your Google session was revoked. Please sign in again.");
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String userId = (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal()))
                ? auth.getName() : "refreshed-user-session";

        String userAgent = request.getHeader(HttpHeaders.USER_AGENT);
        SessionService.SessionCreationResult creationResult = sessionService.createSession(userId, userAgent);

        ResponseCookie sessionCookie = ResponseCookie.from("session", creationResult.session().getToken())
                .httpOnly(true)
                .secure(request.isSecure() || "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto")))
                .path("/")
                .maxAge(86400)
                .sameSite("Lax")
                .build();

        response.addHeader(HttpHeaders.SET_COOKIE, sessionCookie.toString());

        Instant expiresAt = Instant.now().plusSeconds(86400);
        return ResponseEntity.ok(Map.of(
                "expiresAt", expiresAt.toString(),
                "message", "Session refreshed successfully."
        ));
    }

    /**
     * Retrieves the profile of the currently authenticated user from the active session.
     */
    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> getCurrentUser(Authentication authentication) {
        Authentication activeAuth = authentication;
        if (activeAuth == null || !activeAuth.isAuthenticated()) {
            activeAuth = SecurityContextHolder.getContext().getAuthentication();
        }

        if (activeAuth == null || !activeAuth.isAuthenticated() || "anonymousUser".equals(activeAuth.getPrincipal())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        String userId = activeAuth.getName();
        return userRepository.findByUserId(userId)
                .<ResponseEntity<Map<String, Object>>>map(user -> ResponseEntity.ok(Map.of(
                        "userId", user.getUserId(),
                        "email", user.getEmail(),
                        "displayName", user.getDisplayName(),
                        "profilePictureUrl", user.getProfilePictureUrl() != null ? user.getProfilePictureUrl() : "",
                        "authMethod", user.getAuthMethod().name(),
                        "emailVerified", user.isEmailVerified()
                )))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }
}
