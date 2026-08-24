package com.chatmessage.presentation.auth;

import com.chatmessage.application.auth.EmailAuthService;
import com.chatmessage.application.auth.EmailVerificationService;
import com.chatmessage.application.auth.PasswordResetService;
import com.chatmessage.application.auth.SessionService;
import com.chatmessage.domain.auth.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Controller exposing endpoints for Email/Password registration, sign-in,
 * email verification, and password reset flows.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class EmailAuthController {

    private final EmailAuthService emailAuthService;
    private final EmailVerificationService verificationService;
    private final PasswordResetService passwordResetService;

    /**
     * Registers a new user with email and password (FR-011, FR-013, FR-020).
     */
    @PostMapping("/register")
    public ResponseEntity<Map<String, String>> register(@RequestBody Map<String, String> request) {
        String email = request.get("email");
        String password = request.get("password");

        emailAuthService.register(email, password);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Verification email sent. Please check your inbox."
        ));
    }

    /**
     * Authenticates an email/password account and issues a session cookie (FR-014, FR-015).
     */
    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(
            @RequestBody Map<String, String> request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        String email = request.get("email");
        String password = request.get("password");
        String userAgent = httpRequest.getHeader(HttpHeaders.USER_AGENT);

        SessionService.SessionCreationResult result = emailAuthService.login(email, password, userAgent);

        ResponseCookie sessionCookie = ResponseCookie.from("session", result.session().getToken())
                .httpOnly(true)
                .secure(httpRequest.isSecure() || "https".equalsIgnoreCase(httpRequest.getHeader("X-Forwarded-Proto")))
                .path("/")
                .maxAge(86400)
                .sameSite("Lax")
                .build();

        httpResponse.addHeader(HttpHeaders.SET_COOKIE, sessionCookie.toString());

        return ResponseEntity.ok(Map.of(
                "userId", result.session().getUserId(),
                "message", "Sign in successful."
        ));
    }

    /**
     * Activates account via email verification link token (FR-013).
     */
    @PostMapping("/verify-email")
    public ResponseEntity<Map<String, String>> verifyEmail(@RequestBody Map<String, String> request) {
        String token = request.get("token");
        User user = verificationService.verifyToken(token);

        return ResponseEntity.ok(Map.of(
                "userId", user.getUserId(),
                "message", "Email verified. You can now sign in."
        ));
    }

    /**
     * Resends verification email, rate-limited to 3 requests / 10 min (FR-014).
     */
    @PostMapping("/resend-verification")
    public ResponseEntity<Map<String, String>> resendVerification(@RequestBody Map<String, String> request) {
        String email = request.get("email");
        verificationService.resendVerificationEmail(email);

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "message", "If your account is pending verification, a new email has been sent."
        ));
    }

    /**
     * Requests a password reset link (anti-enumeration: always 202) (FR-016, FR-017).
     */
    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(@RequestBody Map<String, String> request) {
        String email = request.get("email");
        passwordResetService.initiateReset(email);

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "message", "If an account exists for this email, a reset link has been sent."
        ));
    }

    /**
     * Resets user password using single-use reset token and invalidates old sessions (FR-018).
     */
    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(@RequestBody Map<String, String> request) {
        String token = request.get("token");
        String newPassword = request.get("newPassword");

        passwordResetService.resetPassword(token, newPassword);

        return ResponseEntity.ok(Map.of(
                "message", "Password reset successful. Please sign in with your new password."
        ));
    }
}
