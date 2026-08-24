package com.chatmessage.unit.auth;

import com.chatmessage.application.auth.EmailAuthService;
import com.chatmessage.application.auth.EmailVerificationService;
import com.chatmessage.application.auth.SessionService;
import com.chatmessage.domain.auth.AuthMethod;
import com.chatmessage.domain.auth.PasswordCredential;
import com.chatmessage.domain.auth.Session;
import com.chatmessage.domain.auth.User;
import com.chatmessage.infrastructure.persistence.MongoAuthUserRepository;
import com.chatmessage.infrastructure.persistence.MongoPasswordCredentialRepository;
import com.chatmessage.infrastructure.ratelimit.RedisRateLimiter;
import com.chatmessage.presentation.auth.AuthException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EmailAuthServiceTest {

    @Mock
    private MongoAuthUserRepository userRepository;

    @Mock
    private MongoPasswordCredentialRepository credentialRepository;

    @Mock
    private EmailVerificationService verificationService;

    @Mock
    private SessionService sessionService;

    @Mock
    private RedisRateLimiter rateLimiter;

    private EmailAuthService emailAuthService;

    @BeforeEach
    void setUp() {
        emailAuthService = new EmailAuthService(
                userRepository,
                credentialRepository,
                verificationService,
                sessionService,
                rateLimiter
        );
    }

    @Test
    @DisplayName("Registration with weak password throws AuthException (FR-011)")
    void register_withWeakPassword_shouldThrow() {
        assertThatThrownBy(() -> emailAuthService.register("bob@example.com", "weak"))
                .isInstanceOf(AuthException.class);
    }

    @Test
    @DisplayName("Login with unverified email throws EmailNotVerifiedException (FR-014 / T064)")
    void login_withUnverifiedAccount_shouldThrow() {
        String email = "unverified@example.com";
        User user = User.builder()
                .userId("u1")
                .email(email)
                .authMethod(AuthMethod.EMAIL)
                .emailVerified(false)
                .build();

        given(rateLimiter.currentCount(any(), any(Long.class))).willReturn(0L);
        given(userRepository.findByEmail(email)).willReturn(Optional.of(user));

        assertThatThrownBy(() -> emailAuthService.login(email, "SecureP@ss123", null))
                .isInstanceOf(AuthException.class);
    }

    @Test
    @DisplayName("Login with correct credentials succeeds and returns session")
    void login_success_shouldReturnSession() {
        String email = "valid@example.com";
        String rawPass = "SecureP@ss123";
        String hashed = new BCryptPasswordEncoder(12).encode(rawPass);

        User user = User.builder()
                .userId("u1")
                .email(email)
                .authMethod(AuthMethod.EMAIL)
                .emailVerified(true)
                .build();

        PasswordCredential credential = PasswordCredential.builder()
                .userId("u1")
                .passwordHash(hashed)
                .build();

        Session session = Session.builder().token("token-123").userId("u1").build();

        given(rateLimiter.currentCount(any(), any(Long.class))).willReturn(0L);
        given(userRepository.findByEmail(email)).willReturn(Optional.of(user));
        given(credentialRepository.findByUserId("u1")).willReturn(Optional.of(credential));
        given(sessionService.createSession(eq("u1"), any()))
                .willReturn(new SessionService.SessionCreationResult(session, null));

        SessionService.SessionCreationResult result = emailAuthService.login(email, rawPass, "Chrome");
        assertThat(result.session().getUserId()).isEqualTo("u1");
        verify(rateLimiter).reset(any());
    }
}
