package com.chatmessage.contract.auth;

import com.chatmessage.application.auth.CustomOAuth2UserService;
import com.chatmessage.application.auth.SessionService;
import com.chatmessage.infrastructure.security.JwtTokenProvider;
import com.chatmessage.infrastructure.security.OAuth2SuccessHandler;
import com.chatmessage.presentation.auth.SessionController;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SessionController.class)
@AutoConfigureMockMvc(addFilters = false)
class SessionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SessionService sessionService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomOAuth2UserService customOAuth2UserService;

    @MockBean
    private OAuth2SuccessHandler oAuth2SuccessHandler;

    @Test
    @DisplayName("POST /api/v1/auth/logout invalidates session and clears cookie (T074)")
    void logout_shouldInvalidateSessionAndClearCookie() throws Exception {
        String token = "session-token-to-delete";
        String userId = "user-uuid-123";

        var auth = new UsernamePasswordAuthenticationToken(
                userId,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        mockMvc.perform(post("/api/v1/auth/logout")
                        .principal(auth)
                        .cookie(new Cookie("session", token)))
                .andExpect(status().isNoContent())
                .andExpect(header().exists("Set-Cookie"));

        verify(sessionService).invalidateSession(token, userId);
    }
}
