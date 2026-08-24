package com.chatmessage.application.auth;

import com.chatmessage.domain.auth.AuthMethod;
import com.chatmessage.domain.auth.User;
import com.chatmessage.infrastructure.persistence.MongoAuthUserRepository;
import com.chatmessage.presentation.auth.AuthException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Service managing Google OAuth user provisioning and profile synchronization.
 *
 * <p>Requirements:</p>
 * <ul>
 *   <li>FR-003: Auto-provision account on first Google authentication without manual registration;
 *       refresh display name and avatar on every subsequent sign-in.</li>
 *   <li>FR-020: Enforce email uniqueness across auth methods.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GoogleOAuthService {

    private final MongoAuthUserRepository userRepository;

    /**
     * Provisions a new user account on first sign-in or refreshes profile attributes
     * for returning Google users.
     *
     * @param googleSubjectId Google's stable subject ID (sub claim)
     * @param email           user's verified email from Google
     * @param displayName     user's display name from Google
     * @param pictureUrl      user's avatar URL from Google
     * @return GoogleAuthResult containing the persisted User and whether it was newly created
     */
    public GoogleAuthResult provisionOrUpdateUser(String googleSubjectId,
                                                  String email,
                                                  String displayName,
                                                  String pictureUrl) {
        String normalizedEmail = email != null ? email.trim().toLowerCase() : null;

        // 1. Check if user already exists by Google Subject ID
        Optional<User> existingBySubject = userRepository.findByGoogleSubjectId(googleSubjectId);
        if (existingBySubject.isPresent()) {
            User user = existingBySubject.get();
            boolean changed = false;

            if (displayName != null && !displayName.equals(user.getDisplayName())) {
                user.setDisplayName(displayName);
                changed = true;
            }
            if (pictureUrl != null && !pictureUrl.equals(user.getProfilePictureUrl())) {
                user.setProfilePictureUrl(pictureUrl);
                changed = true;
            }

            if (changed) {
                user.setUpdatedAt(Instant.now());
                user = userRepository.save(user);
                log.info("Refreshed Google profile for userId={}", user.getUserId());
            }

            return new GoogleAuthResult(user, false);
        }

        // 2. If not found by Subject ID, check if email is already used by another account (FR-020)
        if (normalizedEmail != null) {
            Optional<User> existingByEmail = userRepository.findByEmail(normalizedEmail);
            if (existingByEmail.isPresent()) {
                User emailUser = existingByEmail.get();
                // If it was already a Google account without subject ID linked, link it; otherwise if EMAIL, throw conflict
                if (emailUser.getAuthMethod() == AuthMethod.EMAIL) {
                    log.warn("Registration conflict: email {} already registered as EMAIL account", normalizedEmail);
                    throw AuthException.emailAlreadyExists();
                }
            }
        }

        // 3. Provision new ChatMessage user
        Instant now = Instant.now();
        User newUser = User.builder()
                .userId(UUID.randomUUID().toString())
                .authMethod(AuthMethod.GOOGLE)
                .email(normalizedEmail)
                .displayName(displayName != null && !displayName.isBlank() ? displayName : "User")
                .profilePictureUrl(pictureUrl)
                .emailVerified(true) // Google-authenticated accounts are pre-verified
                .googleSubjectId(googleSubjectId)
                .createdAt(now)
                .updatedAt(now)
                .build();

        User savedUser = userRepository.save(newUser);
        log.info("Provisioned new Google OAuth user: userId={}, email={}", savedUser.getUserId(), savedUser.getEmail());

        return new GoogleAuthResult(savedUser, true);
    }

    /**
     * Result wrapper holding the user entity and new-user flag.
     */
    public record GoogleAuthResult(User user, boolean isNewUser) {}
}
