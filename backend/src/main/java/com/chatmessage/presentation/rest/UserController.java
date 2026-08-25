package com.chatmessage.presentation.rest;

import com.chatmessage.application.presence.PresenceService;
import com.chatmessage.domain.auth.User;
import com.chatmessage.domain.repository.UserRepository;
import com.chatmessage.infrastructure.persistence.MongoAuthUserRepository;
import com.chatmessage.presentation.dto.UserSummaryDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Collation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final MongoAuthUserRepository authUserRepository;
    private final MongoTemplate mongoTemplate;
    private final PresenceService presenceService;
    private final UserRepository e2eeUserRepository;

    /**
     * List all registered users (Directory) sorted A-Z by displayName/email, excluding current user.
     */
    @GetMapping
    public ResponseEntity<List<UserSummaryDto>> listUsers(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "50") int size,
            Principal principal) {
        String currentUserId = principal != null ? principal.getName() : "";

        Query query = new Query();
        if (currentUserId != null && !currentUserId.isBlank()) {
            query.addCriteria(Criteria.where("userId").ne(currentUserId));
        }

        // Case-insensitive alphabetical sort by displayName, then email
        query.with(Sort.by(Sort.Direction.ASC, "displayName", "email"))
                .collation(Collation.of("en").strength(Collation.ComparisonLevel.secondary()))
                .skip((long) page * size)
                .limit(size);

        List<User> users = mongoTemplate.find(query, User.class, "users");

        List<UserSummaryDto> dtos = users.stream()
                .map(this::toSummaryDto)
                .collect(Collectors.toList());

        return ResponseEntity.ok(dtos);
    }

    /**
     * Search users by email or displayName (excluding current user).
     */
    @GetMapping("/search")
    public ResponseEntity<List<UserSummaryDto>> searchUsers(
            @RequestParam(name = "query", required = false) String queryStr,
            Principal principal) {
        String currentUserId = principal != null ? principal.getName() : "";

        if (queryStr == null || queryStr.trim().isBlank()) {
            return ResponseEntity.ok(Collections.emptyList());
        }

        String keyword = queryStr.trim();
        // Regex search on email or displayName (case-insensitive)
        Criteria searchCriteria = new Criteria().orOperator(
                Criteria.where("email").regex(keyword, "i"),
                Criteria.where("displayName").regex(keyword, "i")
        );

        Criteria criteria = currentUserId != null && !currentUserId.isBlank()
                ? Criteria.where("userId").ne(currentUserId).andOperator(searchCriteria)
                : searchCriteria;

        Query query = new Query(criteria)
                .with(Sort.by(Sort.Direction.ASC, "displayName", "email"))
                .limit(20);

        List<User> users = mongoTemplate.find(query, User.class, "users");

        List<UserSummaryDto> dtos = users.stream()
                .map(this::toSummaryDto)
                .collect(Collectors.toList());

        return ResponseEntity.ok(dtos);
    }

    /**
     * Batch fetch user profiles by list of userIds (used for recent chat sidebar).
     */
    @GetMapping("/by-ids")
    public ResponseEntity<List<UserSummaryDto>> getUsersByIds(
            @RequestParam("ids") String idsParam,
            Principal principal) {
        if (idsParam == null || idsParam.isBlank()) {
            return ResponseEntity.ok(Collections.emptyList());
        }

        List<String> idList = Arrays.stream(idsParam.split(","))
                .map(String::trim)
                .filter(id -> !id.isEmpty())
                .collect(Collectors.toList());

        if (idList.isEmpty()) {
            return ResponseEntity.ok(Collections.emptyList());
        }

        Query query = new Query(Criteria.where("userId").in(idList));
        List<User> users = mongoTemplate.find(query, User.class, "users");

        List<UserSummaryDto> dtos = users.stream()
                .map(this::toSummaryDto)
                .collect(Collectors.toList());

        return ResponseEntity.ok(dtos);
    }

    /**
     * Get list of currently online user IDs.
     */
    @GetMapping("/presence/active-ids")
    public ResponseEntity<Set<String>> getActivePresenceIds() {
        return ResponseEntity.ok(presenceService.getOnlineUserIds());
    }

    /**
     * Get single user summary profile by userId.
     */
    @GetMapping("/{userId}")
    public ResponseEntity<UserSummaryDto> getUserById(@PathVariable String userId) {
        return authUserRepository.findByUserId(userId)
                .map(u -> ResponseEntity.ok(toSummaryDto(u)))
                .orElse(ResponseEntity.notFound().build());
    }

    private UserSummaryDto toSummaryDto(User user) {
        boolean isOnline = presenceService != null && presenceService.isUserOnline(user.getUserId());
        boolean hasPrekeys = false;
        try {
            hasPrekeys = e2eeUserRepository != null && e2eeUserRepository.existsByUserId(user.getUserId());
        } catch (Exception e) {
            log.debug("Prekey existence check failed for user {}: {}", user.getUserId(), e.getMessage());
        }

        return UserSummaryDto.builder()
                .userId(user.getUserId())
                .email(user.getEmail())
                .displayName(user.getDisplayName() != null ? user.getDisplayName() : user.getEmail())
                .profilePictureUrl(user.getProfilePictureUrl())
                .online(isOnline)
                .hasPrekeys(hasPrekeys)
                .build();
    }
}
