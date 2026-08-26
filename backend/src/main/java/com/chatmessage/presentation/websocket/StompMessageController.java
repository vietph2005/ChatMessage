package com.chatmessage.presentation.websocket;

import com.chatmessage.application.messaging.MessagingService;
import com.chatmessage.domain.model.EncryptedMessagePayload;
import com.chatmessage.domain.model.ReceiptSignal;
import com.chatmessage.domain.model.TypingSignal;
import com.chatmessage.domain.model.UnsendSignal;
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

    @MessageMapping("/message.unsend")
    public void handleUnsendMessage(@Payload UnsendSignal unsendSignal, Principal principal) {
        if (principal != null) {
            unsendSignal.setSenderId(principal.getName());
        }
        messagingService.processUnsend(unsendSignal);
    }

    @MessageMapping("/chat.typing")
    public void handleTyping(@Payload TypingSignal typingSignal, Principal principal) {
        if (principal != null) {
            typingSignal.setSenderId(principal.getName());
        }
        messagingService.processTyping(typingSignal);
    }
}
