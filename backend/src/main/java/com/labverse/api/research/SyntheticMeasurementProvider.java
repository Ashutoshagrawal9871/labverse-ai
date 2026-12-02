package com.labverse.api.research;

import java.util.List;

public interface SyntheticMeasurementProvider {
    boolean isConfigured();

    String providerKey();

    String modelKey();

    String adapterVersion();

    boolean requiresExternalProcessingConsent();

    GeneratedDataset generate(GenerationContext context);

    record GenerationContext(
            String experimentTitle,
            int experimentRevision,
            ExperimentSpecification specification,
            int observationCount) {
    }

    record GeneratedDataset(
            List<ExperimentSpecification.Variable> variables,
            List<List<String>> observations) {
    }
}
