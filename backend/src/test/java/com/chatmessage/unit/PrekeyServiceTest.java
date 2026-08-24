package com.chatmessage.unit;

import com.chatmessage.application.prekey.PrekeyService;
import com.chatmessage.domain.exception.DomainException;
import com.chatmessage.domain.model.OTPKey;
import com.chatmessage.domain.model.PrekeyBundle;
import com.chatmessage.domain.model.SignedPrekey;
import com.chatmessage.domain.model.User;
import com.chatmessage.domain.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PrekeyServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private PrekeyService prekeyService;

    // ─────────────────────────────────────────────────────────────────────────
    // getPrekeyBundle
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getPrekeyBundle: throw DomainException(404) khi user không tồn tại")
    void getPrekeyBundle_shouldThrow404WhenUserNotFound() {
        String userId = "unknown-uuid";
        given(userRepository.findByUserId(userId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> prekeyService.getPrekeyBundle(userId))
                .isInstanceOf(DomainException.class)
                .satisfies(ex -> {
                    DomainException domainEx = (DomainException) ex;
                    assertThat(domainEx.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(domainEx.getErrorCode()).isEqualTo("USER_NOT_FOUND");
                });
    }

    @Test
    @DisplayName("getPrekeyBundle: trả về bundle đầy đủ khi user tồn tại và có OTP key")
    void getPrekeyBundle_shouldReturnFullBundleWithOtpKey() {
        String userId = "bob-uuid";
        SignedPrekey signedPrekey = SignedPrekey.builder()
                .id(1)
                .publicKey("base64-signed-pubkey")
                .signature("base64-signature")
                .build();
        OTPKey otpKey = OTPKey.builder()
                .id(10)
                .publicKey("base64-otp-pubkey")
                .build();
        User user = User.builder()
                .userId(userId)
                .identityPublicKey("base64-identity-pubkey")
                .signedPrekey(signedPrekey)
                .oneTimePrekeys(List.of(otpKey))
                .prekeyPoolSize(1)
                .build();

        given(userRepository.findByUserId(userId)).willReturn(Optional.of(user));
        given(userRepository.popOneTimePrekey(userId)).willReturn(Optional.of(otpKey));

        PrekeyBundle bundle = prekeyService.getPrekeyBundle(userId);

        assertThat(bundle.getUserId()).isEqualTo(userId);
        assertThat(bundle.getIdentityPublicKey()).isEqualTo("base64-identity-pubkey");
        assertThat(bundle.getSignedPrekey().getPublicKey()).isEqualTo("base64-signed-pubkey");
        assertThat(bundle.getOneTimePrekey()).isNotNull();
        assertThat(bundle.getOneTimePrekey().getId()).isEqualTo(10);

        verify(userRepository).findByUserId(userId);
        verify(userRepository).popOneTimePrekey(userId);
    }

    @Test
    @DisplayName("getPrekeyBundle: oneTimePrekey là null khi pool rỗng (vẫn trả bundle hợp lệ)")
    void getPrekeyBundle_shouldReturnBundleWithNullOtpKeyWhenPoolEmpty() {
        String userId = "carol-uuid";
        SignedPrekey signedPrekey = SignedPrekey.builder()
                .id(2)
                .publicKey("base64-signed-pubkey-carol")
                .signature("base64-sig-carol")
                .build();
        User user = User.builder()
                .userId(userId)
                .identityPublicKey("base64-identity-carol")
                .signedPrekey(signedPrekey)
                .prekeyPoolSize(0)
                .build();

        given(userRepository.findByUserId(userId)).willReturn(Optional.of(user));
        given(userRepository.popOneTimePrekey(userId)).willReturn(Optional.empty());

        PrekeyBundle bundle = prekeyService.getPrekeyBundle(userId);

        assertThat(bundle.getUserId()).isEqualTo(userId);
        assertThat(bundle.getSignedPrekey()).isNotNull();
        assertThat(bundle.getOneTimePrekey()).isNull();
    }
}
