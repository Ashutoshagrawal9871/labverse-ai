package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.validation.Validation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

class PopulationGrowthServiceTest {
    private final ResearchProjectService projects = mock(ResearchProjectService.class);
    private final ExperimentRepository experiments = mock(ExperimentRepository.class);
    private final PopulationGrowthRunRepository runs = mock(PopulationGrowthRunRepository.class);
    private final Experiment experiment = mock(Experiment.class);
    private final Authentication authentication = mock(Authentication.class);
    private final UUID projectId = UUID.randomUUID();
    private final UUID experimentId = UUID.randomUUID();
    private final PopulationGrowthService service = new PopulationGrowthService(
            projects,
            experiments,
            runs,
            new LogisticPopulationGrowthModel(),
            Validation.buildDefaultValidatorFactory().getValidator());

    @Test
    void completedRunsAreSavedWithTheirSourceRevisionAndModelVersion() {
        ResearchProject project = mock(ResearchProject.class);
        when(projects.requireActive(authentication, projectId)).thenReturn(project);
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));
        when(experiment.getId()).thenReturn(experimentId);
        when(experiment.getCurrentRevision()).thenReturn(7);
        when(experiment.getSpecification()).thenReturn(new ExperimentSpecification(
                ResearchDomain.BIOLOGY, "How does resource availability affect growth?", "", "", List.of()));
        when(runs.save(any(PopulationGrowthRun.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LogisticPopulationGrowthModel.Parameters parameters =
                new LogisticPopulationGrowthModel.Parameters(100.0, 1000.0, 0.2, 10.0, 0.5);
        PopulationGrowthDtos.Response response = service.run(
                authentication,
                projectId,
                experimentId,
                new PopulationGrowthDtos.RunRequest(parameters));

        assertEquals(7, response.experimentRevision());
        assertEquals(LogisticPopulationGrowthModel.KEY, response.modelKey());
        assertEquals(LogisticPopulationGrowthModel.VERSION, response.modelVersion());
        assertEquals(parameters, response.parameters());
        assertEquals(21, response.results().samples().size());
        verify(project).touch();
    }

    @Test
    void nonBiologyExperimentsCannotRunThisModel() {
        when(projects.requireActive(authentication, projectId)).thenReturn(mock(ResearchProject.class));
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));
        when(experiment.getSpecification()).thenReturn(new ExperimentSpecification(
                ResearchDomain.PHYSICS, "A physics question", "", "", List.of()));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.run(
                        authentication,
                        projectId,
                        experimentId,
                        new PopulationGrowthDtos.RunRequest(
                                new LogisticPopulationGrowthModel.Parameters(100.0, 1000.0, 0.2, 10.0, 0.5))));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(runs, never()).save(any(PopulationGrowthRun.class));
    }
}
