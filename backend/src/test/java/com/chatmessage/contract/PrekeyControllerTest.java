package com.chatmessage.contract;

import com.chatmessage.application.prekey.PrekeyService;
import com.chatmessage.domain.exception.DomainException;
import com.chatmessage.domain.model.OTPKey;
import com.chatmessage.domain.model.PrekeyBundle;
import com.chatmessage.domain.model.SignedPrekey;
import com.chatmessage.infrastructure.security.JwtTokenProvider;
import com.chatmessage.presentation.rest.PrekeyController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PrekeyController.class)
@AutoConfigureMockMvc(addFilters = false)
class PrekeyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PrekeyService prekeyService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @Test
    @DisplayName("GET /api/v1/prekeys/{userId} returns 200 and valid prekey bundle")
    void shouldReturnPrekeyBundleSuccessfully() throws Exception {
        String targetUserId = "bob-uuid-123";
        PrekeyBundle mockBundle = PrekeyBundle.builder()
                .userId(targetUserId)
                .identityPublicKey("base64-identity-pubkey")
                .signedPrekey(SignedPrekey.builder()
                        .id(1)
                        .publicKey("base64-signed-pubkey")
                        .signature("base64-signature")
                        .build())
                .oneTimePrekey(OTPKey.builder()
                        .id(10)
                        .publicKey("base64-otp-pubkey")
                        .build())
                .build();

        given(prekeyService.getPrekeyBundle(targetUserId)).willReturn(mockBundle);

        mockMvc.perform(get("/api/v1/prekeys/{userId}", targetUserId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(targetUserId))
                .andExpect(jsonPath("$.identityPublicKey").value("base64-identity-pubkey"))
                .andExpect(jsonPath("$.signedPrekey.publicKey").value("base64-signed-pubkey"))
                .andExpect(jsonPath("$.oneTimePrekey.id").value(10));
    }

    @Test
    @DisplayName("GET /api/v1/prekeys/{userId} returns 404 when user not found")
    void shouldReturn404WhenUserNotFound() throws Exception {
        String nonExistentUser = "unknown-uuid";
        given(prekeyService.getPrekeyBundle(nonExistentUser))
                .willThrow(new DomainException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found"));

        mockMvc.perform(get("/api/v1/prekeys/{userId}", nonExistentUser)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("USER_NOT_FOUND"));
    }
}
