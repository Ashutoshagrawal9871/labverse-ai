package com.labverse.api.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.labverse.api.user.AppUser;
import com.labverse.api.user.AppUserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OAuthUserProvisionerTest {
    @Mock
    private AppUserRepository users;

    @Test
    void existingProfileNameIsNotOverwrittenByProviderName() {
        AppUser existing = new AppUser("person@example.com", null, "Chosen profile name");
        when(users.findByEmail("person@example.com")).thenReturn(Optional.of(existing));

        new OAuthUserProvisioner(users).provision("Person@Example.com", "Provider name");

        verify(users).save(existing);
        assertEquals("Chosen profile name", existing.getDisplayName());
    }
}
