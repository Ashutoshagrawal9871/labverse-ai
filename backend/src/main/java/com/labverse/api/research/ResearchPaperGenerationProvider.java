package com.labverse.api.research;

import java.util.List;

public interface ResearchPaperGenerationProvider {
    boolean isConfigured();

    String providerKey();

    String modelKey();

    ResearchPaperDtos.GeneratedSections generate(GenerationContext context);

    record GenerationContext(
            String experimentTitle,
            int experimentRevision,
            ExperimentSpecification specification,
            List<ResearchPaperDtos.SourceSnapshot> sources) {
    }
}
