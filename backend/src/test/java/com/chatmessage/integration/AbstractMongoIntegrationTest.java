package com.chatmessage.integration;

import org.junit.jupiter.api.BeforeAll;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Base class cho các Integration Tests cần kết nối MongoDB thật.
 * <p>
 * Sử dụng Testcontainers để spin up một MongoDB container độc lập cho mỗi test run.
 * Tất cả subclass đều dùng chung một container instance duy nhất (static) để tiết kiệm thời gian khởi động.
 */
@Testcontainers
@SpringBootTest
public abstract class AbstractMongoIntegrationTest {

    @Container
    static final MongoDBContainer MONGO_CONTAINER = new MongoDBContainer("mongo:7.0")
            .withReuse(false);

    @BeforeAll
    static void startContainers() {
        MONGO_CONTAINER.start();
    }

    @DynamicPropertySource
    static void overrideMongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", MONGO_CONTAINER::getReplicaSetUrl);
    }
}
