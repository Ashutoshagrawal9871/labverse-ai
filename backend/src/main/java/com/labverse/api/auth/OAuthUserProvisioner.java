package com.labverse.api.auth;

import com.labverse.api.user.AppUser;
import com.labverse.api.user.AppUserRepository;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OAuthUserProvisioner {
    private final AppUserRepository users;

    public OAuthUserProvisioner(AppUserRepository users) {
        this.users = users;
    }

    @Transactional
    public void provision(String emailClaim, String nameClaim) {
        if (emailClaim == null || emailClaim.isBlank()) {
            throw new IllegalArgumentException("The identity provider did not return an email address.");
        }
        String email = emailClaim.trim().toLowerCase(Locale.ROOT);
        String name = nameClaim == null || nameClaim.isBlank()
                ? email.substring(0, email.indexOf('@'))
                : nameClaim.trim();
        AppUser user = users.findByEmail(email).orElseGet(() -> new AppUser(email, null, name));
        users.save(user);
    }
}
