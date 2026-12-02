package com.labverse.api.research;

import com.labverse.api.user.AuthenticatedUserService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ResearchProjectService {
    private final AuthenticatedUserService authenticatedUsers;
    private final ResearchProjectRepository projects;
    private final ProjectCollaboratorRepository collaborators;

    public ResearchProjectService(
            AuthenticatedUserService authenticatedUsers,
            ResearchProjectRepository projects,
            ProjectCollaboratorRepository collaborators) {
        this.authenticatedUsers = authenticatedUsers;
        this.projects = projects;
        this.collaborators = collaborators;
    }

    @Transactional(readOnly = true)
    public List<ProjectDtos.Response> list(Authentication authentication) {
        UUID userId = authenticatedUsers.requireUser(authentication).getId();
        List<ResearchProject> owned = projects.findAllByOwnerIdOrderByUpdatedAtDesc(userId);
        List<UUID> sharedIds = collaborators.findAllByUserId(userId).stream()
                .map(ProjectCollaborator::getProjectId)
                .filter(id -> owned.stream().noneMatch(project -> project.getId().equals(id)))
                .toList();
        List<ResearchProject> accessible = new java.util.ArrayList<>(owned);
        if (!sharedIds.isEmpty()) {
            accessible.addAll(projects.findAllByIdInOrderByUpdatedAtDesc(sharedIds));
        }
        return accessible.stream()
                .sorted(java.util.Comparator.comparing(ResearchProject::getUpdatedAt).reversed())
                .map(project -> ProjectDtos.Response.from(project, roleFor(userId, project)))
                .toList();
    }

    @Transactional
    public ProjectDtos.Response create(Authentication authentication, ProjectDtos.Create request) {
        UUID ownerId = authenticatedUsers.requireUser(authentication).getId();
        ResearchProject project = projects.save(new ResearchProject(
                ownerId,
                request.title().trim(),
                normalize(request.description())));
        return ProjectDtos.Response.from(project, ProjectRole.OWNER);
    }

    @Transactional(readOnly = true)
    public ProjectDtos.Response get(Authentication authentication, UUID projectId) {
        ResearchProject project = requireOwned(authentication, projectId);
        return ProjectDtos.Response.from(project, role(authentication, project));
    }

    @Transactional
    public ProjectDtos.Response update(
            Authentication authentication,
            UUID projectId,
            ProjectDtos.Update request) {
        ResearchProject project = requireEditor(authentication, projectId);
        project.update(request.title().trim(), normalize(request.description()));
        return ProjectDtos.Response.from(projects.save(project), role(authentication, project));
    }

    @Transactional
    public ProjectDtos.Response archive(Authentication authentication, UUID projectId) {
        ResearchProject project = requireManager(authentication, projectId);
        project.archive();
        return ProjectDtos.Response.from(projects.save(project), role(authentication, project));
    }

    ResearchProject requireOwned(Authentication authentication, UUID projectId) {
        UUID userId = authenticatedUsers.requireUser(authentication).getId();
        ResearchProject project = projects.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
        if (!project.getOwnerId().equals(userId)
                && !collaborators.existsByProjectIdAndUserId(projectId, userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found.");
        }
        return project;
    }

    ResearchProject requireActive(Authentication authentication, UUID projectId) {
        ResearchProject project = requireRole(authentication, projectId, ProjectRole.EDITOR, ProjectRole.ADMIN,
                ProjectRole.OWNER, ProjectRole.EXPERIMENT_RUNNER);
        if (project.getStatus() != ResearchProject.ProjectStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived projects are read-only.");
        }
        return project;
    }

    ResearchProject requireEditor(Authentication authentication, UUID projectId) {
        return requireRole(authentication, projectId, ProjectRole.EDITOR, ProjectRole.ADMIN, ProjectRole.OWNER);
    }

    ResearchProject requireRunner(Authentication authentication, UUID projectId) {
        return requireRole(authentication, projectId, ProjectRole.EXPERIMENT_RUNNER, ProjectRole.EDITOR,
                ProjectRole.ADMIN, ProjectRole.OWNER);
    }

    ResearchProject requireManager(Authentication authentication, UUID projectId) {
        return requireRole(authentication, projectId, ProjectRole.ADMIN, ProjectRole.OWNER);
    }

    ResearchProject requireCommenter(Authentication authentication, UUID projectId) {
        ResearchProject project = requireOwned(authentication, projectId);
        if (project.getStatus() != ResearchProject.ProjectStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived projects are read-only.");
        }
        if (role(authentication, project) == ProjectRole.VIEWER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Viewer access does not allow comments.");
        }
        return project;
    }

    ProjectRole role(Authentication authentication, ResearchProject project) {
        UUID userId = authenticatedUsers.requireUser(authentication).getId();
        return roleFor(userId, project);
    }

    private ResearchProject requireRole(
            Authentication authentication, UUID projectId, ProjectRole... allowedRoles) {
        ResearchProject project = requireOwned(authentication, projectId);
        ProjectRole role = role(authentication, project);
        for (ProjectRole allowedRole : allowedRoles) {
            if (role == allowedRole) {
                if (project.getStatus() != ResearchProject.ProjectStatus.ACTIVE) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived projects are read-only.");
                }
                return project;
            }
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your project role does not allow this action.");
    }

    private ProjectRole roleFor(UUID userId, ResearchProject project) {
        if (project.getOwnerId().equals(userId)) {
            return ProjectRole.OWNER;
        }
        return collaborators.findByProjectIdAndUserId(project.getId(), userId)
                .map(ProjectCollaborator::getRole)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
    }

    private String normalize(String text) {
        return text == null ? "" : text.trim();
    }
}
