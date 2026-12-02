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

    public ResearchProjectService(
            AuthenticatedUserService authenticatedUsers,
            ResearchProjectRepository projects) {
        this.authenticatedUsers = authenticatedUsers;
        this.projects = projects;
    }

    @Transactional(readOnly = true)
    public List<ProjectDtos.Response> list(Authentication authentication) {
        UUID ownerId = authenticatedUsers.requireUser(authentication).getId();
        return projects.findAllByOwnerIdOrderByUpdatedAtDesc(ownerId).stream()
                .map(ProjectDtos.Response::from)
                .toList();
    }

    @Transactional
    public ProjectDtos.Response create(Authentication authentication, ProjectDtos.Create request) {
        UUID ownerId = authenticatedUsers.requireUser(authentication).getId();
        ResearchProject project = projects.save(new ResearchProject(
                ownerId,
                request.title().trim(),
                normalize(request.description())));
        return ProjectDtos.Response.from(project);
    }

    @Transactional(readOnly = true)
    public ProjectDtos.Response get(Authentication authentication, UUID projectId) {
        return ProjectDtos.Response.from(requireOwned(authentication, projectId));
    }

    @Transactional
    public ProjectDtos.Response update(
            Authentication authentication,
            UUID projectId,
            ProjectDtos.Update request) {
        ResearchProject project = requireActive(authentication, projectId);
        project.update(request.title().trim(), normalize(request.description()));
        return ProjectDtos.Response.from(projects.save(project));
    }

    @Transactional
    public ProjectDtos.Response archive(Authentication authentication, UUID projectId) {
        ResearchProject project = requireActive(authentication, projectId);
        project.archive();
        return ProjectDtos.Response.from(projects.save(project));
    }

    ResearchProject requireOwned(Authentication authentication, UUID projectId) {
        UUID ownerId = authenticatedUsers.requireUser(authentication).getId();
        return projects.findByIdAndOwnerId(projectId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
    }

    ResearchProject requireActive(Authentication authentication, UUID projectId) {
        ResearchProject project = requireOwned(authentication, projectId);
        if (project.getStatus() != ResearchProject.ProjectStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived projects are read-only.");
        }
        return project;
    }

    private String normalize(String text) {
        return text == null ? "" : text.trim();
    }
}
