package com.chatmessage.presentation.rest;

import com.chatmessage.application.presence.PresenceService;
import com.chatmessage.domain.auth.User;
import com.chatmessage.domain.repository.UserRepository;
import com.chatmessage.infrastructure.persistence.MongoAuthUserRepository;
import com.chatmessage.presentation.dto.UserSummaryDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.ResponseEntity;

import java.security.Principal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock
    private MongoAuthUserRepository authUserRepository;
    @Mock
    private MongoTemplate mongoTemplate;
    @Mock
    private PresenceService presenceService;
    @Mock
    private UserRepository e2eeUserRepository;
    @Mock
    private Principal principal;

    private UserController userController;

    @BeforeEach
    void setUp() {
        userController = new UserController(authUserRepository, mongoTemplate, presenceService, e2eeUserRepository);
    }

    @Test
    @DisplayName("listUsers should return real users sorted A-Z, excluding current user")
    void listUsers_success() {
        when(principal.getName()).thenReturn("user-current");

        User user1 = User.builder()
                .userId("user-1")
                .email("alice@example.com")
                .displayName("Alice")
                .build();
        User user2 = User.builder()
                .userId("user-2")
                .email("bob@example.com")
                .displayName("Bob")
                .build();

        when(mongoTemplate.find(any(Query.class), eq(User.class), eq("users")))
                .thenReturn(List.of(user1, user2));
        when(presenceService.isUserOnline("user-1")).thenReturn(true);
        when(presenceService.isUserOnline("user-2")).thenReturn(false);
        when(e2eeUserRepository.existsByUserId("user-1")).thenReturn(true);
        when(e2eeUserRepository.existsByUserId("user-2")).thenReturn(false);

        ResponseEntity<List<UserSummaryDto>> response = userController.listUsers(0, 50, principal);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        List<UserSummaryDto> body = response.getBody();
        assertThat(body).hasSize(2);

        UserSummaryDto dto1 = body.get(0);
        assertThat(dto1.getUserId()).isEqualTo("user-1");
        assertThat(dto1.getDisplayName()).isEqualTo("Alice");
        assertThat(dto1.getOnline()).isTrue();
        assertThat(dto1.getHasPrekeys()).isTrue();

        UserSummaryDto dto2 = body.get(1);
        assertThat(dto2.getUserId()).isEqualTo("user-2");
        assertThat(dto2.getDisplayName()).isEqualTo("Bob");
        assertThat(dto2.getOnline()).isFalse();
        assertThat(dto2.getHasPrekeys()).isFalse();
    }

    @Test
    @DisplayName("searchUsers should return matching users")
    void searchUsers_success() {
        when(principal.getName()).thenReturn("user-current");

        User user = User.builder()
                .userId("user-1")
                .email("alice@example.com")
                .displayName("Alice")
                .build();

        when(mongoTemplate.find(any(Query.class), eq(User.class), eq("users")))
                .thenReturn(List.of(user));

        ResponseEntity<List<UserSummaryDto>> response = userController.searchUsers("ali", principal);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).hasSize(1);
        assertThat(response.getBody().get(0).getEmail()).isEqualTo("alice@example.com");
    }

    @Test
    @DisplayName("searchUsers with empty query should return empty list")
    void searchUsers_emptyQuery() {
        ResponseEntity<List<UserSummaryDto>> response = userController.searchUsers("", principal);
        assertThat(response.getBody()).isEmpty();
    }

    @Test
    @DisplayName("getActivePresenceIds should return online user IDs")
    void getActivePresenceIds_returnsSet() {
        when(presenceService.getOnlineUserIds()).thenReturn(Set.of("user-1", "user-3"));

        ResponseEntity<Set<String>> response = userController.getActivePresenceIds();
        assertThat(response.getBody()).containsExactlyInAnyOrder("user-1", "user-3");
    }
}
