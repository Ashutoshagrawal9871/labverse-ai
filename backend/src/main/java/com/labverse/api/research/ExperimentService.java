package com.labverse.api.research;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ExperimentService {
    private final ResearchProjectService projectService;
    private final ExperimentRepository experiments;
    private final ExperimentRevisionRepository revisions;

    public ExperimentService(
            ResearchProjectService projectService,
            ExperimentRepository experiments,
            ExperimentRevisionRepository revisions) {
        this.projectService = projectService;
        this.experiments = experiments;
        this.revisions = revisions;
    }

    @Transactional(readOnly = true)
    public List<ExperimentDtos.Response> list(Authentication authentication, UUID projectId) {
        projectService.requireOwned(authentication, projectId);
        return experiments.findAllByProjectIdOrderByUpdatedAtDesc(projectId).stream()
                .map(ExperimentDtos.Response::from)
                .toList();
    }

    @Transactional
    public ExperimentDtos.Response create(
            Authentication authentication,
            UUID projectId,
            ExperimentDtos.Create request) {
        ResearchProject project = projectService.requireActive(authentication, projectId);
        Experiment experiment = experiments.save(new Experiment(
                projectId,
                request.title().trim(),
                request.specification()));
        revisions.save(new ExperimentRevision(
                experiment.getId(),
                experiment.getCurrentRevision(),
                experiment.getTitle(),
                experiment.getSpecification()));
        project.touch();
        return ExperimentDtos.Response.from(experiment);
    }

    @Transactional(readOnly = true)
    public ExperimentDtos.Response get(
            Authentication authentication,
            UUID projectId,
            UUID experimentId) {
        projectService.requireOwned(authentication, projectId);
        return ExperimentDtos.Response.from(requireExperiment(projectId, experimentId));
    }

    @Transactional
    public ExperimentDtos.Response update(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            ExperimentDtos.Update request) {
        ResearchProject project = projectService.requireActive(authentication, projectId);
        Experiment experiment = requireExperiment(projectId, experimentId);
        experiment.update(request.title().trim(), request.specification());
        Experiment saved = experiments.save(experiment);
        revisions.save(new ExperimentRevision(
                saved.getId(),
                saved.getCurrentRevision(),
                saved.getTitle(),
                saved.getSpecification()));
        project.touch();
        return ExperimentDtos.Response.from(saved);
    }

    @Transactional(readOnly = true)
    public ExperimentDtos.History history(
            Authentication authentication,
            UUID projectId,
            UUID experimentId) {
        projectService.requireOwned(authentication, projectId);
        Experiment experiment = requireExperiment(projectId, experimentId);
        return ExperimentDtos.History.from(
                revisions.findAllByExperimentIdOrderByRevisionNumberDesc(experiment.getId()));
    }

    @Transactional
    public ExperimentDtos.Response restore(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            int revisionNumber) {
        ResearchProject project = projectService.requireActive(authentication, projectId);
        Experiment experiment = requireExperiment(projectId, experimentId);
        ExperimentRevision selected = revisions
                .findByExperimentIdAndRevisionNumber(experiment.getId(), revisionNumber)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Revision not found."));
        experiment.update(selected.getTitle(), selected.getSpecification());
        Experiment saved = experiments.save(experiment);
        revisions.save(new ExperimentRevision(
                saved.getId(),
                saved.getCurrentRevision(),
                saved.getTitle(),
                saved.getSpecification()));
        project.touch();
        return ExperimentDtos.Response.from(saved);
    }

    private Experiment requireExperiment(UUID projectId, UUID experimentId) {
        return experiments.findByIdAndProjectId(experimentId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found."));
    }
}
