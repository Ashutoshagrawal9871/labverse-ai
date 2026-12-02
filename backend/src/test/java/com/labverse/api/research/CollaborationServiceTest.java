package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.labverse.api.user.AppUser;
import com.labverse.api.user.AppUserRepository;
import com.labverse.api.user.AuthenticatedUserService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

class CollaborationServiceTest {
    private final ResearchProjectService projects = mock(ResearchProjectService.class);
    private final ResearchProjectRepository projectRepository = mock(ResearchProjectRepository.class);
    private final ProjectCollaboratorRepository collaborators = mock(ProjectCollaboratorRepository.class);
    private final CollaborationInvitationRepository invitations = mock(CollaborationInvitationRepository.class);
    private final ProjectCommentRepository comments = mock(ProjectCommentRepository.class);
    private final AppUserRepository users = mock(AppUserRepository.class);
    private final AuthenticatedUserService authenticatedUsers = mock(AuthenticatedUserService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final CollaborationService service = new CollaborationService(
            projects, projectRepository, collaborators, invitations, comments, users, authenticatedUsers, events);
    private final Authentication authentication = mock(Authentication.class);

    @Test
    void ownerCanInviteAnExistingAccountAndPublishTheChangeAfterCommit() {
        UUID projectId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID inviteeId = UUID.randomUUID();
        ResearchProject project = mock(ResearchProject.class);
        AppUser owner = mock(AppUser.class);
        AppUser invitee = mock(AppUser.class);
        when(projects.requireManager(authentication, projectId)).thenReturn(project);
        when(projects.role(authentication, project)).thenReturn(ProjectRole.OWNER);
        when(project.getId()).thenReturn(projectId);
        when(project.getTitle()).thenReturn("Field study");
        when(project.getOwnerId()).thenReturn(ownerId);
        when(users.findByEmail("invitee@example.com")).thenReturn(Optional.of(invitee));
        when(invitee.getId()).thenReturn(inviteeId);
        when(invitee.getEmail()).thenReturn("invitee@example.com");
        when(invitee.getDisplayName()).thenReturn("Invitee");
        when(owner.getId()).thenReturn(ownerId);
        when(owner.getDisplayName()).thenReturn("Owner");
        when(authenticatedUsers.requireUser(authentication)).thenReturn(owner);
        when(invitations.save(any(CollaborationInvitation.class))).thenAnswer(invocation -> {
            CollaborationInvitation invitation = invocation.getArgument(0);
            invitation.onCreate();
            return invitation;
        });

        CollaborationDtos.Invitation result = service.invite(
                authentication,
                projectId,
                new CollaborationDtos.InviteRequest(" Invitee@Example.com ", ProjectRole.REVIEWER));

        assertEquals(projectId, result.projectId());
        assertEquals("Field study", result.projectTitle());
        assertEquals("invitee@example.com", result.inviteeEmail());
        assertEquals(ProjectRole.REVIEWER, result.role());
        assertEquals(CollaborationInvitation.Status.PENDING, result.status());
        verify(events).publishEvent(any(ProjectRealtimeEvent.class));
    }

    @Test
    void nonOwnerCannotGrantAdminRole() {
        UUID projectId = UUID.randomUUID();
        ResearchProject project = mock(ResearchProject.class);
        when(projects.requireManager(authentication, projectId)).thenReturn(project);
        when(projects.role(authentication, project)).thenReturn(ProjectRole.ADMIN);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.invite(
                        authentication,
                        projectId,
                        new CollaborationDtos.InviteRequest("person@example.com", ProjectRole.ADMIN)));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void invitedUserMustAcceptBeforeBecomingACollaborator() {
        UUID projectId = UUID.randomUUID();
        UUID invitationId = UUID.randomUUID();
        UUID inviterId = UUID.randomUUID();
        UUID inviteeId = UUID.randomUUID();
        ResearchProject project = mock(ResearchProject.class);
        AppUser inviter = mock(AppUser.class);
        AppUser invitee = mock(AppUser.class);
        CollaborationInvitation invitation =
                new CollaborationInvitation(projectId, inviteeId, inviterId, ProjectRole.REVIEWER);
        invitation.onCreate();
        when(authenticatedUsers.requireUser(authentication)).thenReturn(invitee);
        when(invitee.getId()).thenReturn(inviteeId);
        when(invitee.getEmail()).thenReturn("invitee@example.com");
        when(invitee.getDisplayName()).thenReturn("Invitee");
        when(invitations.findById(invitationId)).thenReturn(Optional.of(invitation));
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(project.getStatus()).thenReturn(ResearchProject.ProjectStatus.ACTIVE);
        when(project.getTitle()).thenReturn("Field study");
        when(collaborators.existsByProjectIdAndUserId(projectId, inviteeId)).thenReturn(false);
        when(users.findById(inviterId)).thenReturn(Optional.of(inviter));
        when(inviter.getDisplayName()).thenReturn("Owner");

        CollaborationDtos.Invitation result = service.accept(authentication, invitationId);

        assertEquals(CollaborationInvitation.Status.ACCEPTED, result.status());
        assertEquals(ProjectRole.REVIEWER, result.role());
        verify(collaborators).save(any(ProjectCollaborator.class));
        verify(invitations).save(invitation);
        verify(events).publishEvent(any(ProjectRealtimeEvent.class));
    }

    @Test
    void commentCreationPublishesOnlyAfterTheProjectCommentIsSaved() {
        UUID projectId = UUID.randomUUID();
        UUID authorId = UUID.randomUUID();
        ResearchProject project = mock(ResearchProject.class);
        AppUser author = mock(AppUser.class);
        when(projects.requireCommenter(authentication, projectId)).thenReturn(project);
        when(project.getId()).thenReturn(projectId);
        when(authenticatedUsers.requireUser(authentication)).thenReturn(author);
        when(author.getId()).thenReturn(authorId);
        when(author.getDisplayName()).thenReturn("Researcher");
        when(users.findById(authorId)).thenReturn(Optional.of(author));
        when(comments.save(any(ProjectComment.class))).thenAnswer(invocation -> {
            ProjectComment comment = invocation.getArgument(0);
            comment.onCreate();
            return comment;
        });

        CollaborationDtos.Comment result = service.addComment(
                authentication, projectId, new CollaborationDtos.CommentRequest(" Looks promising. "));

        assertEquals("Looks promising.", result.body());
        assertEquals("Researcher", result.authorName());
        verify(events).publishEvent(any(ProjectRealtimeEvent.class));
    }
}
