package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ResearchPaperSourceServiceTest {
    @Mock
    private ResearchProjectService projects;

    @Mock
    private ExperimentRepository experiments;

    @Mock
    private SyntheticMeasurementRunRepository measurementRuns;

    @Mock
    private PopulationGrowthRunRepository populationRuns;

    @Mock
    private UniverseSimulationRunRepository universeRuns;

    @Mock
    private RobotDesignRepository robotDesigns;

    @Mock
    private RobotDesignRevisionRepository robotRevisions;

    @Mock
    private RobotArmSimulationRunRepository robotRuns;

    private ResearchPaperSourceService service;

    @BeforeEach
    void setUp() {
        service = new ResearchPaperSourceService(
                projects,
                experiments,
                measurementRuns,
                populationRuns,
                universeRuns,
                robotDesigns,
                robotRevisions,
                robotRuns);
    }

    @Test
    void sourceCatalogProvidesSyntheticProvenanceAndDoesNotExposeRawRows() {
        Authentication authentication = mock(Authentication.class);
        UUID projectId = UUID.randomUUID();
        Experiment experiment = new Experiment(
                projectId,
                "Experiment",
                new ExperimentSpecification(ResearchDomain.BIOLOGY, "Question", "", "", List.of()));
        experiment.onCreate();
        UUID experimentId = experiment.getId();
        ExperimentSpecification.Variable variable = new ExperimentSpecification.Variable(
                "growth", VariableRole.DEPENDENT, "cm", "");
        SyntheticMeasurementRun run = new SyntheticMeasurementRun(
                experimentId,
                2,
                "google-gemini",
                "test-model",
                "1",
                null,
                new SyntheticMeasurementProvider.GeneratedDataset(
                        List.of(variable),
                        List.of(List.of("10"), List.of("14"))));
        run.onCreate();
        when(projects.requireOwned(authentication, projectId)).thenReturn(mock(ResearchProject.class));
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));
        when(measurementRuns.findTop10ByExperimentIdOrderByCreatedAtDesc(experimentId))
                .thenReturn(List.of(run));
        when(measurementRuns.findByIdAndExperimentId(run.getId(), experimentId)).thenReturn(Optional.of(run));
        when(populationRuns.findTop10ByExperimentIdOrderByCreatedAtDesc(experimentId)).thenReturn(List.of());
        when(universeRuns.findTop10ByExperimentIdOrderByCreatedAtDesc(experimentId)).thenReturn(List.of());
        when(robotDesigns.findTop10ByProjectIdOrderByUpdatedAtDesc(projectId)).thenReturn(List.of());

        List<ResearchPaperDtos.SourceOption> options =
                service.listSources(authentication, projectId, experimentId);
        ResearchPaperDtos.SourceSnapshot snapshot = service.resolveSources(
                        projectId,
                        experimentId,
                        List.of(new ResearchPaperDtos.SourceSelection(
                                ResearchPaperSourceType.SYNTHETIC_MEASUREMENTS, run.getId())))
                .get(0);

        assertEquals(1, options.size());
        assertTrue(options.get(0).synthetic());
        assertEquals("test-model", options.get(0).modelKey());
        assertEquals("1", options.get(0).adapterVersion());
        assertEquals("1", snapshot.adapterVersion());
        assertTrue(snapshot.tableMarkdown().contains("mean 12"));
        assertFalseContainsRawRows(snapshot.tableMarkdown());
        assertEquals(2, snapshot.figure().series().get(0).points().size());
    }

    @Test
    void rejectsSavedResultThatDoesNotBelongToTheRequestedExperiment() {
        UUID projectId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();
        Experiment experiment = new Experiment(
                projectId,
                "Experiment",
                new ExperimentSpecification(ResearchDomain.OTHER, "Question", "", "", List.of()));
        experiment.onCreate();
        UUID experimentId = experiment.getId();
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));
        when(measurementRuns.findByIdAndExperimentId(runId, experimentId)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.resolveSources(
                        projectId,
                        experimentId,
                        List.of(new ResearchPaperDtos.SourceSelection(
                                ResearchPaperSourceType.SYNTHETIC_MEASUREMENTS, runId))));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    private void assertFalseContainsRawRows(String tableMarkdown) {
        assertFalse(tableMarkdown.contains("| 1 | 10 |"));
        assertFalse(tableMarkdown.contains("| 2 | 14 |"));
    }
}
