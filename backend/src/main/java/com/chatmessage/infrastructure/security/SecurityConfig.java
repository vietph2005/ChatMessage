package com.chatmessage.infrastructure.security;

import com.chatmessage.application.auth.CustomOAuth2UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Autowired(required = false) JwtAuthFilter jwtAuthFilter,
            @Autowired(required = false) SessionAuthFilter sessionAuthFilter,
            @Autowired(required = false) CustomOAuth2UserService customOAuth2UserService,
            @Autowired(required = false) OAuth2SuccessHandler oAuth2SuccessHandler
    ) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/ws/**", "/actuator/**", "/api/v1/auth/**", "/login/oauth2/**", "/oauth2/**").permitAll()
                        .anyRequest().authenticated()
                );

        if (customOAuth2UserService != null && oAuth2SuccessHandler != null) {
            http.oauth2Login(oauth2 -> oauth2
                    .userInfoEndpoint(userInfo -> userInfo.userService(customOAuth2UserService))
                    .successHandler(oAuth2SuccessHandler)
            );
        }

        if (sessionAuthFilter != null) {
            http.addFilterBefore(sessionAuthFilter, UsernamePasswordAuthenticationFilter.class);
        }

        if (jwtAuthFilter != null) {
            if (sessionAuthFilter != null) {
                http.addFilterBefore(jwtAuthFilter, SessionAuthFilter.class);
            } else {
                http.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
            }
        }

        return http.build();
    }
}
