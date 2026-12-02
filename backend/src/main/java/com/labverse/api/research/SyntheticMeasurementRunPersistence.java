package com.labverse.api.research;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SyntheticMeasurementRunPersistence {
    private final ResearchProjectService projects;
    private final ExperimentRepository experiments;
    private final SyntheticMeasurementRunRepository runs;

    public SyntheticMeasurementRunPersistence(
            ResearchProjectService projects,
            ExperimentRepository experiments,
            SyntheticMeasurementRunRepository runs) {
        this.projects = projects;
        this.experiments = experiments;
        this.runs = runs;
    }

    @Transactional
    public MeasurementGenerationDtos.Response save(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            int experimentRevision,
            String providerKey,
            String modelKey,
            String adapterVersion,
            MeasurementGenerationDtos.RunRequest request,
            SyntheticMeasurementProvider.GeneratedDataset results) {
        ResearchProject project = projects.requireActive(authentication, projectId);
        experiments.findByIdAndProjectId(experimentId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found."));

        SyntheticMeasurementRun run = runs.save(new SyntheticMeasurementRun(
                experimentId,
                experimentRevision,
                providerKey,
                modelKey,
                adapterVersion,
                request,
                results));
        project.touch();
        return MeasurementGenerationDtos.Response.from(run);
    }
}
