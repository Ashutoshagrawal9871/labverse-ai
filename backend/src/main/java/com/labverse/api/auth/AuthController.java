package com.labverse.api.auth;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService authService;
    private final boolean googleConfigured;
    private final boolean githubConfigured;

    public AuthController(
            AuthService authService,
            @Value("${app.oauth.google.client-id:}") String googleId,
            @Value("${app.oauth.google.client-secret:}") String googleSecret,
            @Value("${app.oauth.github.client-id:}") String githubId,
            @Value("${app.oauth.github.client-secret:}") String githubSecret) {
        this.authService = authService;
        this.googleConfigured = !googleId.isBlank() && !googleSecret.isBlank();
        this.githubConfigured = !githubId.isBlank() && !githubSecret.isBlank();
    }

    @GetMapping("/csrf")
    public AuthDtos.Csrf csrf(CsrfToken csrfToken) {
        return new AuthDtos.Csrf(csrfToken.getToken(), csrfToken.getHeaderName());
    }

    @GetMapping("/auth/providers")
    public AuthDtos.Providers providers() {
        return new AuthDtos.Providers(googleConfigured, githubConfigured);
    }

    @PostMapping("/auth/register")
    public void register(@Valid @RequestBody AuthDtos.Registration request, HttpServletResponse response) {
        authService.register(request);
        response.setStatus(HttpStatus.CREATED.value());
    }
}
