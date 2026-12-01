package com.labverse.api.research;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ResearchWorkspaceController {
    private final ResearchProjectService projects;
    private final ExperimentService experiments;
    private final PopulationGrowthService populationGrowth;
    private final UniverseSimulationService universeSimulations;
    private final SyntheticMeasurementGenerationService syntheticMeasurements;

    public ResearchWorkspaceController(
            ResearchProjectService projects,
            ExperimentService experiments,
            PopulationGrowthService populationGrowth,
            UniverseSimulationService universeSimulations,
            SyntheticMeasurementGenerationService syntheticMeasurements) {
        this.projects = projects;
        this.experiments = experiments;
        this.populationGrowth = populationGrowth;
        this.universeSimulations = universeSimulations;
        this.syntheticMeasurements = syntheticMeasurements;
    }

    @GetMapping("/projects")
    public List<ProjectDtos.Response> listProjects(Authentication authentication) {
        return projects.list(authentication);
    }

    @PostMapping("/projects")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDtos.Response createProject(
            Authentication authentication,
            @Valid @RequestBody ProjectDtos.Create request) {
        return projects.create(authentication, request);
    }

    @GetMapping("/projects/{projectId}")
    public ProjectDtos.Response getProject(
            Authentication authentication,
            @PathVariable UUID projectId) {
        return projects.get(authentication, projectId);
    }

    @PutMapping("/projects/{projectId}")
    public ProjectDtos.Response updateProject(
            Authentication authentication,
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectDtos.Update request) {
        return projects.update(authentication, projectId, request);
    }

    @PostMapping("/projects/{projectId}/archive")
    public ProjectDtos.Response archiveProject(
            Authentication authentication,
            @PathVariable UUID projectId) {
        return projects.archive(authentication, projectId);
    }

    @GetMapping("/projects/{projectId}/experiments")
    public List<ExperimentDtos.Response> listExperiments(
            Authentication authentication,
            @PathVariable UUID projectId) {
        return experiments.list(authentication, projectId);
    }

    @PostMapping("/projects/{projectId}/experiments")
    @ResponseStatus(HttpStatus.CREATED)
    public ExperimentDtos.Response createExperiment(
            Authentication authentication,
            @PathVariable UUID projectId,
            @Valid @RequestBody ExperimentDtos.Create request) {
        return experiments.create(authentication, projectId, request);
    }

    @GetMapping("/projects/{projectId}/experiments/{experimentId}")
    public ExperimentDtos.Response getExperiment(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId) {
        return experiments.get(authentication, projectId, experimentId);
    }

    @PutMapping("/projects/{projectId}/experiments/{experimentId}")
    public ExperimentDtos.Response updateExperiment(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @Valid @RequestBody ExperimentDtos.Update request) {
        return experiments.update(authentication, projectId, experimentId, request);
    }

    @GetMapping("/projects/{projectId}/experiments/{experimentId}/revisions")
    public ExperimentDtos.History experimentHistory(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId) {
        return experiments.history(authentication, projectId, experimentId);
    }

    @PostMapping("/projects/{projectId}/experiments/{experimentId}/revisions/{revisionNumber}/restore")
    public ExperimentDtos.Response restoreExperiment(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @PathVariable int revisionNumber) {
        return experiments.restore(authentication, projectId, experimentId, revisionNumber);
    }

    @PostMapping("/projects/{projectId}/experiments/{experimentId}/population-growth-runs")
    @ResponseStatus(HttpStatus.CREATED)
    public PopulationGrowthDtos.Response runPopulationGrowth(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @RequestBody PopulationGrowthDtos.RunRequest request) {
        return populationGrowth.run(authentication, projectId, experimentId, request);
    }

    @GetMapping("/projects/{projectId}/experiments/{experimentId}/population-growth-runs")
    public List<PopulationGrowthDtos.Summary> populationGrowthHistory(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId) {
        return populationGrowth.history(authentication, projectId, experimentId);
    }

    @GetMapping("/projects/{projectId}/experiments/{experimentId}/population-growth-runs/{runId}")
    public PopulationGrowthDtos.Response getPopulationGrowthRun(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @PathVariable UUID runId) {
        return populationGrowth.get(authentication, projectId, experimentId, runId);
    }

    @PostMapping("/projects/{projectId}/experiments/{experimentId}/universe-runs")
    @ResponseStatus(HttpStatus.CREATED)
    public UniverseRunDtos.Response runUniverseSimulation(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @RequestBody UniverseRunDtos.RunRequest request) {
        return universeSimulations.run(authentication, projectId, experimentId, request);
    }

    @GetMapping("/projects/{projectId}/experiments/{experimentId}/universe-runs")
    public List<UniverseRunDtos.Summary> universeSimulationHistory(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId) {
        return universeSimulations.history(authentication, projectId, experimentId);
    }

    @GetMapping("/projects/{projectId}/experiments/{experimentId}/universe-runs/{runId}")
    public UniverseRunDtos.Response getUniverseSimulation(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @PathVariable UUID runId) {
        return universeSimulations.get(authentication, projectId, experimentId, runId);
    }

    @GetMapping("/projects/{projectId}/experiments/{experimentId}/measurement-runs/availability")
    public MeasurementGenerationDtos.Availability syntheticMeasurementAvailability(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId) {
        return syntheticMeasurements.availability(authentication, projectId, experimentId);
    }

    @PostMapping("/projects/{projectId}/experiments/{experimentId}/measurement-runs")
    @ResponseStatus(HttpStatus.CREATED)
    public MeasurementGenerationDtos.Response generateSyntheticMeasurements(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @Valid @RequestBody MeasurementGenerationDtos.RunRequest request) {
        return syntheticMeasurements.run(authentication, projectId, experimentId, request);
    }

    @GetMapping("/projects/{projectId}/experiments/{experimentId}/measurement-runs")
    public List<MeasurementGenerationDtos.Summary> syntheticMeasurementHistory(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId) {
        return syntheticMeasurements.history(authentication, projectId, experimentId);
    }

    @GetMapping("/projects/{projectId}/experiments/{experimentId}/measurement-runs/{runId}")
    public MeasurementGenerationDtos.Response getSyntheticMeasurementRun(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @PathVariable UUID runId) {
        return syntheticMeasurements.get(authentication, projectId, experimentId, runId);
    }
}
