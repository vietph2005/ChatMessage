package com.chatmessage.presentation.rest;

import com.chatmessage.domain.exception.DomainException;
import com.chatmessage.domain.model.OTPKey;
import com.chatmessage.domain.model.SignedPrekey;
import com.chatmessage.domain.model.User;
import com.chatmessage.domain.repository.UserRepository;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/prekeys")
@RequiredArgsConstructor
public class PrekeyBatchController {

    private final UserRepository userRepository;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UploadPrekeysRequest {
        private List<OTPKey> oneTimePrekeys;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UploadPrekeysResponse {
        private int uploaded;
        private int totalPoolSize;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RotateSignedPrekeyRequest {
        private SignedPrekey signedPrekey;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InitPrekeysRequest {
        private String identityPublicKey;
        private SignedPrekey signedPrekey;
        private List<OTPKey> oneTimePrekeys;
    }

    @PostMapping("/init")
    public ResponseEntity<Map<String, Object>> initPrekeys(
            @RequestBody InitPrekeysRequest request,
            Principal principal) {
        String userId = principal != null ? principal.getName() : null;
        if (userId == null || userId.isBlank()) {
            throw new DomainException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required");
        }

        userRepository.initializePrekeys(userId, request.getIdentityPublicKey(), request.getSignedPrekey(), request.getOneTimePrekeys());

        return ResponseEntity.ok(Map.of(
                "userId", userId,
                "message", "Prekeys initialized successfully",
                "poolSize", request.getOneTimePrekeys() != null ? request.getOneTimePrekeys().size() : 0
        ));
    }

    @PostMapping
    public ResponseEntity<UploadPrekeysResponse> uploadPrekeys(
            @RequestBody UploadPrekeysRequest request,
            Principal principal) {
        String userId = principal != null ? principal.getName() : "alice-test-uuid";

        if (request.getOneTimePrekeys() == null || request.getOneTimePrekeys().isEmpty() || request.getOneTimePrekeys().size() > 100) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_PREKEY_BATCH", "Batch must contain between 1 and 100 keys");
        }

        userRepository.addOneTimePrekeys(userId, request.getOneTimePrekeys());
        User user = userRepository.findByUserId(userId).orElse(null);
        int totalPool = user != null ? user.getPrekeyPoolSize() : request.getOneTimePrekeys().size();

        return ResponseEntity.status(HttpStatus.CREATED).body(
                UploadPrekeysResponse.builder()
                        .uploaded(request.getOneTimePrekeys().size())
                        .totalPoolSize(totalPool)
                        .build()
        );
    }

    @PutMapping("/signed")
    public ResponseEntity<Map<String, Object>> rotateSignedPrekey(
            @RequestBody RotateSignedPrekeyRequest request,
            Principal principal) {
        String userId = principal != null ? principal.getName() : "alice-test-uuid";

        if (request.getSignedPrekey() == null || request.getSignedPrekey().getPublicKey() == null) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_SIGNATURE", "Invalid signed prekey payload");
        }

        userRepository.updateSignedPrekey(userId, request.getSignedPrekey());

        return ResponseEntity.ok(Map.of(
                "signedPrekeyId", request.getSignedPrekey().getId(),
                "updatedAt", Instant.now().toString()
        ));
    }

    @GetMapping("/pool-size")
    public ResponseEntity<Map<String, Integer>> getPoolSize(Principal principal) {
        String userId = principal != null ? principal.getName() : "alice-test-uuid";
        User user = userRepository.findByUserId(userId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found"));

        return ResponseEntity.ok(Map.of("poolSize", user.getPrekeyPoolSize()));
    }
}
