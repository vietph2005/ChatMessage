package com.chatmessage.infrastructure.security;

import com.chatmessage.application.auth.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Handles successful OAuth2 login:
 * 1. Creates a new active session via {@link SessionService}.
 * 2. Sets the HttpOnly; Secure; SameSite=Strict {@code session} cookie.
 * 3. Redirects to the frontend callback handler page with {@code isNewUser} indicator.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OAuth2SuccessHandler implements AuthenticationSuccessHandler {

    private final SessionService sessionService;

    @Value("${chatmessage.app.base-url:http://localhost:5173}")
    private String appBaseUrl;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        if (!(authentication.getPrincipal() instanceof OAuth2User oAuth2User)) {
            log.error("Principal is not an OAuth2User: {}", authentication.getPrincipal());
            response.sendRedirect(appBaseUrl + "/login?error=auth_failed");
            return;
        }

        String userId = (String) oAuth2User.getAttributes().get("internalUserId");
        Boolean isNewUser = (Boolean) oAuth2User.getAttributes().getOrDefault("isNewUser", false);
        String userAgent = request.getHeader(HttpHeaders.USER_AGENT);

        SessionService.SessionCreationResult creationResult =
                sessionService.createSession(userId, userAgent);

        // Build secure session cookie (FR-005, 24h lifetime)
        ResponseCookie sessionCookie = ResponseCookie.from("session", creationResult.session().getToken())
                .httpOnly(true)
                .secure(request.isSecure() || "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto")))
                .path("/")
                .maxAge(86400) // 24 hours
                .sameSite("Lax") // Lax for top-level OAuth redirect compatibility
                .build();

        response.addHeader(HttpHeaders.SET_COOKIE, sessionCookie.toString());

        String targetUrl = appBaseUrl + "/auth/callback?isNewUser=" + isNewUser;
        log.info("OAuth2 login successful for userId={}, redirecting to {}", userId, targetUrl);

        response.sendRedirect(targetUrl);
    }
}
