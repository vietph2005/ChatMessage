package com.chatmessage.integration.auth;

import com.chatmessage.domain.auth.AuthMethod;
import com.chatmessage.domain.auth.User;
import com.chatmessage.infrastructure.persistence.MongoAuthUserRepository;
import com.chatmessage.integration.AbstractMongoIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration Test for {@link MongoAuthUserRepository} with real MongoDB via Testcontainers.
 */
class MongoAuthUserRepositoryIT extends AbstractMongoIntegrationTest {

    @Autowired
    private MongoAuthUserRepository userRepository;

    @AfterEach
    void cleanUp() {
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Persist and retrieve Google user by googleSubjectId")
    void googleUser_shouldBePersistedAndRetrievableBySubjectId() {
        String userId = UUID.randomUUID().toString();
        String sub = "google-sub-xyz987";
        String email = "test.google@domain.com";

        User user = User.builder()
                .userId(userId)
                .googleSubjectId(sub)
                .email(email)
                .displayName("Google Tester")
                .profilePictureUrl("https://example.com/avatar.png")
                .authMethod(AuthMethod.GOOGLE)
                .emailVerified(true)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        userRepository.save(user);

        Optional<User> bySub = userRepository.findByGoogleSubjectId(sub);
        assertThat(bySub).isPresent();
        assertThat(bySub.get().getUserId()).isEqualTo(userId);
        assertThat(bySub.get().getEmail()).isEqualTo(email);
        assertThat(bySub.get().getDisplayName()).isEqualTo("Google Tester");
        assertThat(bySub.get().getAuthMethod()).isEqualTo(AuthMethod.GOOGLE);
        assertThat(bySub.get().isEmailVerified()).isTrue();

        Optional<User> byEmail = userRepository.findByEmail(email);
        assertThat(byEmail).isPresent();
        assertThat(byEmail.get().getGoogleSubjectId()).isEqualTo(sub);

        Optional<User> byUserId = userRepository.findByUserId(userId);
        assertThat(byUserId).isPresent();
    }
}
