package com.labverse.api.research;

import jakarta.validation.Validator;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UniverseSimulationService {
    private final ResearchProjectService projectService;
    private final ExperimentRepository experiments;
    private final UniverseSimulationRunRepository runs;
    private final UniverseNBodyModel model;
    private final Validator validator;

    public UniverseSimulationService(
            ResearchProjectService projectService,
            ExperimentRepository experiments,
            UniverseSimulationRunRepository runs,
            UniverseNBodyModel model,
            Validator validator) {
        this.projectService = projectService;
        this.experiments = experiments;
        this.runs = runs;
        this.model = model;
        this.validator = validator;
    }

    @Transactional
    public UniverseRunDtos.Response run(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            UniverseRunDtos.RunRequest request) {
        ResearchProject project = projectService.requireActive(authentication, projectId);
        Experiment experiment = requireExperiment(projectId, experimentId);
        requirePhysicsExperiment(experiment);
        validate(request);

        UniverseNBodyModel.Output output = model.simulate(request.parameters());
        UniverseSimulationRun run = runs.save(new UniverseSimulationRun(
                experiment.getId(),
                experiment.getCurrentRevision(),
                UniverseNBodyModel.KEY,
                UniverseNBodyModel.VERSION,
                request.parameters(),
                output));
        project.touch();
        return UniverseRunDtos.Response.from(run);
    }

    @Transactional(readOnly = true)
    public List<UniverseRunDtos.Summary> history(
            Authentication authentication,
            UUID projectId,
            UUID experimentId) {
        projectService.requireOwned(authentication, projectId);
        Experiment experiment = requireExperiment(projectId, experimentId);
        return runs.findAllByExperimentIdOrderByCreatedAtDesc(experiment.getId()).stream()
                .map(UniverseRunDtos.Summary::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public UniverseRunDtos.Response get(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            UUID runId) {
        projectService.requireOwned(authentication, projectId);
        Experiment experiment = requireExperiment(projectId, experimentId);
        UniverseSimulationRun run = runs.findByIdAndExperimentId(runId, experiment.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Universe run not found."));
        return UniverseRunDtos.Response.from(run);
    }

    private Experiment requireExperiment(UUID projectId, UUID experimentId) {
        return experiments.findByIdAndProjectId(experimentId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found."));
    }

    private void requirePhysicsExperiment(Experiment experiment) {
        if (experiment.getSpecification().domain() != ResearchDomain.PHYSICS) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Universe simulations are available for Physics experiments only.");
        }
    }

    private void validate(UniverseRunDtos.RunRequest request) {
        if (request == null || request.parameters() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Universe simulation parameters are required.");
        }
        if (!validator.validate(request.parameters()).isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "One or more universe simulation parameters are out of range.");
        }
    }
}
