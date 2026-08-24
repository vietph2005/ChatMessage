package com.chatmessage.contract.auth;

import com.chatmessage.application.auth.CustomOAuth2UserService;
import com.chatmessage.application.auth.EmailAuthService;
import com.chatmessage.application.auth.EmailVerificationService;
import com.chatmessage.application.auth.PasswordResetService;
import com.chatmessage.application.auth.SessionService;
import com.chatmessage.domain.auth.AuthMethod;
import com.chatmessage.domain.auth.Session;
import com.chatmessage.domain.auth.User;
import com.chatmessage.infrastructure.security.JwtTokenProvider;
import com.chatmessage.infrastructure.security.OAuth2SuccessHandler;
import com.chatmessage.presentation.auth.AuthException;
import com.chatmessage.presentation.auth.AuthExceptionHandler;
import com.chatmessage.presentation.auth.EmailAuthController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(EmailAuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(AuthExceptionHandler.class)
class EmailAuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private EmailAuthService emailAuthService;

    @MockBean
    private EmailVerificationService verificationService;

    @MockBean
    private PasswordResetService passwordResetService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private SessionService sessionService;

    @MockBean
    private CustomOAuth2UserService customOAuth2UserService;

    @MockBean
    private OAuth2SuccessHandler oAuth2SuccessHandler;

    @Test
    @DisplayName("POST /api/v1/auth/register with valid input returns 201 (T054)")
    void register_shouldReturn201() throws Exception {
        User user = User.builder()
                .userId("new-user-uuid")
                .email("bob@example.com")
                .authMethod(AuthMethod.EMAIL)
                .emailVerified(false)
                .build();

        given(emailAuthService.register("bob@example.com", "SecureP@ss123")).willReturn(user);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bob@example.com\",\"password\":\"SecureP@ss123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    @DisplayName("POST /api/v1/auth/register with existing Google email returns 409 with EMAIL_LINKED_TO_GOOGLE (T055)")
    void register_withGoogleEmail_shouldReturn409() throws Exception {
        willThrow(AuthException.emailLinkedToGoogle())
                .given(emailAuthService).register(eq("alice@gmail.com"), any());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@gmail.com\",\"password\":\"SecureP@ss123\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("EMAIL_LINKED_TO_GOOGLE"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/login with valid credentials returns 200 and session cookie (T062)")
    void login_shouldReturn200AndSetCookie() throws Exception {
        Session session = Session.builder()
                .token("session-token-abc")
                .userId("user-123")
                .createdAt(Instant.now())
                .lastActiveAt(Instant.now())
                .build();

        given(emailAuthService.login(eq("bob@example.com"), eq("SecureP@ss123"), any()))
                .willReturn(new SessionService.SessionCreationResult(session, null));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bob@example.com\",\"password\":\"SecureP@ss123\"}"))
                .andExpect(status().isOk())
                .andExpect(header().exists("Set-Cookie"))
                .andExpect(jsonPath("$.userId").value("user-123"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/login after 5 failed attempts returns 423 ACCOUNT_LOCKED (T063)")
    void login_whenLocked_shouldReturn423() throws Exception {
        willThrow(AuthException.accountLocked())
                .given(emailAuthService).login(eq("locked@example.com"), any(), any());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"locked@example.com\",\"password\":\"WrongPassword!\"}"))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_LOCKED"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/verify-email with valid token returns 200")
    void verifyEmail_shouldReturn200() throws Exception {
        User user = User.builder().userId("user-123").emailVerified(true).build();
        given(verificationService.verifyToken("valid-token")).willReturn(user);

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"valid-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("user-123"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/forgot-password returns 202 anti-enumeration (T083)")
    void forgotPassword_shouldReturn202() throws Exception {
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"unknown@example.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    @DisplayName("POST /api/v1/auth/reset-password with consumed token returns 409 (T084)")
    void resetPassword_consumed_shouldReturn409() throws Exception {
        willThrow(AuthException.resetTokenConsumed())
                .given(passwordResetService).resetPassword(eq("consumed-token"), any());

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"consumed-token\",\"newPassword\":\"NewPass123!\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("RESET_TOKEN_CONSUMED"));
    }
}
