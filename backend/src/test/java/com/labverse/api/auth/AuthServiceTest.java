package com.labverse.api.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.labverse.api.user.AppUser;
import com.labverse.api.user.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock
    private AppUserRepository users;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder(12);

    @Test
    void registrationNormalizesEmailAndStoresOnlyPasswordHash() {
        when(users.existsByEmail("person@example.com")).thenReturn(false);
        ArgumentCaptor<AppUser> savedUser = ArgumentCaptor.forClass(AppUser.class);

        new AuthService(users, passwordEncoder).register(
                new AuthDtos.Registration(" Person@Example.com ", " Researcher ", "a-long-password"));

        verify(users).save(savedUser.capture());
        assertEquals("person@example.com", savedUser.getValue().getEmail());
        assertEquals("Researcher", savedUser.getValue().getDisplayName());
        assertNotEquals("a-long-password", savedUser.getValue().getPasswordHash());
        assertTrue(passwordEncoder.matches("a-long-password", savedUser.getValue().getPasswordHash()));
    }

    @Test
    void registrationRejectsAnExistingEmail() {
        when(users.existsByEmail("person@example.com")).thenReturn(true);

        assertThrows(AuthService.EmailAlreadyRegisteredException.class,
                () -> new AuthService(users, passwordEncoder).register(new AuthDtos.Registration(
                        "person@example.com", "Researcher", "a-long-password")));
    }

    @Test
    void registrationRejectsPasswordsBeyondBcryptByteLimit() {
        assertThrows(AuthService.PasswordTooLongException.class,
                () -> new AuthService(users, passwordEncoder).register(
                        new AuthDtos.Registration("person@example.com", "Researcher", "x".repeat(73))));

        verify(users, never()).save(any());
    }
}
