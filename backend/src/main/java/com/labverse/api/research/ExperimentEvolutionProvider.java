package com.labverse.api.research;

import java.util.List;

public interface ExperimentEvolutionProvider {
    boolean isConfigured();

    String providerKey();

    String modelKey();

    List<Suggestion> suggest(ExperimentEvolutionDtos.History history);

    record Suggestion(
            int sourceExperimentIndex,
            String title,
            String rationale,
            ExperimentSpecification specification) {
    }
}
