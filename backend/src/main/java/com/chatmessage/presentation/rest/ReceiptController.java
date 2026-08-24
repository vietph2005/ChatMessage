package com.chatmessage.presentation.rest;

import com.chatmessage.application.messaging.MessagingService;
import com.chatmessage.domain.model.ReceiptSignal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/receipts")
@RequiredArgsConstructor
public class ReceiptController {

    private final MessagingService messagingService;

    @PostMapping
    public ResponseEntity<Void> sendReceipt(@RequestBody ReceiptSignal receipt) {
        messagingService.processReceipt(receipt);
        return ResponseEntity.status(HttpStatus.ACCEPTED).build();
    }
}
