package com.chatmessage.presentation.rest;

import com.chatmessage.application.prekey.PrekeyService;
import com.chatmessage.domain.model.PrekeyBundle;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/prekeys")
@RequiredArgsConstructor
public class PrekeyController {

    private final PrekeyService prekeyService;

    @GetMapping("/{userId}")
    public ResponseEntity<PrekeyBundle> getPrekeyBundle(@PathVariable String userId) {
        PrekeyBundle bundle = prekeyService.getPrekeyBundle(userId);
        return ResponseEntity.ok(bundle);
    }
}
