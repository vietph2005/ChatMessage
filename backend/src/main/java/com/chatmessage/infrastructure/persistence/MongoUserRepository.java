package com.chatmessage.infrastructure.persistence;

import com.chatmessage.domain.model.OTPKey;
import com.chatmessage.domain.model.SignedPrekey;
import com.chatmessage.domain.model.User;
import com.chatmessage.domain.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class MongoUserRepository implements UserRepository {

    private final SpringDataMongoUserRepository springDataRepo;
    private final MongoTemplate mongoTemplate;

    @Override
    public Optional<User> findByUserId(String userId) {
        return springDataRepo.findByUserId(userId);
    }

    @Override
    public User save(User user) {
        if (user.getOneTimePrekeys() != null) {
            user.setPrekeyPoolSize(user.getOneTimePrekeys().size());
        }
        return springDataRepo.save(user);
    }

    @Override
    public boolean existsByUserId(String userId) {
        return springDataRepo.existsByUserId(userId);
    }

    @Override
    public Optional<OTPKey> popOneTimePrekey(String userId) {
        Query query = new Query(Criteria.where("userId").is(userId).and("prekeyPoolSize").gt(0));
        User user = mongoTemplate.findOne(query, User.class);
        if (user == null || user.getOneTimePrekeys() == null || user.getOneTimePrekeys().isEmpty()) {
            return Optional.empty();
        }

        OTPKey keyToPop = user.getOneTimePrekeys().get(0);

        Update update = new Update()
                .pull("oneTimePrekeys", Query.query(Criteria.where("id").is(keyToPop.getId())))
                .inc("prekeyPoolSize", -1);

        mongoTemplate.updateFirst(Query.query(Criteria.where("userId").is(userId)), update, User.class);

        return Optional.of(keyToPop);
    }

    @Override
    public void addOneTimePrekeys(String userId, List<OTPKey> newKeys) {
        Update update = new Update()
                .push("oneTimePrekeys").each(newKeys.toArray())
                .inc("prekeyPoolSize", newKeys.size());
        mongoTemplate.updateFirst(Query.query(Criteria.where("userId").is(userId)), update, User.class);
    }

    @Override
    public void updateSignedPrekey(String userId, SignedPrekey signedPrekey) {
        Update update = new Update()
                .set("signedPrekey", signedPrekey)
                .set("signedPrekeySignature", signedPrekey.getSignature());
        mongoTemplate.updateFirst(Query.query(Criteria.where("userId").is(userId)), update, User.class);
    }

    @Override
    public void initializePrekeys(String userId, String identityPublicKey, SignedPrekey signedPrekey, List<OTPKey> oneTimePrekeys) {
        Update update = new Update()
                .set("identityPublicKey", identityPublicKey)
                .set("signedPrekey", signedPrekey)
                .set("signedPrekeySignature", signedPrekey != null ? signedPrekey.getSignature() : null)
                .set("oneTimePrekeys", oneTimePrekeys)
                .set("prekeyPoolSize", oneTimePrekeys != null ? oneTimePrekeys.size() : 0);
        mongoTemplate.upsert(Query.query(Criteria.where("userId").is(userId)), update, User.class);
    }
}
