package com.labverse.api.auth;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class GitHubOAuth2UserService extends DefaultOAuth2UserService {
    private final OAuthUserProvisioner provisioner;

    public GitHubOAuth2UserService(OAuthUserProvisioner provisioner) {
        this.provisioner = provisioner;
    }

    @Override
    public OAuth2User loadUser(OAuth2UserRequest request) throws OAuth2AuthenticationException {
        OAuth2User githubUser = super.loadUser(request);
        String email = fetchVerifiedPrimaryEmail(request);
        String name = stringAttribute(githubUser.getAttributes().get("name"));
        if (name == null || name.isBlank()) {
            name = stringAttribute(githubUser.getAttributes().get("login"));
        }
        try {
            provisioner.provision(email, name);
        } catch (IllegalArgumentException exception) {
            throw invalidIdentity(exception.getMessage());
        }
        Map<String, Object> attributes = new HashMap<>(githubUser.getAttributes());
        attributes.put("email", email);
        String nameAttributeKey = request.getClientRegistration()
                .getProviderDetails()
                .getUserInfoEndpoint()
                .getUserNameAttributeName();
        return new DefaultOAuth2User(githubUser.getAuthorities(), attributes, nameAttributeKey);
    }

    private String fetchVerifiedPrimaryEmail(OAuth2UserRequest request) {
        List<Map<String, Object>> addresses = RestClient.create()
                .get()
                .uri("https://api.github.com/user/emails")
                .headers(headers -> headers.setBearerAuth(request.getAccessToken().getTokenValue()))
                .retrieve()
                .body(new ParameterizedTypeReference<>() { });
        if (addresses == null) return null;
        return addresses.stream()
                .filter(address -> Boolean.TRUE.equals(address.get("primary")))
                .filter(address -> Boolean.TRUE.equals(address.get("verified")))
                .map(address -> stringAttribute(address.get("email")))
                .filter(email -> email != null && !email.isBlank())
                .findFirst()
                .orElseThrow(() -> invalidIdentity("GitHub must provide a verified primary email address."));
    }

    private String stringAttribute(Object value) {
        return value instanceof String text ? text : null;
    }

    private OAuth2AuthenticationException invalidIdentity(String message) {
        return new OAuth2AuthenticationException(new OAuth2Error("invalid_user_info"), message);
    }
}
