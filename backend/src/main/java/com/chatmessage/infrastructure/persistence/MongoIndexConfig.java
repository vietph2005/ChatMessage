package com.chatmessage.infrastructure.persistence;

import com.chatmessage.domain.auth.EmailVerificationToken;
import com.chatmessage.domain.auth.PasswordResetToken;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;

import java.util.concurrent.TimeUnit;

/**
 * Ensures MongoDB TTL indexes are created on token collections (T088).
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class MongoIndexConfig {

    private final MongoTemplate mongoTemplate;

    @PostConstruct
    public void initIndexes() {
        try {
            // TTL index on EmailVerificationToken.expiresAt
            mongoTemplate.indexOps(EmailVerificationToken.class)
                    .ensureIndex(new Index().on("expiresAt", Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));

            // TTL index on PasswordResetToken.expiresAt
            mongoTemplate.indexOps(PasswordResetToken.class)
                    .ensureIndex(new Index().on("expiresAt", Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));

            log.info("MongoDB TTL indexes ensured for auth tokens.");
        } catch (Exception e) {
            log.warn("Could not automatically create TTL indexes on startup: {}", e.getMessage());
        }
    }
}
