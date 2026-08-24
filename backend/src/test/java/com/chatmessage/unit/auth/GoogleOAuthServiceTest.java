package com.chatmessage.unit.auth;

import com.chatmessage.application.auth.GoogleOAuthService;
import com.chatmessage.domain.auth.AuthMethod;
import com.chatmessage.domain.auth.User;
import com.chatmessage.infrastructure.persistence.MongoAuthUserRepository;
import com.chatmessage.presentation.auth.AuthException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GoogleOAuthServiceTest {

    @Mock
    private MongoAuthUserRepository userRepository;

    private GoogleOAuthService googleOAuthService;

    @BeforeEach
    void setUp() {
        googleOAuthService = new GoogleOAuthService(userRepository);
    }

    @Test
    @DisplayName("First-time Google login provisions a new User record with isNewUser=true")
    void firstTimeLogin_shouldProvisionNewUser() {
        String sub = "google-sub-12345";
        String email = "alice@example.com";
        String name = "Alice Wonderland";
        String picture = "https://lh3.googleusercontent.com/alice.jpg";

        given(userRepository.findByGoogleSubjectId(sub)).willReturn(Optional.empty());
        given(userRepository.findByEmail(email)).willReturn(Optional.empty());
        given(userRepository.save(any(User.class))).willAnswer(inv -> inv.getArgument(0));

        GoogleOAuthService.GoogleAuthResult result =
                googleOAuthService.provisionOrUpdateUser(sub, email, name, picture);

        assertThat(result.isNewUser()).isTrue();
        User user = result.user();
        assertThat(user.getGoogleSubjectId()).isEqualTo(sub);
        assertThat(user.getEmail()).isEqualTo(email);
        assertThat(user.getDisplayName()).isEqualTo(name);
        assertThat(user.getProfilePictureUrl()).isEqualTo(picture);
        assertThat(user.getAuthMethod()).isEqualTo(AuthMethod.GOOGLE);
        assertThat(user.isEmailVerified()).isTrue();

        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("Returning Google user updates profile picture and name on sign-in (FR-003)")
    void returningUser_shouldUpdateProfileAttributes() {
        String sub = "google-sub-12345";
        String email = "alice@example.com";
        String updatedName = "Alice New Name";
        String updatedPic = "https://lh3.googleusercontent.com/new.jpg";

        User existingUser = User.builder()
                .userId("existing-uuid")
                .googleSubjectId(sub)
                .email(email)
                .displayName("Old Name")
                .profilePictureUrl("https://old.jpg")
                .authMethod(AuthMethod.GOOGLE)
                .emailVerified(true)
                .createdAt(Instant.now().minusSeconds(3600))
                .build();

        given(userRepository.findByGoogleSubjectId(sub)).willReturn(Optional.of(existingUser));
        given(userRepository.save(any(User.class))).willAnswer(inv -> inv.getArgument(0));

        GoogleOAuthService.GoogleAuthResult result =
                googleOAuthService.provisionOrUpdateUser(sub, email, updatedName, updatedPic);

        assertThat(result.isNewUser()).isFalse();
        User updated = result.user();
        assertThat(updated.getDisplayName()).isEqualTo(updatedName);
        assertThat(updated.getProfilePictureUrl()).isEqualTo(updatedPic);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getDisplayName()).isEqualTo(updatedName);
    }

    @Test
    @DisplayName("Email conflict with EMAIL account throws AuthException (FR-020)")
    void emailConflictWithEmailAccount_shouldThrowException() {
        String sub = "google-sub-different";
        String email = "alice@example.com";

        User existingEmailUser = User.builder()
                .userId("email-user-uuid")
                .email(email)
                .authMethod(AuthMethod.EMAIL)
                .build();

        given(userRepository.findByGoogleSubjectId(sub)).willReturn(Optional.empty());
        given(userRepository.findByEmail(email)).willReturn(Optional.of(existingEmailUser));

        assertThatThrownBy(() -> googleOAuthService.provisionOrUpdateUser(sub, email, "Alice", null))
                .isInstanceOf(AuthException.class);
    }
}
