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
public class PopulationGrowthService {
    private final ResearchProjectService projectService;
    private final ExperimentRepository experiments;
    private final PopulationGrowthRunRepository runs;
    private final LogisticPopulationGrowthModel model;
    private final Validator validator;

    public PopulationGrowthService(
            ResearchProjectService projectService,
            ExperimentRepository experiments,
            PopulationGrowthRunRepository runs,
            LogisticPopulationGrowthModel model,
            Validator validator) {
        this.projectService = projectService;
        this.experiments = experiments;
        this.runs = runs;
        this.model = model;
        this.validator = validator;
    }

    @Transactional
    public PopulationGrowthDtos.Response run(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            PopulationGrowthDtos.RunRequest request) {
        ResearchProject project = projectService.requireRunner(authentication, projectId);
        Experiment experiment = requireExperiment(projectId, experimentId);
        requireBiologyExperiment(experiment);
        validate(request);

        LogisticPopulationGrowthModel.Output output = model.simulate(request.parameters());
        PopulationGrowthRun run = runs.save(new PopulationGrowthRun(
                experiment.getId(),
                experiment.getCurrentRevision(),
                LogisticPopulationGrowthModel.KEY,
                LogisticPopulationGrowthModel.VERSION,
                request.parameters(),
                output));
        project.touch();
        return PopulationGrowthDtos.Response.from(run);
    }

    @Transactional(readOnly = true)
    public List<PopulationGrowthDtos.Summary> history(
            Authentication authentication,
            UUID projectId,
            UUID experimentId) {
        projectService.requireOwned(authentication, projectId);
        Experiment experiment = requireExperiment(projectId, experimentId);
        return runs.findAllByExperimentIdOrderByCreatedAtDesc(experiment.getId()).stream()
                .map(PopulationGrowthDtos.Summary::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PopulationGrowthDtos.Response get(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            UUID runId) {
        projectService.requireOwned(authentication, projectId);
        Experiment experiment = requireExperiment(projectId, experimentId);
        PopulationGrowthRun run = runs.findByIdAndExperimentId(runId, experiment.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Population-growth run not found."));
        return PopulationGrowthDtos.Response.from(run);
    }

    private Experiment requireExperiment(UUID projectId, UUID experimentId) {
        return experiments.findByIdAndProjectId(experimentId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found."));
    }

    private void requireBiologyExperiment(Experiment experiment) {
        if (experiment.getSpecification().domain() != ResearchDomain.BIOLOGY) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The population-growth model is available for Biology experiments only.");
        }
    }

    private void validate(PopulationGrowthDtos.RunRequest request) {
        if (request == null || request.parameters() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Population-growth parameters are required.");
        }
        if (!validator.validate(request.parameters()).isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "One or more population-growth parameters are out of range.");
        }
    }
}
