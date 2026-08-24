package com.chatmessage.integration;

import com.chatmessage.application.messaging.MessagingService;
import com.chatmessage.domain.model.EncryptedMessagePayload;
import com.chatmessage.domain.model.ReceiptSignal;
import com.chatmessage.domain.repository.DeliveryQueueRepository;
import com.chatmessage.domain.repository.UserRepository;
import com.chatmessage.infrastructure.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.springframework.web.socket.sockjs.client.SockJsClient;
import org.springframework.web.socket.sockjs.client.WebSocketTransport;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class StompMessagingIntegrationTest {

    @LocalServerPort
    private int port;

    @MockBean
    private MessagingService messagingService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private DeliveryQueueRepository deliveryQueueRepository;

    private WebSocketStompClient stompClient;

    @BeforeEach
    void setUp() {
        stompClient = new WebSocketStompClient(
                new SockJsClient(List.of(new WebSocketTransport(new StandardWebSocketClient())))
        );
        com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();
        objectMapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper);
        stompClient.setMessageConverter(converter);
    }

    @Test
    @DisplayName("STOMP client connects and sends encrypted message via /app/message.send")
    void shouldSendEncryptedMessageOverStomp() throws Exception {
        String url = "ws://localhost:" + port + "/ws";
        StompSessionHandlerAdapter sessionHandler = new StompSessionHandlerAdapter() {};

        StompSession session = stompClient.connectAsync(url, sessionHandler).get(10, TimeUnit.SECONDS);
        assertNotNull(session);

        EncryptedMessagePayload payload = EncryptedMessagePayload.builder()
                .payloadId("msg-100")
                .recipientId("bob-uuid")
                .ciphertext("enc-content")
                .build();

        session.send("/app/message.send", payload);

        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> verify(messagingService).processOutboundMessage(any(EncryptedMessagePayload.class)));
    }

    @Test
    @DisplayName("STOMP client sends receipt signal via /app/receipt.send")
    void shouldSendReceiptOverStomp() throws Exception {
        String url = "ws://localhost:" + port + "/ws";
        StompSessionHandlerAdapter sessionHandler = new StompSessionHandlerAdapter() {};

        StompSession session = stompClient.connectAsync(url, sessionHandler).get(10, TimeUnit.SECONDS);
        assertNotNull(session);

        ReceiptSignal receipt = ReceiptSignal.builder()
                .payloadId("msg-100")
                .recipientId("alice-uuid")
                .type("READ")
                .build();

        session.send("/app/receipt.send", receipt);

        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> verify(messagingService).processReceipt(any(ReceiptSignal.class)));
    }
}
