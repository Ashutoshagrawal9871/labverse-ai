package com.labverse.api.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;

@Configuration
public class OAuthClientConfiguration {
    @Bean
    @Conditional(OAuthConfigured.class)
    ClientRegistrationRepository clientRegistrationRepository(Environment environment) {
        String redirectBase = environment.getProperty("app.oauth-redirect-base-url", "http://localhost:8080");
        List<ClientRegistration> registrations = new ArrayList<>();

        String googleId = environment.getProperty("app.oauth.google.client-id", "");
        String googleSecret = environment.getProperty("app.oauth.google.client-secret", "");
        if (!googleId.isBlank() && !googleSecret.isBlank()) {
            registrations.add(ClientRegistration.withRegistrationId("google")
                    .clientId(googleId)
                    .clientSecret(googleSecret)
                    .clientName("Google")
                    .clientAuthenticationMethod(org.springframework.security.oauth2.core.ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                    .authorizationGrantType(org.springframework.security.oauth2.core.AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri(redirectBase + "/login/oauth2/code/{registrationId}")
                    .scope("openid", "profile", "email")
                    .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                    .tokenUri("https://oauth2.googleapis.com/token")
                    .userInfoUri("https://www.googleapis.com/oauth2/v3/userinfo")
                    .userNameAttributeName("sub")
                    .jwkSetUri("https://www.googleapis.com/oauth2/v3/certs")
                    .issuerUri("https://accounts.google.com")
                    .build());
        }

        String githubId = environment.getProperty("app.oauth.github.client-id", "");
        String githubSecret = environment.getProperty("app.oauth.github.client-secret", "");
        if (!githubId.isBlank() && !githubSecret.isBlank()) {
            registrations.add(ClientRegistration.withRegistrationId("github")
                    .clientId(githubId)
                    .clientSecret(githubSecret)
                    .clientName("GitHub")
                    .clientAuthenticationMethod(org.springframework.security.oauth2.core.ClientAuthenticationMethod.CLIENT_SECRET_POST)
                    .authorizationGrantType(org.springframework.security.oauth2.core.AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri(redirectBase + "/login/oauth2/code/{registrationId}")
                    .scope("read:user", "user:email")
                    .authorizationUri("https://github.com/login/oauth/authorize")
                    .tokenUri("https://github.com/login/oauth/access_token")
                    .userInfoUri("https://api.github.com/user")
                    .userNameAttributeName("id")
                    .build());
        }
        return new InMemoryClientRegistrationRepository(registrations);
    }

    static class OAuthConfigured implements Condition {
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            var environment = context.getEnvironment();
            return configured(environment.getProperty("app.oauth.google.client-id"),
                    environment.getProperty("app.oauth.google.client-secret"))
                    || configured(environment.getProperty("app.oauth.github.client-id"),
                    environment.getProperty("app.oauth.github.client-secret"));
        }

        private boolean configured(String clientId, String clientSecret) {
            return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
        }
    }
}
