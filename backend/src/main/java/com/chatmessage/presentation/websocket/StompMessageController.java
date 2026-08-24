package com.chatmessage.presentation.websocket;

import com.chatmessage.application.messaging.MessagingService;
import com.chatmessage.domain.model.EncryptedMessagePayload;
import com.chatmessage.domain.model.ReceiptSignal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Slf4j
@Controller
@RequiredArgsConstructor
public class StompMessageController {

    private final MessagingService messagingService;

    @MessageMapping("/message.send")
    public void handleSendMessage(@Payload EncryptedMessagePayload payload, Principal principal) {
        if (principal != null) {
            payload.setSenderId(principal.getName());
        }
        messagingService.processOutboundMessage(payload);
    }

    @MessageMapping("/receipt.send")
    public void handleSendReceipt(@Payload ReceiptSignal receipt, Principal principal) {
        messagingService.processReceipt(receipt);
    }
}
