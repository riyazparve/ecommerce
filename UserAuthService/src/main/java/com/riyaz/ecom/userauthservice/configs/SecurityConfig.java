package com.riyaz.ecom.userauthservice.configs;

import com.riyaz.ecom.userauthservice.services.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;

import java.util.ArrayList;
import java.util.List;

import java.io.IOException;

@Configuration
public class SecurityConfig {

    @Bean
    ClientRegistrationRepository clientRegistrationRepository(
            @Value("${GOOGLE_CLIENT_ID:}") String googleClientId,
            @Value("${GOOGLE_CLIENT_SECRET:}") String googleClientSecret,
            @Value("${FACEBOOK_CLIENT_ID:}") String facebookClientId,
            @Value("${FACEBOOK_CLIENT_SECRET:}") String facebookClientSecret
    ) {
        List<ClientRegistration> registrations = new ArrayList<>();
        if (googleClientId != null && !googleClientId.isBlank()) {
            registrations.add(ClientRegistration.withRegistrationId("google")
                    .clientId(googleClientId)
                    .clientSecret(googleClientSecret)
                    .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                    .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                    .scope("openid", "profile", "email")
                    .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                    .tokenUri("https://oauth2.googleapis.com/token")
                    .jwkSetUri("https://www.googleapis.com/oauth2/v3/certs")
                    .userInfoUri("https://www.googleapis.com/oauth2/v3/userinfo")
                    .userNameAttributeName(IdTokenClaimNames.SUB)
                    .build());
        }
        if (facebookClientId != null && !facebookClientId.isBlank()) {
            registrations.add(ClientRegistration.withRegistrationId("facebook")
                    .clientId(facebookClientId)
                    .clientSecret(facebookClientSecret)
                    .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
                    .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                    .scope("email", "public_profile")
                    .authorizationUri("https://www.facebook.com/v20.0/dialog/oauth")
                    .tokenUri("https://graph.facebook.com/v20.0/oauth/access_token")
                    .userInfoUri("https://graph.facebook.com/me?fields=id,name,email")
                    .userNameAttributeName("id")
                    .build());
        }
        if (registrations.isEmpty()) {
            return new ClientRegistrationRepository() {
                @Override
                public ClientRegistration findByRegistrationId(String registrationId) {
                    return null;
                }
            };
        }
        return new InMemoryClientRegistrationRepository(registrations.toArray(new ClientRegistration[0]));
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                             AuthService authService,
                                             @Value("${app.ui-social-callback:http://localhost:9080/auth/social/callback}") String callbackUrl)
            throws Exception {
        http.csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/auth/**", "/oauth2/**", "/login/**", "/actuator/**").permitAll()
                        .anyRequest().permitAll())
                .oauth2Login(oauth -> oauth.successHandler((request, response, authentication) ->
                        socialLoginSuccess(authService, callbackUrl, request, response, authentication)));
        return http.build();
    }

    private void socialLoginSuccess(AuthService authService,
                                    String callbackUrl,
                                    HttpServletRequest request,
                                    HttpServletResponse response,
                                    Authentication authentication) throws IOException {
        OAuth2User principal = (OAuth2User) authentication.getPrincipal();
        String registrationId = authentication.getAuthorities().stream()
                .filter(authority -> authority.getAuthority().startsWith("OAUTH2_"))
                .map(authority -> authority.getAuthority().substring("OAUTH2_".length()).toLowerCase())
                .findFirst()
                .orElse(principal.getAttributes().containsKey("sub") ? "google" : "facebook");
        String providerId = String.valueOf(principal.getAttributes().getOrDefault(
                "sub", principal.getAttributes().getOrDefault("id", "")));
        String email = String.valueOf(principal.getAttributes().getOrDefault("email", ""));
        String name = String.valueOf(principal.getAttributes().getOrDefault(
                "name", principal.getAttributes().getOrDefault("first_name", "Social User")));
        if (email.isBlank()) {
            response.sendRedirect(callbackUrl + "?error=email_not_shared");
            return;
        }
        var result = authService.socialLogin(registrationId, providerId, email, name);
        String separator = callbackUrl.contains("?") ? "&" : "?";
        response.sendRedirect(callbackUrl + separator + "token=" + result.getSecond()
                + "&userId=" + result.getFirst().getId());
    }
}
