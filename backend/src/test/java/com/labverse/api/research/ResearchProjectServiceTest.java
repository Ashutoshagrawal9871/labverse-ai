package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

class ResearchProjectServiceTest {
    private final AuthenticatedUserService authenticatedUsers = mock(AuthenticatedUserService.class);
    private final ResearchProjectRepository projects = mock(ResearchProjectRepository.class);
    private final ProjectCollaboratorRepository collaborators = mock(ProjectCollaboratorRepository.class);
    private final ResearchProjectService service =
            new ResearchProjectService(authenticatedUsers, projects, collaborators);
    private final Authentication authentication = mock(Authentication.class);
    private final UUID ownerId = UUID.randomUUID();

    @Test
    void listingProjectsIsScopedToTheAuthenticatedOwner() {
        AppUser owner = mock(AppUser.class);
        when(owner.getId()).thenReturn(ownerId);
        when(authenticatedUsers.requireUser(authentication)).thenReturn(owner);
        when(projects.findAllByOwnerIdOrderByUpdatedAtDesc(ownerId)).thenReturn(java.util.List.of());
        when(collaborators.findAllByUserId(ownerId)).thenReturn(java.util.List.of());

        assertEquals(java.util.List.of(), service.list(authentication));

        verify(projects).findAllByOwnerIdOrderByUpdatedAtDesc(ownerId);
    }

    @Test
    void anotherUsersProjectIsIndistinguishableFromAMissingProject() {
        AppUser owner = mock(AppUser.class);
        UUID projectId = UUID.randomUUID();
        when(owner.getId()).thenReturn(ownerId);
        when(authenticatedUsers.requireUser(authentication)).thenReturn(owner);
        when(projects.findById(projectId)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.get(authentication, projectId));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(projects).findById(projectId);
    }

    @Test
    void archivedProjectsCannotBeEdited() {
        AppUser owner = mock(AppUser.class);
        ResearchProject archived = mock(ResearchProject.class);
        UUID projectId = UUID.randomUUID();
        when(owner.getId()).thenReturn(ownerId);
        when(authenticatedUsers.requireUser(authentication)).thenReturn(owner);
        when(projects.findById(projectId)).thenReturn(Optional.of(archived));
        when(archived.getOwnerId()).thenReturn(ownerId);
        when(archived.getStatus()).thenReturn(ResearchProject.ProjectStatus.ARCHIVED);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.update(authentication, projectId, new ProjectDtos.Update("Changed", "")));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(projects, never()).save(archived);
    }

    @Test
    void reviewerCanReadButCannotEditASharedProject() {
        UUID projectId = UUID.randomUUID();
        UUID projectOwnerId = UUID.randomUUID();
        AppUser reviewer = mock(AppUser.class);
        when(reviewer.getId()).thenReturn(ownerId);
        ResearchProject shared = new ResearchProject(projectOwnerId, "Shared", "");
        ReflectionTestUtils.setField(shared, "id", projectId);
        shared.onCreate();
        ProjectCollaborator membership =
                new ProjectCollaborator(projectId, ownerId, ProjectRole.REVIEWER, projectOwnerId);
        membership.onCreate();
        when(authenticatedUsers.requireUser(authentication)).thenReturn(reviewer);
        when(projects.findById(projectId)).thenReturn(Optional.of(shared));
        when(collaborators.existsByProjectIdAndUserId(projectId, ownerId)).thenReturn(true);
        when(collaborators.findByProjectIdAndUserId(projectId, ownerId)).thenReturn(Optional.of(membership));

        assertEquals(ProjectRole.REVIEWER, service.get(authentication, projectId).role());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> service.requireEditor(authentication, projectId));
        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void experimentRunnerCanRunModelsButCannotEditPlans() {
        UUID projectId = UUID.randomUUID();
        UUID projectOwnerId = UUID.randomUUID();
        AppUser runner = mock(AppUser.class);
        when(runner.getId()).thenReturn(ownerId);
        ResearchProject shared = new ResearchProject(projectOwnerId, "Shared", "");
        ReflectionTestUtils.setField(shared, "id", projectId);
        shared.onCreate();
        ProjectCollaborator membership =
                new ProjectCollaborator(projectId, ownerId, ProjectRole.EXPERIMENT_RUNNER, projectOwnerId);
        membership.onCreate();
        when(authenticatedUsers.requireUser(authentication)).thenReturn(runner);
        when(projects.findById(projectId)).thenReturn(Optional.of(shared));
        when(collaborators.existsByProjectIdAndUserId(projectId, ownerId)).thenReturn(true);
        when(collaborators.findByProjectIdAndUserId(projectId, ownerId)).thenReturn(Optional.of(membership));

        assertDoesNotThrow(() -> service.requireRunner(authentication, projectId));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> service.requireEditor(authentication, projectId));
        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void viewerCannotCommentOnASharedProject() {
        UUID projectId = UUID.randomUUID();
        UUID projectOwnerId = UUID.randomUUID();
        AppUser viewer = mock(AppUser.class);
        when(viewer.getId()).thenReturn(ownerId);
        ResearchProject shared = new ResearchProject(projectOwnerId, "Shared", "");
        ReflectionTestUtils.setField(shared, "id", projectId);
        shared.onCreate();
        ProjectCollaborator membership =
                new ProjectCollaborator(projectId, ownerId, ProjectRole.VIEWER, projectOwnerId);
        membership.onCreate();
        when(authenticatedUsers.requireUser(authentication)).thenReturn(viewer);
        when(projects.findById(projectId)).thenReturn(Optional.of(shared));
        when(collaborators.existsByProjectIdAndUserId(projectId, ownerId)).thenReturn(true);
        when(collaborators.findByProjectIdAndUserId(projectId, ownerId)).thenReturn(Optional.of(membership));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> service.requireCommenter(authentication, projectId));
        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }
}
