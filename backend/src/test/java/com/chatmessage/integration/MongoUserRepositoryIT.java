package com.chatmessage.integration;

import com.chatmessage.domain.model.OTPKey;
import com.chatmessage.domain.model.SignedPrekey;
import com.chatmessage.domain.model.User;
import com.chatmessage.infrastructure.persistence.MongoUserRepository;
import com.chatmessage.infrastructure.persistence.SpringDataMongoUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration Test cho {@link MongoUserRepository} với MongoDB thật.
 * <p>
 * Đặc biệt kiểm tra {@code popOneTimePrekey} — thao tác atomic dùng MongoTemplate
 * (không thể kiểm tra bằng mock vì logic nằm trong MongoDB query).
 */
class MongoUserRepositoryIT extends AbstractMongoIntegrationTest {

    @Autowired
    private MongoUserRepository userRepository;

    @Autowired
    private SpringDataMongoUserRepository springDataRepo;

    @AfterEach
    void cleanUp() {
        springDataRepo.deleteAll();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // save + findByUserId
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("save + findByUserId: round-trip lưu và đọc user với đầy đủ thông tin")
    void save_shouldPersistUserAndFindByUserId() {
        User user = buildUser("alice-uuid", "alice", 3);

        userRepository.save(user);
        Optional<User> found = userRepository.findByUserId("alice-uuid");

        assertThat(found).isPresent();
        assertThat(found.get().getUserId()).isEqualTo("alice-uuid");
        assertThat(found.get().getUsername()).isEqualTo("alice");
        assertThat(found.get().getIdentityPublicKey()).isEqualTo("identity-key-alice");
        assertThat(found.get().getPrekeyPoolSize()).isEqualTo(3);
        assertThat(found.get().getOneTimePrekeys()).hasSize(3);
    }

    @Test
    @DisplayName("findByUserId: trả về Optional.empty() khi user không tồn tại")
    void findByUserId_shouldReturnEmptyWhenUserNotFound() {
        Optional<User> found = userRepository.findByUserId("non-existent-uuid");
        assertThat(found).isEmpty();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // existsByUserId
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("existsByUserId: trả về true khi user đã được lưu")
    void existsByUserId_shouldReturnTrueAfterSave() {
        userRepository.save(buildUser("bob-uuid", "bob", 1));
        assertThat(userRepository.existsByUserId("bob-uuid")).isTrue();
    }

    @Test
    @DisplayName("existsByUserId: trả về false khi user không tồn tại")
    void existsByUserId_shouldReturnFalseForUnknownUser() {
        assertThat(userRepository.existsByUserId("ghost-uuid")).isFalse();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // popOneTimePrekey — đây là thao tác atomic dùng MongoTemplate
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("popOneTimePrekey: lấy key đầu tiên, xóa khỏi pool, giảm prekeyPoolSize đúng 1")
    void popOneTimePrekey_shouldRemoveFirstKeyAndDecrementPoolSize() {
        User user = buildUser("carol-uuid", "carol", 3);
        userRepository.save(user);

        Optional<OTPKey> popped = userRepository.popOneTimePrekey("carol-uuid");

        assertThat(popped).isPresent();
        assertThat(popped.get().getId()).isEqualTo(1); // key đầu tiên trong pool

        // Kiểm tra pool đã giảm
        User afterPop = userRepository.findByUserId("carol-uuid").orElseThrow();
        assertThat(afterPop.getOneTimePrekeys()).hasSize(2);
        assertThat(afterPop.getPrekeyPoolSize()).isEqualTo(2);
        // Key id=1 đã bị xóa
        assertThat(afterPop.getOneTimePrekeys().stream().map(OTPKey::getId))
                .doesNotContain(1);
    }

    @Test
    @DisplayName("popOneTimePrekey: trả về Optional.empty() khi pool rỗng")
    void popOneTimePrekey_shouldReturnEmptyWhenPoolIsEmpty() {
        User user = buildUser("dave-uuid", "dave", 0);
        userRepository.save(user);

        Optional<OTPKey> result = userRepository.popOneTimePrekey("dave-uuid");

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("popOneTimePrekey: pop toàn bộ pool lần lượt cho đến khi hết")
    void popOneTimePrekey_shouldExhaustPoolSequentially() {
        User user = buildUser("eve-uuid", "eve", 2);
        userRepository.save(user);

        Optional<OTPKey> first  = userRepository.popOneTimePrekey("eve-uuid");
        Optional<OTPKey> second = userRepository.popOneTimePrekey("eve-uuid");
        Optional<OTPKey> third  = userRepository.popOneTimePrekey("eve-uuid"); // pool đã rỗng

        assertThat(first).isPresent();
        assertThat(second).isPresent();
        assertThat(third).isEmpty();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // addOneTimePrekeys
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("addOneTimePrekeys: thêm keys mới vào pool và tăng prekeyPoolSize đúng")
    void addOneTimePrekeys_shouldIncreasePoolSizeCorrectly() {
        User user = buildUser("frank-uuid", "frank", 1);
        userRepository.save(user);

        List<OTPKey> newKeys = List.of(
                OTPKey.builder().id(100).publicKey("new-key-100").build(),
                OTPKey.builder().id(101).publicKey("new-key-101").build()
        );

        userRepository.addOneTimePrekeys("frank-uuid", newKeys);

        User afterAdd = userRepository.findByUserId("frank-uuid").orElseThrow();
        assertThat(afterAdd.getOneTimePrekeys()).hasSize(3); // 1 cũ + 2 mới
        assertThat(afterAdd.getPrekeyPoolSize()).isEqualTo(3);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // updateSignedPrekey
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("updateSignedPrekey: cập nhật signedPrekey và signature đúng field")
    void updateSignedPrekey_shouldUpdateSignedPrekeyAndSignature() {
        User user = buildUser("grace-uuid", "grace", 0);
        userRepository.save(user);

        SignedPrekey newSignedPrekey = SignedPrekey.builder()
                .id(99)
                .publicKey("new-signed-public-key")
                .signature("new-signature-base64")
                .build();

        userRepository.updateSignedPrekey("grace-uuid", newSignedPrekey);

        User updated = userRepository.findByUserId("grace-uuid").orElseThrow();
        assertThat(updated.getSignedPrekey().getId()).isEqualTo(99);
        assertThat(updated.getSignedPrekey().getPublicKey()).isEqualTo("new-signed-public-key");
        assertThat(updated.getSignedPrekeySignature()).isEqualTo("new-signature-base64");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Tạo User với {@code keyCount} OTP keys (id 1..keyCount) và prekeyPoolSize tương ứng.
     */
    private User buildUser(String userId, String username, int keyCount) {
        List<OTPKey> keys = new java.util.ArrayList<>();
        for (int i = 1; i <= keyCount; i++) {
            keys.add(OTPKey.builder()
                    .id(i)
                    .publicKey("otp-pubkey-" + i)
                    .build());
        }

        return User.builder()
                .userId(userId)
                .username(username)
                .identityPublicKey("identity-key-" + username)
                .signedPrekey(SignedPrekey.builder()
                        .id(1)
                        .publicKey("signed-pubkey-" + username)
                        .signature("signature-" + username)
                        .build())
                .signedPrekeySignature("signature-" + username)
                .oneTimePrekeys(keys)
                .prekeyPoolSize(keyCount)
                .build();
    }
}
