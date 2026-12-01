package com.labverse.api.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class ProfileDto {
    private ProfileDto() {
    }

    public record Response(String email, String displayName, String bio, Instant createdAt) {
        public static Response from(AppUser user) {
            return new Response(user.getEmail(), user.getDisplayName(), user.getBio(), user.getCreatedAt());
        }
    }

    public record Update(
            @NotBlank @Size(max = 80) String displayName,
            @Size(max = 280) String bio) {
    }
}
