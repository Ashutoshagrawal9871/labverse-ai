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

class UniverseSimulationServiceTest {
    private final ResearchProjectService projects = mock(ResearchProjectService.class);
    private final ExperimentRepository experiments = mock(ExperimentRepository.class);
    private final UniverseSimulationRunRepository runs = mock(UniverseSimulationRunRepository.class);
    private final Experiment experiment = mock(Experiment.class);
    private final Authentication authentication = mock(Authentication.class);
    private final UUID projectId = UUID.randomUUID();
    private final UUID experimentId = UUID.randomUUID();
    private final UniverseSimulationService service = new UniverseSimulationService(
            projects,
            experiments,
            runs,
            new UniverseNBodyModel(),
            Validation.buildDefaultValidatorFactory().getValidator());

    @Test
    void completedRunsAreSavedWithTheirExperimentRevision() {
        ResearchProject project = mock(ResearchProject.class);
        when(projects.requireActive(authentication, projectId)).thenReturn(project);
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));
        when(experiment.getId()).thenReturn(experimentId);
        when(experiment.getCurrentRevision()).thenReturn(3);
        when(experiment.getSpecification()).thenReturn(new ExperimentSpecification(
                ResearchDomain.PHYSICS, "How does mass affect orbital motion?", "", "", List.of()));
        when(runs.save(any(UniverseSimulationRun.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UniverseNBodyModel.Parameters parameters = new UniverseNBodyModel.Parameters(
                List.of(
                        new UniverseNBodyModel.Body("Star", 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
                        new UniverseNBodyModel.Body("Planet", 0.000003, 1.0, 0.0, 0.0, 0.0, 2.0, 0.0)),
                0.1,
                0.01);
        UniverseRunDtos.Response response = service.run(
                authentication,
                projectId,
                experimentId,
                new UniverseRunDtos.RunRequest(parameters));

        assertEquals(3, response.experimentRevision());
        assertEquals(UniverseNBodyModel.KEY, response.modelKey());
        assertEquals(UniverseNBodyModel.VERSION, response.modelVersion());
        assertEquals(parameters, response.parameters());
        assertEquals(11, response.results().samples().size());
        verify(project).touch();
    }

    @Test
    void nonPhysicsExperimentsCannotStartUniverseRuns() {
        when(projects.requireActive(authentication, projectId)).thenReturn(mock(ResearchProject.class));
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));
        when(experiment.getSpecification()).thenReturn(new ExperimentSpecification(
                ResearchDomain.BIOLOGY, "A population growth question", "", "", List.of()));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.run(
                        authentication,
                        projectId,
                        experimentId,
                        new UniverseRunDtos.RunRequest(new UniverseNBodyModel.Parameters(
                                List.of(
                                        new UniverseNBodyModel.Body("Star", 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
                                        new UniverseNBodyModel.Body("Planet", 0.000003, 1.0, 0.0, 0.0, 0.0, 2.0, 0.0)),
                                0.1,
                                0.01))));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(runs, never()).save(any(UniverseSimulationRun.class));
    }

    @Test
    void invalidPhysicalParametersAreRejectedBeforeSaving() {
        when(projects.requireActive(authentication, projectId)).thenReturn(mock(ResearchProject.class));
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));
        when(experiment.getSpecification()).thenReturn(new ExperimentSpecification(
                ResearchDomain.PHYSICS, "A gravity question", "", "", List.of()));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.run(
                        authentication,
                        projectId,
                        experimentId,
                        new UniverseRunDtos.RunRequest(new UniverseNBodyModel.Parameters(
                                List.of(
                                        new UniverseNBodyModel.Body("Primary", -1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
                                        new UniverseNBodyModel.Body("Orbiting body", 0.000003, 1.0, 0.0, 0.0, 0.0, 2.0, 0.0)),
                                1.0,
                                0.001))));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(runs, never()).save(any(UniverseSimulationRun.class));
    }
}
