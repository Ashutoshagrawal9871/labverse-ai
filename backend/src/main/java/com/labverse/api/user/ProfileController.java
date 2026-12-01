package com.labverse.api.user;

import jakarta.validation.Valid;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/me")
public class ProfileController {
    private final AppUserRepository users;

    public ProfileController(AppUserRepository users) {
        this.users = users;
    }

    @GetMapping
    public ProfileDto.Response profile(Authentication authentication) {
        return ProfileDto.Response.from(findUser(authentication));
    }

    @PutMapping
    public ProfileDto.Response update(
            Authentication authentication,
            @Valid @RequestBody ProfileDto.Update update) {
        AppUser user = findUser(authentication);
        user.setDisplayName(update.displayName().trim());
        user.setBio(update.bio() == null ? "" : update.bio().trim());
        return ProfileDto.Response.from(users.save(user));
    }

    private AppUser findUser(Authentication authentication) {
        Object principal = authentication.getPrincipal();
        String email = null;
        if (principal instanceof UserDetails details) {
            email = details.getUsername();
        } else if (principal instanceof OidcUser oidcUser) {
            email = oidcUser.getEmail();
        } else if (principal instanceof OAuth2User oauthUser) {
            email = (String) oauthUser.getAttributes().get("email");
        }
        if (email == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account identity is unavailable.");
        }
        return users.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable."));
    }
}
