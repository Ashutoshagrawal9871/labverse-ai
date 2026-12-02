package com.labverse.api.research;

import com.labverse.api.research.ExperimentEvolutionRecommendation.RecommendationStatus;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ExperimentEvolutionService {
    private static final int MAX_HISTORY_EXPERIMENTS = 10;

    private final ResearchProjectService projects;
    private final ExperimentRepository experiments;
    private final ExperimentService experimentService;
    private final SyntheticMeasurementRunRepository measurementRuns;
    private final ExperimentBranchRepository branches;
    private final ExperimentEvolutionRecommendationRepository recommendations;
    private final ExperimentEvolutionProvider provider;

    public ExperimentEvolutionService(
            ResearchProjectService projects,
            ExperimentRepository experiments,
            ExperimentService experimentService,
            SyntheticMeasurementRunRepository measurementRuns,
            ExperimentBranchRepository branches,
            ExperimentEvolutionRecommendationRepository recommendations,
            ExperimentEvolutionProvider provider) {
        this.projects = projects;
        this.experiments = experiments;
        this.experimentService = experimentService;
        this.measurementRuns = measurementRuns;
        this.branches = branches;
        this.recommendations = recommendations;
        this.provider = provider;
    }

    @Transactional(readOnly = true)
    public ExperimentEvolutionDtos.Availability availability() {
        return new ExperimentEvolutionDtos.Availability(
                provider.isConfigured(),
                true,
                provider.isConfigured()
                        ? "Generating suggestions sends a bounded project-history summary to Google Gemini."
                        : "Set GEMINI_API_KEY on the backend to enable AI follow-up suggestions.");
    }

    @Transactional(readOnly = true)
    public ExperimentEvolutionDtos.History history(Authentication authentication, UUID projectId) {
        projects.requireOwned(authentication, projectId);
        List<Experiment> projectExperiments = experiments.findTop11ByProjectIdOrderByUpdatedAtDesc(projectId);
        boolean truncated = projectExperiments.size() > MAX_HISTORY_EXPERIMENTS;
        List<ExperimentEvolutionDtos.ExperimentSummary> summaries = projectExperiments.stream()
                .limit(MAX_HISTORY_EXPERIMENTS)
                .map(experiment -> summarize(experiment))
                .toList();
        List<ExperimentEvolutionDtos.Branch> projectBranches = branches
                .findTop50ByProjectIdOrderByCreatedAtDesc(projectId)
                .stream()
                .map(ExperimentEvolutionDtos.Branch::from)
                .toList();
        return new ExperimentEvolutionDtos.History(summaries, projectBranches, truncated);
    }

    @Transactional(readOnly = true)
    public ExperimentEvolutionDtos.Recommendations listRecommendations(
            Authentication authentication, UUID projectId) {
        projects.requireOwned(authentication, projectId);
        return new ExperimentEvolutionDtos.Recommendations(
                recommendations.findTop30ByProjectIdOrderByCreatedAtDesc(projectId).stream()
                        .map(ExperimentEvolutionDtos.Recommendation::from)
                        .toList());
    }

    public ExperimentEvolutionDtos.Recommendations generateRecommendations(
            Authentication authentication,
            UUID projectId,
            ExperimentEvolutionDtos.GenerateRequest request) {
        projects.requireActive(authentication, projectId);
        if (!request.confirmExternalProcessing()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Confirm external processing before sending project history to Gemini.");
        }
        ExperimentEvolutionDtos.History history = history(authentication, projectId);
        if (history.experiments().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Create an experiment before requesting follow-up suggestions.");
        }

        List<ExperimentEvolutionProvider.Suggestion> suggestions = provider.suggest(history);
        if (suggestions.isEmpty() || suggestions.size() > 3) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "The recommendation provider returned an unsupported number of suggestions.");
        }
        List<ExperimentEvolutionRecommendation> pending = new ArrayList<>();
        for (ExperimentEvolutionProvider.Suggestion suggestion : suggestions) {
            if (suggestion.sourceExperimentIndex() < 0
                    || suggestion.sourceExperimentIndex() >= history.experiments().size()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY, "The recommendation provider returned an invalid source experiment.");
            }
            ExperimentEvolutionDtos.ExperimentSummary source =
                    history.experiments().get(suggestion.sourceExperimentIndex());
            if (source.specification().domain() != suggestion.specification().domain()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY, "A recommendation did not preserve its source experiment's domain.");
            }
            pending.add(new ExperimentEvolutionRecommendation(
                    projectId,
                    source.id(),
                    source.currentRevision(),
                    suggestion.title(),
                    suggestion.rationale(),
                    provider.providerKey(),
                    provider.modelKey(),
                    suggestion.specification()));
        }
        projects.requireActive(authentication, projectId);
        return new ExperimentEvolutionDtos.Recommendations(recommendations.saveAll(pending).stream()
                .map(ExperimentEvolutionDtos.Recommendation::from)
                .toList());
    }

    @Transactional
    public ExperimentEvolutionDtos.BranchResponse branch(
            Authentication authentication,
            UUID projectId,
            UUID sourceExperimentId,
            ExperimentEvolutionDtos.BranchRequest request) {
        projects.requireActive(authentication, projectId);
        ExperimentDtos.History sourceHistory =
                experimentService.history(authentication, projectId, sourceExperimentId);
        ExperimentDtos.Revision sourceRevision = sourceHistory.revisions().stream()
                .filter(revision -> revision.revisionNumber() == request.sourceRevisionNumber())
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Revision not found."));
        ExperimentDtos.Response created = experimentService.create(
                authentication,
                projectId,
                new ExperimentDtos.Create(request.title().trim(), sourceRevision.specification()));
        experiments.flush();
        ExperimentBranch lineage = branches.save(new ExperimentBranch(
                projectId, sourceExperimentId, request.sourceRevisionNumber(), created.id()));
        return new ExperimentEvolutionDtos.BranchResponse(
                created, ExperimentEvolutionDtos.Branch.from(lineage));
    }

    @Transactional
    public ExperimentEvolutionDtos.Recommendation approve(
            Authentication authentication, UUID projectId, UUID recommendationId) {
        projects.requireActive(authentication, projectId);
        ExperimentEvolutionRecommendation recommendation = findRecommendation(projectId, recommendationId);
        requirePending(recommendation);
        ExperimentDtos.Response source = experimentService.get(
                authentication, projectId, recommendation.getSourceExperimentId());
        if (recommendation.getSourceRevisionNumber() > source.currentRevision()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The source revision is no longer available.");
        }
        ExperimentDtos.Response created = experimentService.create(
                authentication,
                projectId,
                new ExperimentDtos.Create(
                        recommendation.getTitle(), recommendation.getProposedSpecification()));
        experiments.flush();
        branches.save(new ExperimentBranch(
                projectId,
                recommendation.getSourceExperimentId(),
                recommendation.getSourceRevisionNumber(),
                created.id()));
        recommendation.approve(created.id());
        return ExperimentEvolutionDtos.Recommendation.from(recommendations.save(recommendation));
    }

    @Transactional
    public ExperimentEvolutionDtos.Recommendation dismiss(
            Authentication authentication, UUID projectId, UUID recommendationId) {
        projects.requireActive(authentication, projectId);
        ExperimentEvolutionRecommendation recommendation = findRecommendation(projectId, recommendationId);
        requirePending(recommendation);
        recommendation.dismiss();
        return ExperimentEvolutionDtos.Recommendation.from(recommendations.save(recommendation));
    }

    @Transactional(readOnly = true)
    public ExperimentEvolutionDtos.Comparison compare(
            Authentication authentication,
            UUID projectId,
            ExperimentEvolutionDtos.ComparisonRequest request) {
        projects.requireOwned(authentication, projectId);
        if (request.leftRunId().equals(request.rightRunId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose two different measurement runs.");
        }
        SyntheticMeasurementRun left = measurementRuns.findById(request.leftRunId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Measurement run not found."));
        SyntheticMeasurementRun right = measurementRuns.findById(request.rightRunId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Measurement run not found."));
        requireExperimentInProject(left.getExperimentId(), projectId);
        requireExperimentInProject(right.getExperimentId(), projectId);

        Map<String, ExperimentEvolutionDtos.VariableMean> leftMeans = meansByVariable(left.getResults());
        Map<String, ExperimentEvolutionDtos.VariableMean> rightMeans = meansByVariable(right.getResults());
        List<ExperimentEvolutionDtos.VariableComparison> comparisons = new ArrayList<>();
        for (Map.Entry<String, ExperimentEvolutionDtos.VariableMean> entry : leftMeans.entrySet()) {
            ExperimentEvolutionDtos.VariableMean rightMean = rightMeans.get(entry.getKey());
            if (rightMean == null) {
                continue;
            }
            double leftMean = entry.getValue().mean();
            double difference = rightMean.mean() - leftMean;
            if (!Double.isFinite(difference)) {
                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY, "A numeric difference exceeds the supported range.");
            }
            double percent = leftMean == 0.0 ? Double.NaN : difference / Math.abs(leftMean) * 100.0;
            Double percentDifference = Double.isFinite(percent) ? percent : null;
            comparisons.add(new ExperimentEvolutionDtos.VariableComparison(
                    entry.getValue().name(),
                    entry.getValue().unit(),
                    leftMean,
                    rightMean.mean(),
                    difference,
                    percentDifference));
        }
        if (comparisons.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY, "The selected runs have no matching numeric variables.");
        }
        return new ExperimentEvolutionDtos.Comparison(
                left.getId(),
                right.getId(),
                left.getExperimentRevision(),
                right.getExperimentRevision(),
                left.getResults().observations().size(),
                right.getResults().observations().size(),
                List.copyOf(comparisons),
                true,
                ExperimentEvolutionDtos.COMPARISON_WARNING);
    }

    private ExperimentEvolutionDtos.ExperimentSummary summarize(Experiment experiment) {
        List<ExperimentEvolutionDtos.MeasurementSummary> runSummaries =
                measurementRuns.findTop2ByExperimentIdOrderByCreatedAtDesc(experiment.getId()).stream()
                        .map(run -> new ExperimentEvolutionDtos.MeasurementSummary(
                                run.getId(),
                                run.getExperimentRevision(),
                                run.getCreatedAt(),
                                run.getResults().observations().size(),
                                List.copyOf(meansByVariable(run.getResults()).values())))
                        .toList();
        return new ExperimentEvolutionDtos.ExperimentSummary(
                experiment.getId(),
                experiment.getTitle(),
                experiment.getCurrentRevision(),
                experiment.getSpecification(),
                experiment.getUpdatedAt(),
                runSummaries);
    }

    private Map<String, ExperimentEvolutionDtos.VariableMean> meansByVariable(
            SyntheticMeasurementProvider.GeneratedDataset dataset) {
        Map<String, ExperimentEvolutionDtos.VariableMean> means = new LinkedHashMap<>();
        for (int columnIndex = 0; columnIndex < dataset.variables().size(); columnIndex++) {
            ExperimentSpecification.Variable variable = dataset.variables().get(columnIndex);
            double mean = 0.0;
            int count = 0;
            for (List<String> observation : dataset.observations()) {
                if (observation.size() <= columnIndex) {
                    continue;
                }
                try {
                    double value = Double.parseDouble(observation.get(columnIndex));
                    if (Double.isFinite(value)) {
                        count++;
                        double proportion = (count - 1.0) / count;
                        mean = mean * proportion + value / count;
                    }
                } catch (NumberFormatException ignored) {
                    // Nonnumeric cells are excluded from descriptive numeric comparisons.
                }
            }
            if (count > 0) {
                String key = variable.name() + "\u0000" + variable.unit();
                means.put(key, new ExperimentEvolutionDtos.VariableMean(
                        variable.name(), variable.unit(), mean));
            }
        }
        return means;
    }

    private void requireExperimentInProject(UUID experimentId, UUID projectId) {
        experiments.findByIdAndProjectId(experimentId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Measurement run not found."));
    }

    private ExperimentEvolutionRecommendation findRecommendation(UUID projectId, UUID recommendationId) {
        return recommendations.findByIdAndProjectId(recommendationId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recommendation not found."));
    }

    private void requirePending(ExperimentEvolutionRecommendation recommendation) {
        if (recommendation.getStatus() != RecommendationStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This recommendation has already been handled.");
        }
    }
}
