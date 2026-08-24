package com.chatmessage.infrastructure.persistence;

import com.chatmessage.domain.auth.User;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data MongoDB repository for authentication {@link User} documents.
 * Provides finders needed by Google OAuth and Email/Password auth flows.
 *
 * <p>Note: This is distinct from the E2EE messaging {@code MongoUserRepository}
 * which manages the pre-key user model. This repository owns the {@code users}
 * collection for the authentication feature (002-google-oauth-authentication).</p>
 */
@Repository
public interface MongoAuthUserRepository extends MongoRepository<User, String> {

    /**
     * Find a user by their normalised (lowercase) email address.
     * Used to detect duplicate registrations (FR-020) and email sign-in.
     */
    Optional<User> findByEmail(String email);

    /**
     * Find a user by their Google subject identifier ({@code sub} claim).
     * Used to distinguish first-time registration from returning sign-in (FR-003).
     */
    Optional<User> findByGoogleSubjectId(String googleSubjectId);

    /**
     * Find a user by their application-level UUID.
     * Used for session validation and profile retrieval.
     */
    Optional<User> findByUserId(String userId);

    /**
     * Check whether a user with the given email already exists.
     * Used for duplicate-email detection during registration (FR-020).
     */
    boolean existsByEmail(String email);
}
