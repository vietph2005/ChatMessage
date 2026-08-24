package com.chatmessage.infrastructure.persistence;

import com.chatmessage.domain.auth.EmailVerificationToken;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MongoEmailVerificationTokenRepository extends MongoRepository<EmailVerificationToken, String> {
    Optional<EmailVerificationToken> findByTokenValue(String tokenValue);
    Optional<EmailVerificationToken> findTopByEmailOrderByCreatedAtDesc(String email);
    void deleteByUserId(String userId);
}
