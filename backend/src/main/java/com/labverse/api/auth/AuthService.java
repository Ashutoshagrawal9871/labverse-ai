package com.labverse.api.auth;

import com.labverse.api.user.AppUser;
import com.labverse.api.user.AppUserRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;

    public AuthService(AppUserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void register(AuthDtos.Registration request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new PasswordTooLongException();
        }
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }
        users.save(new AppUser(
                email,
                passwordEncoder.encode(request.password()),
                request.displayName().trim()));
    }

    public static class EmailAlreadyRegisteredException extends RuntimeException {
        public EmailAlreadyRegisteredException() {
            super("An account with this email already exists.");
        }
    }

    public static class PasswordTooLongException extends RuntimeException {
        public PasswordTooLongException() {
            super("Password must be no more than 72 bytes.");
        }
    }
}
