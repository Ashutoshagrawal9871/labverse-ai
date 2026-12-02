package com.labverse.api.research;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class CollaborationController {
    private final CollaborationService collaboration;

    public CollaborationController(CollaborationService collaboration) {
        this.collaboration = collaboration;
    }

    @GetMapping("/projects/{projectId}/collaborators")
    public List<CollaborationDtos.Member> members(Authentication authentication, @PathVariable UUID projectId) {
        return collaboration.members(authentication, projectId);
    }

    @GetMapping("/projects/{projectId}/collaboration/invitations")
    public List<CollaborationDtos.Invitation> outgoing(
            Authentication authentication, @PathVariable UUID projectId) {
        return collaboration.outgoing(authentication, projectId);
    }

    @PostMapping("/projects/{projectId}/collaboration/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public CollaborationDtos.Invitation invite(
            Authentication authentication,
            @PathVariable UUID projectId,
            @Valid @RequestBody CollaborationDtos.InviteRequest request) {
        return collaboration.invite(authentication, projectId, request);
    }

    @DeleteMapping("/projects/{projectId}/collaboration/invitations/{invitationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID invitationId) {
        collaboration.revoke(authentication, projectId, invitationId);
    }

    @PatchMapping("/projects/{projectId}/collaborators/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeRole(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID userId,
            @Valid @RequestBody CollaborationDtos.RoleRequest request) {
        collaboration.changeRole(authentication, projectId, userId, request);
    }

    @DeleteMapping("/projects/{projectId}/collaborators/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID userId) {
        collaboration.removeMember(authentication, projectId, userId);
    }

    @GetMapping("/collaboration/invitations")
    public List<CollaborationDtos.Invitation> incoming(Authentication authentication) {
        return collaboration.incoming(authentication);
    }

    @PostMapping("/collaboration/invitations/{invitationId}/accept")
    public CollaborationDtos.Invitation accept(
            Authentication authentication, @PathVariable UUID invitationId) {
        return collaboration.accept(authentication, invitationId);
    }

    @PostMapping("/collaboration/invitations/{invitationId}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decline(Authentication authentication, @PathVariable UUID invitationId) {
        collaboration.decline(authentication, invitationId);
    }

    @GetMapping("/projects/{projectId}/comments")
    public List<CollaborationDtos.Comment> comments(
            Authentication authentication, @PathVariable UUID projectId) {
        return collaboration.comments(authentication, projectId);
    }

    @PostMapping("/projects/{projectId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CollaborationDtos.Comment addComment(
            Authentication authentication,
            @PathVariable UUID projectId,
            @Valid @RequestBody CollaborationDtos.CommentRequest request) {
        return collaboration.addComment(authentication, projectId, request);
    }

    @PutMapping("/projects/{projectId}/comments/{commentId}")
    public CollaborationDtos.Comment editComment(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID commentId,
            @Valid @RequestBody CollaborationDtos.CommentRequest request) {
        return collaboration.editComment(authentication, projectId, commentId, request);
    }

    @DeleteMapping("/projects/{projectId}/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID commentId) {
        collaboration.deleteComment(authentication, projectId, commentId);
    }
}
