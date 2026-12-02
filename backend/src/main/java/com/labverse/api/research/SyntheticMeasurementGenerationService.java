package com.labverse.api.research;

import jakarta.validation.Validator;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SyntheticMeasurementGenerationService {
    private static final int MAX_VALUE_LENGTH = 128;
    private static final long MAX_DATASET_CHARACTERS = 250_000;

    private final ResearchProjectService projects;
    private final ExperimentRepository experiments;
    private final SyntheticMeasurementRunRepository runs;
    private final SyntheticMeasurementRunPersistence persistence;
    private final List<SyntheticMeasurementProvider> providers;
    private final Validator validator;

    public SyntheticMeasurementGenerationService(
            ResearchProjectService projects,
            ExperimentRepository experiments,
            SyntheticMeasurementRunRepository runs,
            SyntheticMeasurementRunPersistence persistence,
            List<SyntheticMeasurementProvider> providers,
            Validator validator) {
        this.projects = projects;
        this.experiments = experiments;
        this.runs = runs;
        this.persistence = persistence;
        this.providers = providers;
        this.validator = validator;
    }

    public MeasurementGenerationDtos.Availability availability(
            Authentication authentication,
            UUID projectId,
            UUID experimentId) {
        projects.requireOwned(authentication, projectId);
        requireExperiment(projectId, experimentId);
        if (providers.size() == 1 && providers.get(0).isConfigured()) {
            return new MeasurementGenerationDtos.Availability(
                    true,
                    providers.get(0).requiresExternalProcessingConsent(),
                    "A generation adapter is configured. Results are synthetic, not observations.");
        }
        String message = providers.isEmpty()
                ? "Synthetic measurement generation is unavailable until one provider adapter is installed."
                : providers.size() > 1
                        ? "Synthetic measurement generation is unavailable because multiple provider adapters are configured."
                        : "Set GEMINI_API_KEY on the backend to enable synthetic measurement generation.";
        return new MeasurementGenerationDtos.Availability(false, false, message);
    }

    public MeasurementGenerationDtos.Response run(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            MeasurementGenerationDtos.RunRequest request) {
        projects.requireRunner(authentication, projectId);
        Experiment experiment = requireExperiment(projectId, experimentId);
        validateRequest(request);
        SyntheticMeasurementProvider provider = requireProvider();
        if (provider.requiresExternalProcessingConsent() && !request.confirmExternalProcessing()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Confirm external processing of the experiment plan before generating measurements.");
        }
        if (experiment.getSpecification().variables().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Add at least one experiment variable before generating synthetic measurements.");
        }

        SyntheticMeasurementProvider.GenerationContext context =
                new SyntheticMeasurementProvider.GenerationContext(
                        experiment.getTitle(),
                        experiment.getCurrentRevision(),
                        experiment.getSpecification(),
                        request.observationCount());
        SyntheticMeasurementProvider.GeneratedDataset dataset = provider.generate(context);
        validateProviderOutput(provider, context, dataset);

        return persistence.save(
                authentication,
                projectId,
                experimentId,
                context.experimentRevision(),
                provider.providerKey(),
                provider.modelKey(),
                provider.adapterVersion(),
                request,
                dataset);
    }

    public List<MeasurementGenerationDtos.Summary> history(
            Authentication authentication,
            UUID projectId,
            UUID experimentId) {
        projects.requireOwned(authentication, projectId);
        Experiment experiment = requireExperiment(projectId, experimentId);
        return runs.findAllByExperimentIdOrderByCreatedAtDesc(experiment.getId()).stream()
                .map(MeasurementGenerationDtos.Summary::from)
                .toList();
    }

    public MeasurementGenerationDtos.Response get(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            UUID runId) {
        projects.requireOwned(authentication, projectId);
        Experiment experiment = requireExperiment(projectId, experimentId);
        SyntheticMeasurementRun run = runs.findByIdAndExperimentId(runId, experiment.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Synthetic measurement run not found."));
        return MeasurementGenerationDtos.Response.from(run);
    }

    private SyntheticMeasurementProvider requireProvider() {
        if (providers.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Synthetic measurement generation is unavailable until a provider adapter is installed.");
        }
        if (providers.size() > 1) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Synthetic measurement generation requires exactly one configured provider adapter.");
        }
        SyntheticMeasurementProvider provider = providers.get(0);
        if (!provider.isConfigured()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Set GEMINI_API_KEY on the backend to enable synthetic measurement generation.");
        }
        return provider;
    }

    private Experiment requireExperiment(UUID projectId, UUID experimentId) {
        return experiments.findByIdAndProjectId(experimentId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found."));
    }

    private void validateRequest(MeasurementGenerationDtos.RunRequest request) {
        if (request == null || !validator.validate(request).isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Observation count must be between 1 and 100.");
        }
    }

    private void validateProviderOutput(
            SyntheticMeasurementProvider provider,
            SyntheticMeasurementProvider.GenerationContext context,
            SyntheticMeasurementProvider.GeneratedDataset dataset) {
        if (!hasText(provider.providerKey(), 64)
                || !hasText(provider.modelKey(), 128)
                || !hasText(provider.adapterVersion(), 32)
                || dataset == null
                || !context.specification().variables().equals(dataset.variables())
                || dataset.observations() == null
                || dataset.observations().size() != context.observationCount()) {
            throw invalidProviderOutput();
        }

        long characters = 0;
        for (List<String> row : dataset.observations()) {
            if (row == null || row.size() != dataset.variables().size()) {
                throw invalidProviderOutput();
            }
            for (String value : row) {
                if (value == null || value.isBlank() || value.length() > MAX_VALUE_LENGTH) {
                    throw invalidProviderOutput();
                }
                characters += value.length();
                if (characters > MAX_DATASET_CHARACTERS) {
                    throw invalidProviderOutput();
                }
            }
        }
    }

    private boolean hasText(String value, int maxLength) {
        return value != null && !value.isBlank() && value.length() <= maxLength;
    }

    private ResponseStatusException invalidProviderOutput() {
        return new ResponseStatusException(
                HttpStatus.BAD_GATEWAY, "The generation adapter returned data outside the expected structure.");
    }
}
