package com.chatmessage.integration;

import com.chatmessage.application.session.SessionRecoveryService;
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
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SessionResyncIntegrationTest {

    @LocalServerPort
    private int port;

    @MockBean
    private SessionRecoveryService sessionRecoveryService;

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
    @DisplayName("STOMP client sends session.resync message and triggers recovery workflow")
    void shouldHandleSessionResyncOverStomp() throws Exception {
        String url = "ws://localhost:" + port + "/ws";
        StompSessionHandlerAdapter sessionHandler = new StompSessionHandlerAdapter() {};

        StompSession session = stompClient.connectAsync(url, sessionHandler).get(10, TimeUnit.SECONDS);
        assertNotNull(session);

        SessionRecoveryService.ResyncRequestDto request = SessionRecoveryService.ResyncRequestDto.builder()
                .requesterId("alice-uuid")
                .targetUserId("bob-uuid")
                .failedPayloadId("msg-failed-999")
                .timestamp(Instant.now())
                .build();

        session.send("/app/session.resync", request);

        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> verify(sessionRecoveryService).processResyncRequest(any(SessionRecoveryService.ResyncRequestDto.class)));
    }
}
