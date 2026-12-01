package com.labverse.api.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {
    }

    public record Registration(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 80) String displayName,
            @NotBlank @Size(min = 12, max = 128) String password) {
    }

    public record Csrf(String token, String headerName) {
    }

    public record Providers(boolean google, boolean github) {
    }
}
