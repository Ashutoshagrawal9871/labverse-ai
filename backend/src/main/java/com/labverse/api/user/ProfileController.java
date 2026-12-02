package com.labverse.api.user;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/me")
public class ProfileController {
    private final AuthenticatedUserService authenticatedUsers;
    private final AppUserRepository users;

    public ProfileController(AuthenticatedUserService authenticatedUsers, AppUserRepository users) {
        this.authenticatedUsers = authenticatedUsers;
        this.users = users;
    }

    @GetMapping
    public ProfileDto.Response profile(Authentication authentication) {
        return ProfileDto.Response.from(authenticatedUsers.requireUser(authentication));
    }

    @PutMapping
    public ProfileDto.Response update(
            Authentication authentication,
            @Valid @RequestBody ProfileDto.Update update) {
        AppUser user = authenticatedUsers.requireUser(authentication);
        user.setDisplayName(update.displayName().trim());
        user.setBio(update.bio() == null ? "" : update.bio().trim());
        return ProfileDto.Response.from(users.save(user));
    }

}
