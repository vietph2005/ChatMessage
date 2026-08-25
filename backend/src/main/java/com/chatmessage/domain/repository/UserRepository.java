package com.chatmessage.domain.repository;

import com.chatmessage.domain.model.OTPKey;
import com.chatmessage.domain.model.SignedPrekey;
import com.chatmessage.domain.model.User;

import java.util.List;
import java.util.Optional;

public interface UserRepository {
    Optional<User> findByUserId(String userId);
    User save(User user);
    boolean existsByUserId(String userId);
    Optional<OTPKey> popOneTimePrekey(String userId);
    void addOneTimePrekeys(String userId, List<OTPKey> newKeys);
    void updateSignedPrekey(String userId, SignedPrekey signedPrekey);
    void initializePrekeys(String userId, String identityPublicKey, SignedPrekey signedPrekey, List<OTPKey> oneTimePrekeys);
}
