package com.chatmessage.infrastructure.security;

import com.chatmessage.application.auth.SessionService;
import com.chatmessage.domain.auth.AuthErrorCode;
import com.chatmessage.domain.auth.Session;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Spring Security filter that validates the session cookie on every authenticated request.
 *
 * <p>On valid session: populates the {@link org.springframework.security.core.context.SecurityContext}
 * with the authenticated user and updates the session's last-active timestamp.</p>
 *
 * <p>On missing/expired/evicted session: returns {@code 401} with a structured error envelope.</p>
 */
@Slf4j
@Component
public class SessionAuthFilter extends OncePerRequestFilter {

    static final String SESSION_COOKIE_NAME = "session";

    private final SessionService sessionService;

    public SessionAuthFilter(@Autowired(required = false) SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (sessionService == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = extractSessionToken(request);

        if (token == null) {
            // No session cookie — let Spring Security's authorization rules handle it
            filterChain.doFilter(request, response);
            return;
        }

        Optional<Session> sessionOpt = sessionService.validateAndTouch(token);
        if (sessionOpt.isEmpty()) {
            writeUnauthorizedResponse(response, AuthErrorCode.SESSION_EXPIRED,
                    "Your session has expired. Please sign in again.");
            return;
        }

        Session session = sessionOpt.get();

        // Populate SecurityContext
        var auth = new UsernamePasswordAuthenticationToken(
                session.getUserId(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
        auth.setDetails(session);
        SecurityContextHolder.getContext().setAuthentication(auth);

        filterChain.doFilter(request, response);
    }

    /**
     * Extracts the session token from the {@code session} HTTP cookie.
     */
    private String extractSessionToken(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        return Arrays.stream(request.getCookies())
                .filter(c -> SESSION_COOKIE_NAME.equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
    }

    /**
     * Writes a standard 401 error envelope to the response.
     */
    private void writeUnauthorizedResponse(HttpServletResponse response,
                                           AuthErrorCode errorCode,
                                           String message) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        String traceId = (String) response.getHeader("X-Trace-Id");
        if (traceId == null) traceId = java.util.UUID.randomUUID().toString();
        response.getWriter().write("""
                {"status":401,"errorCode":"%s","message":"%s","traceId":"%s"}
                """.formatted(errorCode.name(), message, traceId).strip());
    }
}
