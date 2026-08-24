package com.chatmessage.infrastructure.persistence;

import com.chatmessage.domain.auth.PasswordCredential;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MongoPasswordCredentialRepository extends MongoRepository<PasswordCredential, String> {
    Optional<PasswordCredential> findByUserId(String userId);
    void deleteByUserId(String userId);
}
