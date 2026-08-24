package com.chatmessage.presentation.websocket;

import com.chatmessage.application.session.SessionRecoveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Slf4j
@Controller
@RequiredArgsConstructor
public class StompSessionController {

    private final SessionRecoveryService sessionRecoveryService;

    @MessageMapping("/session.resync")
    public void handleResyncRequest(@Payload SessionRecoveryService.ResyncRequestDto request, Principal principal) {
        if (principal != null) {
            request.setRequesterId(principal.getName());
        }
        sessionRecoveryService.processResyncRequest(request);
    }
}
