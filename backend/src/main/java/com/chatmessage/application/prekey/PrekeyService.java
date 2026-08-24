package com.chatmessage.application.prekey;

import com.chatmessage.domain.exception.DomainException;
import com.chatmessage.domain.model.OTPKey;
import com.chatmessage.domain.model.PrekeyBundle;
import com.chatmessage.domain.model.User;
import com.chatmessage.domain.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PrekeyService {

    private final UserRepository userRepository;

    public PrekeyBundle getPrekeyBundle(String userId) {
        User user = userRepository.findByUserId(userId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found with id: " + userId));

        Optional<OTPKey> otpKey = userRepository.popOneTimePrekey(userId);

        return PrekeyBundle.builder()
                .userId(user.getUserId())
                .identityPublicKey(user.getIdentityPublicKey())
                .signedPrekey(user.getSignedPrekey())
                .oneTimePrekey(otpKey.orElse(null))
                .build();
    }
}
