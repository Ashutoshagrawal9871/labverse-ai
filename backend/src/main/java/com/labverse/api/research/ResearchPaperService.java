package com.labverse.api.research;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ResearchPaperService {
    private static final String SYNTHETIC_WARNING =
            "Synthetic generated values only; these are not real experimental observations or scientific evidence.";

    private final ResearchProjectService projects;
    private final ExperimentRepository experiments;
    private final ExperimentRevisionRepository experimentRevisions;
    private final ResearchPaperSourceService sourceService;
    private final ResearchPaperDraftRepository drafts;
    private final ResearchPaperRevisionRepository revisions;
    private final List<ResearchPaperGenerationProvider> providers;

    public ResearchPaperService(
            ResearchProjectService projects,
            ExperimentRepository experiments,
            ExperimentRevisionRepository experimentRevisions,
            ResearchPaperSourceService sourceService,
            ResearchPaperDraftRepository drafts,
            ResearchPaperRevisionRepository revisions,
            List<ResearchPaperGenerationProvider> providers) {
        this.projects = projects;
        this.experiments = experiments;
        this.experimentRevisions = experimentRevisions;
        this.sourceService = sourceService;
        this.drafts = drafts;
        this.revisions = revisions;
        this.providers = providers;
    }

    @Transactional(readOnly = true)
    public List<ResearchPaperDtos.Summary> list(
            Authentication authentication,
            UUID projectId,
            UUID experimentId) {
        projects.requireOwned(authentication, projectId);
        requireExperiment(projectId, experimentId);
        return drafts.findAllByExperimentIdOrderByUpdatedAtDesc(experimentId).stream()
                .map(ResearchPaperDtos.Summary::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ResearchPaperDtos.SourceOption> sources(
            Authentication authentication,
            UUID projectId,
            UUID experimentId) {
        return sourceService.listSources(authentication, projectId, experimentId);
    }

    @Transactional(readOnly = true)
    public ResearchPaperDtos.GenerationAvailability availability() {
        if (providers.size() == 1 && providers.get(0).isConfigured()) {
            return new ResearchPaperDtos.GenerationAvailability(
                    true,
                    true,
                    "Gemini is configured. Each generation request requires explicit external-processing consent.");
        }
        String message = providers.isEmpty()
                ? "No manuscript-generation provider is installed."
                : providers.size() > 1
                        ? "Manuscript generation is unavailable because multiple providers are configured."
                        : "Set GEMINI_API_KEY on the backend to enable AI-assisted manuscript drafting.";
        return new ResearchPaperDtos.GenerationAvailability(false, false, message);
    }

    @Transactional
    public ResearchPaperDtos.Response create(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            ResearchPaperDtos.CreateRequest request) {
        ResearchProject project = projects.requireEditor(authentication, projectId);
            Experiment experiment = requireExperiment(projectId, experimentId);
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A paper draft request is required.");
        }
        List<ResearchPaperDtos.SourceSnapshot> sources =
                sourceService.resolveSources(projectId, experimentId, request.sources());
        String title = experiment.getTitle() + " - Research manuscript draft";
        String markdown = createTemplate(project, experiment, sources);
        ResearchPaperDraft saved = drafts.saveAndFlush(new ResearchPaperDraft(
                projectId,
                experimentId,
                experiment.getCurrentRevision(),
                sources,
                title,
                markdown));
        saveRevision(saved);
        return ResearchPaperDtos.Response.from(saved);
    }

    @Transactional(readOnly = true)
    public ResearchPaperDtos.Response get(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            UUID draftId) {
        projects.requireOwned(authentication, projectId);
        requireExperiment(projectId, experimentId);
        return ResearchPaperDtos.Response.from(requireDraft(projectId, experimentId, draftId));
    }

    @Transactional
    public ResearchPaperDtos.Response update(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            UUID draftId,
            ResearchPaperDtos.UpdateRequest request) {
        projects.requireEditor(authentication, projectId);
        requireExperiment(projectId, experimentId);
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A paper draft update is required.");
        }
        ResearchPaperDraft draft = requireDraftForUpdate(projectId, experimentId, draftId);
        if (request.expectedRevision() != draft.getRevisionNumber()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "This manuscript changed since it was loaded. Reload before saving.");
        }
        draft.update(request.title().trim(), request.manuscriptMarkdown());
        ResearchPaperDraft saved = drafts.saveAndFlush(draft);
        saveRevision(saved);
        return ResearchPaperDtos.Response.from(saved);
    }

    @Transactional
    public ResearchPaperDtos.Response generate(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            UUID draftId,
            ResearchPaperDtos.GenerateRequest request) {
        projects.requireEditor(authentication, projectId);
        requireExperiment(projectId, experimentId);
        if (request == null || !request.confirmExternalProcessing()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Confirm sending the bounded manuscript context to Gemini before generation.");
        }
        ResearchPaperGenerationProvider provider = requireProvider();
        ResearchPaperDraft draft = requireDraftForUpdate(projectId, experimentId, draftId);
        ExperimentRevision sourceRevision = experimentRevisions
                .findByExperimentIdAndRevisionNumber(experimentId, draft.getExperimentRevision())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "The experiment revision for this draft is no longer available."));
        ResearchPaperGenerationProvider.GenerationContext context =
                new ResearchPaperGenerationProvider.GenerationContext(
                        sourceRevision.getTitle(),
                        draft.getExperimentRevision(),
                        sourceRevision.getSpecification(),
                        draft.getSourceSnapshots());
        ResearchPaperDtos.GeneratedSections generated = provider.generate(context);
        java.time.Instant generatedAt = java.time.Instant.now();
        String manuscript = ResearchPaperMarkdown.replaceAiSections(
                draft.getManuscriptMarkdown(),
                generated,
                provider.providerKey(),
                provider.modelKey(),
                generatedAt);
        draft.updateWithAi(draft.getTitle(), manuscript, provider.providerKey(), provider.modelKey());
        ResearchPaperDraft saved = drafts.saveAndFlush(draft);
        saveRevision(saved);
        return ResearchPaperDtos.Response.from(saved);
    }

    @Transactional(readOnly = true)
    public ResearchPaperDtos.RevisionHistory history(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            UUID draftId) {
        projects.requireOwned(authentication, projectId);
        requireExperiment(projectId, experimentId);
        ResearchPaperDraft draft = requireDraft(projectId, experimentId, draftId);
        return new ResearchPaperDtos.RevisionHistory(
                revisions.findAllByDraftIdOrderByRevisionNumberDesc(draft.getId()).stream()
                        .map(ResearchPaperDtos.RevisionSummary::from)
                        .toList());
    }

    @Transactional
    public ResearchPaperDtos.Response restore(
            Authentication authentication,
            UUID projectId,
            UUID experimentId,
            UUID draftId,
            int revisionNumber,
            int expectedRevision) {
        projects.requireEditor(authentication, projectId);
        requireExperiment(projectId, experimentId);
        ResearchPaperDraft draft = requireDraftForUpdate(projectId, experimentId, draftId);
        if (expectedRevision != draft.getRevisionNumber()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "This manuscript changed since it was loaded. Reload before restoring.");
        }
        ResearchPaperRevision selected = revisions
                .findByDraftIdAndRevisionNumber(draft.getId(), revisionNumber)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Paper revision not found."));
        draft.restore(
                selected.getTitle(),
                selected.getManuscriptMarkdown(),
                selected.getAiProviderKey(),
                selected.getAiModelKey());
        ResearchPaperDraft saved = drafts.saveAndFlush(draft);
        saveRevision(saved);
        return ResearchPaperDtos.Response.from(saved);
    }

    private Experiment requireExperiment(UUID projectId, UUID experimentId) {
        return experiments.findByIdAndProjectId(experimentId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found."));
    }

    private ResearchPaperDraft requireDraft(UUID projectId, UUID experimentId, UUID draftId) {
        return drafts.findByIdAndProjectIdAndExperimentId(draftId, projectId, experimentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paper draft not found."));
    }

    private ResearchPaperDraft requireDraftForUpdate(UUID projectId, UUID experimentId, UUID draftId) {
        return drafts.findForUpdate(draftId, projectId, experimentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paper draft not found."));
    }

    private ResearchPaperGenerationProvider requireProvider() {
        if (providers.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "No manuscript-generation provider is installed.");
        }
        if (providers.size() > 1) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Manuscript generation requires exactly one provider.");
        }
        ResearchPaperGenerationProvider provider = providers.get(0);
        if (!provider.isConfigured()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Set GEMINI_API_KEY on the backend to enable AI-assisted manuscript drafting.");
        }
        return provider;
    }

    private void saveRevision(ResearchPaperDraft draft) {
        revisions.save(new ResearchPaperRevision(
                draft.getId(),
                draft.getRevisionNumber(),
                draft.getTitle(),
                draft.getManuscriptMarkdown(),
                draft.getAiProviderKey(),
                draft.getAiModelKey()));
    }

    private String createTemplate(
            ResearchProject project,
            Experiment experiment,
            List<ResearchPaperDtos.SourceSnapshot> sources) {
        ExperimentSpecification specification = experiment.getSpecification();
        StringBuilder markdown = new StringBuilder()
                .append("> Editable working draft. Not peer-reviewed. Verify all content before publication.\n\n")
                .append("## Abstract\n\n")
                .append("[Write a concise summary of the research question, methods, results, and conclusions.]\n\n")
                .append("## Introduction\n\n")
                .append("[Add background supported by verified references. No references have been generated.]\n\n")
                .append("## Research question\n\n")
                .append(specification.researchQuestion()).append("\n\n")
                .append("## Hypothesis\n\n")
                .append(orUnspecified(specification.hypothesis())).append("\n\n")
                .append("## Methods\n\n")
                .append("Project: ").append(project.getTitle()).append("\n\n")
                .append("Experiment: ").append(experiment.getTitle())
                .append(" (plan revision ").append(experiment.getCurrentRevision()).append(")\n\n")
                .append("Domain: ").append(specification.domain()).append("\n\n")
                .append("Methodology: ").append(orUnspecified(specification.methodology())).append("\n\n")
                .append("Variables: ").append(formatVariables(specification.variables())).append("\n\n")
                .append("## Results\n\n");

        if (sources.isEmpty()) {
            markdown.append("No saved result sources are attached. Add verified results manually.\n\n");
        } else {
            for (int index = 0; index < sources.size(); index++) {
                ResearchPaperDtos.SourceSnapshot source = sources.get(index);
                markdown.append("### ").append(markdownText(source.label())).append("\n\n")
                        .append("Source run: `").append(source.runId()).append("`; source revision ")
                        .append(source.sourceRevision()).append("; ");
                if (source.providerKey() != null) {
                    markdown.append("provider `").append(markdownText(source.providerKey())).append("`; ");
                }
                markdown.append("model `").append(markdownText(source.modelKey())).append("`");
                if (source.modelVersion() != null) {
                    markdown.append(" version `").append(markdownText(source.modelVersion())).append("`");
                }
                if (source.adapterVersion() != null) {
                    markdown.append(" adapter `").append(markdownText(source.adapterVersion())).append("`");
                }
                markdown.append(".\n\n");
                if (source.synthetic()) {
                    markdown.append("**SYNTHETIC DATA ONLY:** ").append(SYNTHETIC_WARNING).append("\n\n");
                } else {
                    markdown.append("**SIMULATION OUTPUT:** calculated model output, not an observation. ")
                            .append("Interpret only within the model's stated assumptions and limits.\n\n");
                }
                markdown.append(source.resultSummary()).append("\n\n");
                if (source.figure() != null) {
                    markdown.append("**Figure ").append(index + 1).append(":** ")
                            .append(markdownText(source.figure().title()))
                            .append(". The saved chart and its table are included in source-data views and exports.\n\n");
                }
            }
        }

        return markdown.append("## Discussion\n\n")
                .append("[Interpret results cautiously. Do not infer causation or generalize beyond the supplied sources.]\n\n")
                .append("## Uncertainty\n\n")
                .append("[State whether measurement uncertainty or model uncertainty was quantified. ")
                .append("Do not invent uncertainty intervals; simulations may not provide them.]\n\n")
                .append("## Limitations\n\n")
                .append("[Describe model, sampling, measurement, and study limitations.]\n\n")
                .append("## Conclusion\n\n")
                .append("[Add a conclusion supported by the verified results.]\n\n")
                .append("## References\n\n")
                .append("[Add and verify references manually. No citations were generated.]\n")
                .append("\n## AI assistance\n\nNo AI-generated prose has been added yet.\n")
                .toString();
    }

    private String formatVariables(List<ExperimentSpecification.Variable> variables) {
        if (variables.isEmpty()) return "None specified.";
        return variables.stream()
                .map(variable -> variable.name()
                        + (variable.unit().isBlank() ? "" : " (" + variable.unit() + ")")
                        + " - " + variable.role())
                .reduce((left, right) -> left + "; " + right)
                .orElse("None specified.");
    }

    private String markdownText(String value) {
        if (value == null) return "";
        return value.replace("\r", " ").replace("\n", " ").replace("`", "'");
    }

    private String orUnspecified(String value) {
        return value == null || value.isBlank() ? "Not specified in the experiment plan." : value;
    }
}
