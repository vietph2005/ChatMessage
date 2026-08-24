package com.chatmessage.application.auth;

import com.chatmessage.domain.auth.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Custom OAuth2 user service that extracts Google claims, invokes
 * {@link GoogleOAuthService} to provision or refresh the user record,
 * and enriches the authenticated principal with the ChatMessage internal {@code userId}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private final GoogleOAuthService googleOAuthService;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oAuth2User = super.loadUser(userRequest);

        Map<String, Object> attributes = oAuth2User.getAttributes();
        String sub = (String) attributes.get("sub");
        String email = (String) attributes.get("email");
        String name = (String) attributes.get("name");
        String picture = (String) attributes.get("picture");

        log.debug("OAuth2 user loaded: sub={}, email={}", sub, email);

        GoogleOAuthService.GoogleAuthResult authResult =
                googleOAuthService.provisionOrUpdateUser(sub, email, name, picture);
        User user = authResult.user();

        // Enrich attributes map with internal ChatMessage userId and isNewUser flag
        Map<String, Object> enrichedAttributes = new HashMap<>(attributes);
        enrichedAttributes.put("internalUserId", user.getUserId());
        enrichedAttributes.put("isNewUser", authResult.isNewUser());
        enrichedAttributes.put("displayName", user.getDisplayName());
        enrichedAttributes.put("profilePictureUrl", user.getProfilePictureUrl());

        return new DefaultOAuth2User(
                Collections.singleton(new SimpleGrantedAuthority("ROLE_USER")),
                enrichedAttributes,
                "sub"
        );
    }
}
