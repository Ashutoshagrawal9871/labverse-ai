package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

class ExperimentEvolutionServiceTest {
    private final ResearchProjectService projects = mock(ResearchProjectService.class);
    private final ExperimentRepository experiments = mock(ExperimentRepository.class);
    private final ExperimentService experimentService = mock(ExperimentService.class);
    private final SyntheticMeasurementRunRepository measurementRuns = mock(SyntheticMeasurementRunRepository.class);
    private final ExperimentBranchRepository branches = mock(ExperimentBranchRepository.class);
    private final ExperimentEvolutionRecommendationRepository recommendations =
            mock(ExperimentEvolutionRecommendationRepository.class);
    private final ExperimentEvolutionProvider provider = mock(ExperimentEvolutionProvider.class);
    private final ExperimentEvolutionService service = new ExperimentEvolutionService(
            projects, experiments, experimentService, measurementRuns, branches, recommendations, provider);

    private final Authentication authentication = mock(Authentication.class);
    private final UUID projectId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(projects.requireOwned(authentication, projectId)).thenReturn(mock(ResearchProject.class));
        when(projects.requireActive(authentication, projectId)).thenReturn(mock(ResearchProject.class));
    }

    @Test
    void requiresExternalProcessingConsentBeforeRequestingRecommendations() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.generateRecommendations(
                        authentication, projectId, new ExperimentEvolutionDtos.GenerateRequest(false)));

        assertEquals(403, exception.getStatusCode().value());
        verify(provider, never()).suggest(any());
    }

    @Test
    void persistsSuggestionsAgainstTheCurrentSourceRevision() {
        UUID sourceId = UUID.randomUUID();
        Experiment sourceExperiment = mock(Experiment.class);
        ExperimentSpecification sourceSpecification = specification("source question");
        when(sourceExperiment.getId()).thenReturn(sourceId);
        when(sourceExperiment.getTitle()).thenReturn("Source");
        when(sourceExperiment.getCurrentRevision()).thenReturn(4);
        when(sourceExperiment.getSpecification()).thenReturn(sourceSpecification);
        when(sourceExperiment.getUpdatedAt()).thenReturn(Instant.now());
        when(experiments.findTop11ByProjectIdOrderByUpdatedAtDesc(projectId))
                .thenReturn(List.of(sourceExperiment));
        when(measurementRuns.findTop2ByExperimentIdOrderByCreatedAtDesc(sourceId)).thenReturn(List.of());
        when(branches.findTop50ByProjectIdOrderByCreatedAtDesc(projectId)).thenReturn(List.of());
        ExperimentSpecification followUp = specification("follow-up question");
        when(provider.providerKey()).thenReturn("google-gemini");
        when(provider.modelKey()).thenReturn("gemini-test");
        when(provider.suggest(any())).thenReturn(List.of(
                new ExperimentEvolutionProvider.Suggestion(0, "Follow-up", "Test the gap.", followUp)));
        when(recommendations.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ExperimentEvolutionDtos.Recommendations result = service.generateRecommendations(
                authentication, projectId, new ExperimentEvolutionDtos.GenerateRequest(true));

        assertEquals(1, result.recommendations().size());
        assertEquals("PENDING", result.recommendations().get(0).status());
        assertEquals(sourceId, result.recommendations().get(0).sourceExperimentId());
        assertEquals(4, result.recommendations().get(0).sourceRevisionNumber());
        assertEquals("google-gemini", result.recommendations().get(0).providerKey());
        verify(provider).suggest(any());
    }

    @Test
    void comparesOnlyMatchingNumericColumnsAndLabelsResultsSynthetic() {
        UUID leftExperimentId = UUID.randomUUID();
        UUID rightExperimentId = UUID.randomUUID();
        UUID leftRunId = UUID.randomUUID();
        UUID rightRunId = UUID.randomUUID();
        Experiment leftExperiment = mock(Experiment.class);
        Experiment rightExperiment = mock(Experiment.class);
        when(experiments.findByIdAndProjectId(leftExperimentId, projectId))
                .thenReturn(Optional.of(leftExperiment));
        when(experiments.findByIdAndProjectId(rightExperimentId, projectId))
                .thenReturn(Optional.of(rightExperiment));
        SyntheticMeasurementRun left = measurementRun(
                leftExperimentId, leftRunId, List.of(List.of("10", "100"), List.of("20", "200")));
        SyntheticMeasurementRun right = measurementRun(
                rightExperimentId, rightRunId, List.of(List.of("15", "150"), List.of("25", "250")));
        when(measurementRuns.findById(leftRunId)).thenReturn(Optional.of(left));
        when(measurementRuns.findById(rightRunId)).thenReturn(Optional.of(right));

        ExperimentEvolutionDtos.Comparison result = service.compare(
                authentication,
                projectId,
                new ExperimentEvolutionDtos.ComparisonRequest(leftRunId, rightRunId));

        assertTrue(result.synthetic());
        assertEquals(2, result.variables().size());
        assertEquals(5.0, result.variables().get(0).meanDifference(), 0.0001);
        assertEquals(100.0 / 3.0, result.variables().get(0).percentDifference(), 0.0001);
    }

    @Test
    void summarizesOnlyRecentProjectHistoryAndNumericMeans() {
        UUID experimentId = UUID.randomUUID();
        Experiment experiment = mock(Experiment.class);
        when(experiment.getId()).thenReturn(experimentId);
        when(experiment.getTitle()).thenReturn("Reaction");
        when(experiment.getCurrentRevision()).thenReturn(3);
        when(experiment.getSpecification()).thenReturn(specification("Reaction output"));
        when(experiment.getUpdatedAt()).thenReturn(Instant.parse("2026-01-02T00:00:00Z"));
        when(experiments.findTop11ByProjectIdOrderByUpdatedAtDesc(projectId)).thenReturn(List.of(experiment));
        when(branches.findTop50ByProjectIdOrderByCreatedAtDesc(projectId)).thenReturn(List.of());
        when(measurementRuns.findTop2ByExperimentIdOrderByCreatedAtDesc(experimentId))
                .thenReturn(List.of(measurementRun(
                        experimentId,
                        UUID.randomUUID(),
                        List.of(List.of("10", "20"), List.of("20", "40")))));

        ExperimentEvolutionDtos.History result = service.history(authentication, projectId);

        assertEquals(1, result.experiments().size());
        assertEquals(15.0, result.experiments().get(0).recentMeasurements().get(0).numericMeans().get(0).mean(), 0.001);
        assertEquals(30.0, result.experiments().get(0).recentMeasurements().get(0).numericMeans().get(1).mean(), 0.001);
        assertEquals(2, result.experiments().get(0).recentMeasurements().get(0).observationCount());
    }

    @Test
    void branchesFromTheRequestedImmutableRevision() {
        UUID sourceExperimentId = UUID.randomUUID();
        ExperimentSpecification oldSpecification = specification("old question");
        ExperimentSpecification currentSpecification = specification("current question");
        when(experimentService.history(authentication, projectId, sourceExperimentId))
                .thenReturn(new ExperimentDtos.History(List.of(
                        new ExperimentDtos.Revision(2, "Current", currentSpecification, Instant.now()),
                        new ExperimentDtos.Revision(1, "Original", oldSpecification, Instant.now()))));
        ExperimentDtos.Response created = experimentResponse(UUID.randomUUID(), "Original (branch)", oldSpecification);
        when(experimentService.create(eq(authentication), eq(projectId), any(ExperimentDtos.Create.class)))
                .thenReturn(created);
        when(branches.save(any(ExperimentBranch.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ExperimentEvolutionDtos.BranchResponse result = service.branch(
                authentication,
                projectId,
                sourceExperimentId,
                new ExperimentEvolutionDtos.BranchRequest(sourceExperimentId, 1, "Original (branch)"));

        assertEquals(1, result.lineage().sourceRevisionNumber());
        assertEquals(created.id(), result.lineage().branchExperimentId());
        verify(experimentService).create(
                eq(authentication),
                eq(projectId),
                eq(new ExperimentDtos.Create("Original (branch)", oldSpecification)));
    }

    @Test
    void approvingARecommendationCreatesANewExperimentAndRecordsItsLineage() {
        UUID recommendationId = UUID.randomUUID();
        UUID sourceExperimentId = UUID.randomUUID();
        UUID branchExperimentId = UUID.randomUUID();
        ExperimentEvolutionRecommendation recommendation = new ExperimentEvolutionRecommendation(
                projectId,
                sourceExperimentId,
                2,
                "Follow-up",
                "Test the difference.",
                "google-gemini",
                "gemini-test",
                specification("follow-up"));
        ReflectionTestUtils.setField(recommendation, "id", recommendationId);
        when(recommendations.findByIdAndProjectId(recommendationId, projectId))
                .thenReturn(Optional.of(recommendation));
        when(experimentService.get(authentication, projectId, sourceExperimentId))
                .thenReturn(experimentResponse(sourceExperimentId, "Source", specification("source"), 2));
        when(experimentService.create(eq(authentication), eq(projectId), any(ExperimentDtos.Create.class)))
                .thenReturn(experimentResponse(branchExperimentId, "Follow-up", recommendation.getProposedSpecification()));
        when(branches.save(any(ExperimentBranch.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(recommendations.save(recommendation)).thenReturn(recommendation);

        ExperimentEvolutionDtos.Recommendation result = service.approve(authentication, projectId, recommendationId);

        assertEquals("APPROVED", result.status());
        assertEquals(branchExperimentId, result.branchExperimentId());
        assertEquals(2, result.sourceRevisionNumber());
    }

    private SyntheticMeasurementRun measurementRun(
            UUID experimentId, UUID runId, List<List<String>> observations) {
        List<ExperimentSpecification.Variable> variables = List.of(
                new ExperimentSpecification.Variable("Temperature", VariableRole.INDEPENDENT, "°C", ""),
                new ExperimentSpecification.Variable("Yield", VariableRole.DEPENDENT, "g", ""));
        SyntheticMeasurementRun run = new SyntheticMeasurementRun(
                experimentId,
                1,
                "google-gemini",
                "test-model",
                "1.0",
                new MeasurementGenerationDtos.RunRequest(observations.size(), true),
                new SyntheticMeasurementProvider.GeneratedDataset(
                        variables, observations));
        ReflectionTestUtils.setField(run, "id", runId);
        return run;
    }

    private ExperimentSpecification specification(String question) {
        return new ExperimentSpecification(
                ResearchDomain.CHEMISTRY,
                question,
                "",
                "",
                List.of(new ExperimentSpecification.Variable(
                        "Temperature", VariableRole.INDEPENDENT, "°C", "")));
    }

    private ExperimentDtos.Response experimentResponse(
            UUID id, String title, ExperimentSpecification specification) {
        return experimentResponse(id, title, specification, 1);
    }

    private ExperimentDtos.Response experimentResponse(
            UUID id, String title, ExperimentSpecification specification, int revision) {
        return new ExperimentDtos.Response(
                id,
                projectId,
                title,
                specification,
                revision,
                Instant.now(),
                Instant.now());
    }
}
