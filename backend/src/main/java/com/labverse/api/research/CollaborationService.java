package com.labverse.api.research;

import com.labverse.api.user.AppUser;
import com.labverse.api.user.AppUserRepository;
import com.labverse.api.user.AuthenticatedUserService;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CollaborationService {
    private final ResearchProjectService projects;
    private final ResearchProjectRepository projectRepository;
    private final ProjectCollaboratorRepository collaborators;
    private final CollaborationInvitationRepository invitations;
    private final ProjectCommentRepository comments;
    private final AppUserRepository users;
    private final AuthenticatedUserService authenticatedUsers;
    private final ApplicationEventPublisher eventPublisher;

    public CollaborationService(
            ResearchProjectService projects,
            ResearchProjectRepository projectRepository,
            ProjectCollaboratorRepository collaborators,
            CollaborationInvitationRepository invitations,
            ProjectCommentRepository comments,
            AppUserRepository users,
            AuthenticatedUserService authenticatedUsers,
            ApplicationEventPublisher eventPublisher) {
        this.projects = projects;
        this.projectRepository = projectRepository;
        this.collaborators = collaborators;
        this.invitations = invitations;
        this.comments = comments;
        this.users = users;
        this.authenticatedUsers = authenticatedUsers;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public List<CollaborationDtos.Member> members(Authentication authentication, UUID projectId) {
        ResearchProject project = projects.requireOwned(authentication, projectId);
        AppUser owner = users.findById(project.getOwnerId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project owner not found."));
        List<CollaborationDtos.Member> result = new ArrayList<>();
        result.add(new CollaborationDtos.Member(
                owner.getId(), owner.getEmail(), owner.getDisplayName(), ProjectRole.OWNER, project.getCreatedAt()));
        for (ProjectCollaborator collaborator : collaborators.findAllByProjectIdOrderByCreatedAtAsc(projectId)) {
            users.findById(collaborator.getUserId()).ifPresent(user -> result.add(new CollaborationDtos.Member(
                    user.getId(),
                    user.getEmail(),
                    user.getDisplayName(),
                    collaborator.getRole(),
                    collaborator.getCreatedAt())));
        }
        return List.copyOf(result);
    }

    @Transactional
    public CollaborationDtos.Invitation invite(
            Authentication authentication,
            UUID projectId,
            CollaborationDtos.InviteRequest request) {
        ResearchProject project = projects.requireManager(authentication, projectId);
        if (request == null || request.role() == ProjectRole.OWNER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a collaborator role.");
        }
        ProjectRole inviterRole = projects.role(authentication, project);
        if (request.role() == ProjectRole.ADMIN && inviterRole != ProjectRole.OWNER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the project owner can invite an admin.");
        }
        AppUser invitee = users.findByEmail(request.email().trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No LabVerse account exists for that email address."));
        if (invitee.getId().equals(project.getOwnerId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The project owner is already a member.");
        }
        if (collaborators.existsByProjectIdAndUserId(projectId, invitee.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That user is already a collaborator.");
        }
        if (invitations.existsByProjectIdAndInviteeIdAndStatus(
                projectId, invitee.getId(), CollaborationInvitation.Status.PENDING)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A pending invitation already exists.");
        }
        AppUser inviter = authenticatedUsers.requireUser(authentication);
        CollaborationInvitation saved = invitations.save(new CollaborationInvitation(
                projectId, invitee.getId(), inviter.getId(), request.role()));
        CollaborationDtos.Invitation response = invitationResponse(saved, project.getTitle(), invitee, inviter);
        publish(projectId, "collaboration.invitation.created", response);
        return response;
    }

    @Transactional(readOnly = true)
    public List<CollaborationDtos.Invitation> incoming(Authentication authentication) {
        UUID userId = authenticatedUsers.requireUser(authentication).getId();
        return invitations.findAllByInviteeIdAndStatusOrderByCreatedAtDesc(
                        userId, CollaborationInvitation.Status.PENDING).stream()
                .map(this::invitationResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CollaborationDtos.Invitation> outgoing(
            Authentication authentication, UUID projectId) {
        projects.requireManager(authentication, projectId);
        return invitations.findAllByProjectIdAndStatusOrderByCreatedAtDesc(
                        projectId, CollaborationInvitation.Status.PENDING).stream()
                .map(this::invitationResponse)
                .toList();
    }

    @Transactional
    public CollaborationDtos.Invitation accept(Authentication authentication, UUID invitationId) {
        AppUser user = authenticatedUsers.requireUser(authentication);
        CollaborationInvitation invitation = requirePendingInvitation(invitationId, user.getId());
        ResearchProject project = projectRepository.findById(invitation.getProjectId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
        if (project.getStatus() != ResearchProject.ProjectStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived projects cannot add collaborators.");
        }
        if (collaborators.existsByProjectIdAndUserId(project.getId(), user.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You are already a project collaborator.");
        }
        AppUser inviter = users.findById(invitation.getInvitedBy())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inviter not found."));
        collaborators.save(new ProjectCollaborator(
                project.getId(), user.getId(), invitation.getRole(), invitation.getInvitedBy()));
        invitation.accept();
        invitations.save(invitation);
        CollaborationDtos.Invitation response = invitationResponse(invitation, project.getTitle(), user, inviter);
        publish(project.getId(), "collaboration.member.joined", response);
        return response;
    }

    @Transactional
    public void decline(Authentication authentication, UUID invitationId) {
        UUID userId = authenticatedUsers.requireUser(authentication).getId();
        CollaborationInvitation invitation = requirePendingInvitation(invitationId, userId);
        invitation.decline();
        invitations.save(invitation);
    }

    @Transactional
    public void revoke(Authentication authentication, UUID projectId, UUID invitationId) {
        projects.requireManager(authentication, projectId);
        CollaborationInvitation invitation = invitations.findByIdAndProjectId(invitationId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found."));
        if (invitation.getStatus() != CollaborationInvitation.Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This invitation is no longer pending.");
        }
        invitation.revoke();
        invitations.save(invitation);
        publish(projectId, "collaboration.invitation.revoked", Map.of("invitationId", invitationId));
    }

    @Transactional
    public void changeRole(
            Authentication authentication, UUID projectId, UUID userId, CollaborationDtos.RoleRequest request) {
        ResearchProject project = projects.requireManager(authentication, projectId);
        ProjectRole actorRole = projects.role(authentication, project);
        if (request == null || request.role() == ProjectRole.OWNER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a collaborator role.");
        }
        if (request.role() == ProjectRole.ADMIN && actorRole != ProjectRole.OWNER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the project owner can grant admin access.");
        }
        ProjectCollaborator collaborator = collaborators.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Collaborator not found."));
        if (collaborator.getRole() == ProjectRole.ADMIN && actorRole != ProjectRole.OWNER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the project owner can change an admin role.");
        }
        collaborator.changeRole(request.role());
        collaborators.save(collaborator);
        publish(projectId, "collaboration.member.role_changed", Map.of("userId", userId, "role", request.role()));
    }

    @Transactional
    public void removeMember(Authentication authentication, UUID projectId, UUID userId) {
        ResearchProject project = projects.requireManager(authentication, projectId);
        ProjectRole actorRole = projects.role(authentication, project);
        if (project.getOwnerId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The project owner cannot be removed.");
        }
        ProjectCollaborator collaborator = collaborators.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Collaborator not found."));
        if (collaborator.getRole() == ProjectRole.ADMIN && actorRole != ProjectRole.OWNER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the project owner can remove an admin.");
        }
        collaborators.deleteByProjectIdAndUserId(projectId, userId);
        publish(projectId, "collaboration.member.removed", Map.of("userId", userId));
    }

    @Transactional(readOnly = true)
    public List<CollaborationDtos.Comment> comments(Authentication authentication, UUID projectId) {
        projects.requireOwned(authentication, projectId);
        return comments.findAllByProjectIdOrderByCreatedAtAsc(projectId).stream()
                .map(this::commentResponse)
                .toList();
    }

    @Transactional
    public CollaborationDtos.Comment addComment(
            Authentication authentication, UUID projectId, CollaborationDtos.CommentRequest request) {
        ResearchProject project = projects.requireCommenter(authentication, projectId);
        if (request == null || request.body() == null || request.body().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Comment text is required.");
        }
        AppUser author = authenticatedUsers.requireUser(authentication);
        ProjectComment saved = comments.save(new ProjectComment(project.getId(), author.getId(), request.body().trim()));
        CollaborationDtos.Comment response = commentResponse(saved);
        publish(projectId, "comment.created", response);
        return response;
    }

    @Transactional
    public CollaborationDtos.Comment editComment(
            Authentication authentication,
            UUID projectId,
            UUID commentId,
            CollaborationDtos.CommentRequest request) {
        ResearchProject project = projects.requireCommenter(authentication, projectId);
        if (request == null || request.body() == null || request.body().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Comment text is required.");
        }
        ProjectComment comment = comments.findByIdAndProjectId(commentId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found."));
        UUID userId = authenticatedUsers.requireUser(authentication).getId();
        if (!comment.getAuthorId().equals(userId)) {
            projects.requireManager(authentication, projectId);
        }
        comment.edit(request.body().trim());
        CollaborationDtos.Comment response = commentResponse(comments.save(comment));
        publish(projectId, "comment.updated", response);
        return response;
    }

    @Transactional
    public void deleteComment(Authentication authentication, UUID projectId, UUID commentId) {
        ResearchProject project = projects.requireOwned(authentication, projectId);
        ProjectComment comment = comments.findByIdAndProjectId(commentId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found."));
        UUID userId = authenticatedUsers.requireUser(authentication).getId();
        if (!comment.getAuthorId().equals(userId) && !project.getOwnerId().equals(userId)) {
            projects.requireManager(authentication, projectId);
        }
        comments.delete(comment);
        publish(projectId, "comment.deleted", Map.of("commentId", commentId));
    }

    private CollaborationInvitation requirePendingInvitation(UUID invitationId, UUID userId) {
        CollaborationInvitation invitation = invitations.findById(invitationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found."));
        if (!invitation.getInviteeId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found.");
        }
        if (invitation.getStatus() != CollaborationInvitation.Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This invitation is no longer pending.");
        }
        return invitation;
    }

    private CollaborationDtos.Invitation invitationResponse(CollaborationInvitation invitation) {
        ResearchProject project = projectRepository.findById(invitation.getProjectId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
        AppUser invitee = users.findById(invitation.getInviteeId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitee not found."));
        AppUser inviter = users.findById(invitation.getInvitedBy())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inviter not found."));
        return invitationResponse(invitation, project.getTitle(), invitee, inviter);
    }

    private CollaborationDtos.Invitation invitationResponse(
            CollaborationInvitation invitation, String projectTitle, AppUser invitee, AppUser inviter) {
        return new CollaborationDtos.Invitation(
                invitation.getId(),
                invitation.getProjectId(),
                projectTitle,
                invitee.getEmail(),
                inviter.getDisplayName(),
                invitation.getRole(),
                invitation.getStatus(),
                invitation.getCreatedAt());
    }

    private CollaborationDtos.Comment commentResponse(ProjectComment comment) {
        AppUser author = users.findById(comment.getAuthorId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment author not found."));
        return new CollaborationDtos.Comment(
                comment.getId(),
                comment.getProjectId(),
                comment.getAuthorId(),
                author.getDisplayName(),
                comment.getBody(),
                comment.getCreatedAt(),
                comment.getUpdatedAt());
    }

    private void publish(UUID projectId, String type, Object data) {
        eventPublisher.publishEvent(new ProjectRealtimeEvent(projectId, type, data));
    }
}
