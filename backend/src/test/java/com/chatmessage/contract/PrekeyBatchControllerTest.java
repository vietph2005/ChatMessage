package com.chatmessage.contract;

import com.chatmessage.domain.model.OTPKey;
import com.chatmessage.domain.model.SignedPrekey;
import com.chatmessage.domain.model.User;
import com.chatmessage.domain.repository.UserRepository;
import com.chatmessage.infrastructure.security.JwtTokenProvider;
import com.chatmessage.presentation.rest.PrekeyBatchController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PrekeyBatchController.class)
@AutoConfigureMockMvc(addFilters = false)
class PrekeyBatchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @Test
    @DisplayName("POST /api/v1/prekeys uploads a batch and returns 201 Created")
    void shouldUploadPrekeyBatch() throws Exception {
        String json = """
                {
                  "oneTimePrekeys": [
                    { "id": 1, "publicKey": "pubkey-1" },
                    { "id": 2, "publicKey": "pubkey-2" }
                  ]
                }
                """;

        User mockUser = User.builder().userId("alice-test-uuid").prekeyPoolSize(2).build();
        given(userRepository.findByUserId("alice-test-uuid")).willReturn(Optional.of(mockUser));

        mockMvc.perform(post("/api/v1/prekeys")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uploaded").value(2))
                .andExpect(jsonPath("$.totalPoolSize").value(2));
    }

    @Test
    @DisplayName("GET /api/v1/prekeys/pool-size returns 200 with pool size")
    void shouldGetPoolSize() throws Exception {
        User mockUser = User.builder().userId("alice-test-uuid").prekeyPoolSize(42).build();
        given(userRepository.findByUserId("alice-test-uuid")).willReturn(Optional.of(mockUser));

        mockMvc.perform(get("/api/v1/prekeys/pool-size"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.poolSize").value(42));
    }
}
