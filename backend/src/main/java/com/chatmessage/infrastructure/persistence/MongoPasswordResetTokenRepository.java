package com.chatmessage.infrastructure.persistence;

import com.chatmessage.domain.auth.PasswordResetToken;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MongoPasswordResetTokenRepository extends MongoRepository<PasswordResetToken, String> {
    Optional<PasswordResetToken> findByTokenValue(String tokenValue);
    void deleteByUserId(String userId);
}
