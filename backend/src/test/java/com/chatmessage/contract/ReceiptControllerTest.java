package com.chatmessage.contract;

import com.chatmessage.application.messaging.MessagingService;
import com.chatmessage.domain.model.ReceiptSignal;
import com.chatmessage.infrastructure.security.JwtTokenProvider;
import com.chatmessage.presentation.rest.ReceiptController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReceiptController.class)
@AutoConfigureMockMvc(addFilters = false)
class ReceiptControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MessagingService messagingService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @Test
    @DisplayName("POST /api/v1/receipts returns 202 Accepted and triggers processReceipt")
    void shouldProcessReceiptAndReturn202Accepted() throws Exception {
        String jsonPayload = """
                {
                    "payloadId": "msg-uuid-100",
                    "recipientId": "alice-uuid",
                    "type": "DELIVERED"
                }
                """;

        mockMvc.perform(post("/api/v1/receipts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonPayload))
                .andExpect(status().isAccepted());

        verify(messagingService).processReceipt(any(ReceiptSignal.class));
    }
}
