package com.chatmessage.contract.auth;

import com.chatmessage.application.auth.CustomOAuth2UserService;
import com.chatmessage.application.auth.SessionService;
import com.chatmessage.domain.auth.AuthMethod;
import com.chatmessage.domain.auth.Session;
import com.chatmessage.domain.auth.User;
import com.chatmessage.infrastructure.persistence.MongoAuthUserRepository;
import com.chatmessage.infrastructure.security.JwtTokenProvider;
import com.chatmessage.infrastructure.security.OAuth2SuccessHandler;
import com.chatmessage.presentation.auth.GoogleOAuthController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(GoogleOAuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class GoogleOAuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MongoAuthUserRepository userRepository;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private SessionService sessionService;

    @MockBean
    private CustomOAuth2UserService customOAuth2UserService;

    @MockBean
    private OAuth2SuccessHandler oAuth2SuccessHandler;

    @Test
    @DisplayName("GET /api/v1/auth/google/login should redirect to OAuth2 authorization endpoint")
    void initiateGoogleLogin_shouldRedirectToOAuth2Endpoint() throws Exception {
        mockMvc.perform(get("/api/v1/auth/google/login"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/oauth2/authorization/google"));
    }

    @Test
    @DisplayName("GET /api/v1/auth/me should return current user profile")
    void getCurrentUser_whenAuthenticated_shouldReturnUserProfile() throws Exception {
        String userId = "user-uuid-123";
        User mockUser = User.builder()
                .userId(userId)
                .email("alice@gmail.com")
                .displayName("Alice Walker")
                .profilePictureUrl("https://lh3.googleusercontent.com/photo.jpg")
                .authMethod(AuthMethod.GOOGLE)
                .emailVerified(true)
                .createdAt(Instant.now())
                .build();

        given(userRepository.findByUserId(userId)).willReturn(Optional.of(mockUser));

        var auth = new UsernamePasswordAuthenticationToken(
                userId,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        mockMvc.perform(get("/api/v1/auth/me")
                        .principal(auth)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userId))
                .andExpect(jsonPath("$.email").value("alice@gmail.com"))
                .andExpect(jsonPath("$.displayName").value("Alice Walker"))
                .andExpect(jsonPath("$.authMethod").value("GOOGLE"))
                .andExpect(jsonPath("$.emailVerified").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/auth/google/refresh with valid refresh token returns 200 and Set-Cookie")
    void silentRefresh_shouldIssueNewSessionCookie() throws Exception {
        Session mockSession = Session.builder()
                .token("new-refreshed-token-xyz")
                .userId("user-123")
                .createdAt(Instant.now())
                .lastActiveAt(Instant.now())
                .build();

        given(sessionService.createSession(any(), any()))
                .willReturn(new SessionService.SessionCreationResult(mockSession, null));

        mockMvc.perform(post("/api/v1/auth/google/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"valid-google-refresh-token\"}"))
                .andExpect(status().isOk())
                .andExpect(header().exists("Set-Cookie"))
                .andExpect(jsonPath("$.expiresAt").exists());
    }

    @Test
    @DisplayName("POST /api/v1/auth/google/refresh with revoked token returns 401 with REFRESH_TOKEN_REVOKED")
    void silentRefresh_withRevokedToken_shouldReturn401() throws Exception {
        mockMvc.perform(post("/api/v1/auth/google/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"revoked\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("REFRESH_TOKEN_REVOKED"));
    }
}
