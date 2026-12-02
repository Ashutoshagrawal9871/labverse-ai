package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.labverse.api.user.AppUser;
import com.labverse.api.user.AuthenticatedUserService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

class ResearchProjectServiceTest {
    private final AuthenticatedUserService authenticatedUsers = mock(AuthenticatedUserService.class);
    private final ResearchProjectRepository projects = mock(ResearchProjectRepository.class);
    private final ResearchProjectService service = new ResearchProjectService(authenticatedUsers, projects);
    private final Authentication authentication = mock(Authentication.class);
    private final UUID ownerId = UUID.randomUUID();

    @Test
    void listingProjectsIsScopedToTheAuthenticatedOwner() {
        AppUser owner = mock(AppUser.class);
        when(owner.getId()).thenReturn(ownerId);
        when(authenticatedUsers.requireUser(authentication)).thenReturn(owner);
        when(projects.findAllByOwnerIdOrderByUpdatedAtDesc(ownerId)).thenReturn(java.util.List.of());

        assertEquals(java.util.List.of(), service.list(authentication));

        verify(projects).findAllByOwnerIdOrderByUpdatedAtDesc(ownerId);
    }

    @Test
    void anotherUsersProjectIsIndistinguishableFromAMissingProject() {
        AppUser owner = mock(AppUser.class);
        UUID projectId = UUID.randomUUID();
        when(owner.getId()).thenReturn(ownerId);
        when(authenticatedUsers.requireUser(authentication)).thenReturn(owner);
        when(projects.findByIdAndOwnerId(projectId, ownerId)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.get(authentication, projectId));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(projects).findByIdAndOwnerId(projectId, ownerId);
    }

    @Test
    void archivedProjectsCannotBeEdited() {
        AppUser owner = mock(AppUser.class);
        ResearchProject archived = mock(ResearchProject.class);
        UUID projectId = UUID.randomUUID();
        when(owner.getId()).thenReturn(ownerId);
        when(authenticatedUsers.requireUser(authentication)).thenReturn(owner);
        when(projects.findByIdAndOwnerId(projectId, ownerId)).thenReturn(Optional.of(archived));
        when(archived.getStatus()).thenReturn(ResearchProject.ProjectStatus.ARCHIVED);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.update(authentication, projectId, new ProjectDtos.Update("Changed", "")));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(projects, never()).save(archived);
    }
}
