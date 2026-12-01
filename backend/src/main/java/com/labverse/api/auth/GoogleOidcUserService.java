package com.labverse.api.auth;

import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

@Service
public class GoogleOidcUserService extends OidcUserService {
    private final OAuthUserProvisioner provisioner;

    public GoogleOidcUserService(OAuthUserProvisioner provisioner) {
        this.provisioner = provisioner;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request) throws OAuth2AuthenticationException {
        OidcUser user = super.loadUser(request);
        if (!Boolean.TRUE.equals(user.getClaimAsBoolean("email_verified"))) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("invalid_user_info"),
                    "Google must provide a verified email address.");
        }
        try {
            provisioner.provision(user.getEmail(), user.getFullName());
        } catch (IllegalArgumentException exception) {
            throw new OAuth2AuthenticationException(new OAuth2Error("invalid_user_info"), exception.getMessage());
        }
        return user;
    }
}
