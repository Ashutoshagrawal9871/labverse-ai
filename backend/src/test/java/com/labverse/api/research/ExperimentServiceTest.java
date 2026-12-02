package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.core.Authentication;

class ExperimentServiceTest {
    private final ResearchProjectService projects = mock(ResearchProjectService.class);
    private final ExperimentRepository experiments = mock(ExperimentRepository.class);
    private final ExperimentRevisionRepository revisions = mock(ExperimentRevisionRepository.class);
    private final ExperimentService service = new ExperimentService(projects, experiments, revisions);
    private final Authentication authentication = mock(Authentication.class);
    private final UUID projectId = UUID.randomUUID();
    private final UUID experimentId = UUID.randomUUID();

    @Test
    void restoringARevisionCreatesANewSnapshotInsteadOfOverwritingHistory() {
        Experiment experiment = mock(Experiment.class);
        ResearchProject project = mock(ResearchProject.class);
        ExperimentRevision selected = mock(ExperimentRevision.class);
        ExperimentSpecification previous = new ExperimentSpecification(
                ResearchDomain.PHYSICS, "Previous question", "", "", java.util.List.of());
        AtomicInteger currentRevision = new AtomicInteger(3);
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));
        when(projects.requireEditor(authentication, projectId)).thenReturn(project);
        when(revisions.findByExperimentIdAndRevisionNumber(experimentId, 1)).thenReturn(Optional.of(selected));
        when(selected.getTitle()).thenReturn("Saved title");
        when(selected.getSpecification()).thenReturn(previous);
        when(experiment.getId()).thenReturn(experimentId);
        when(experiment.getCurrentRevision()).thenAnswer(invocation -> currentRevision.get());
        when(experiment.getTitle()).thenReturn("Saved title");
        when(experiment.getSpecification()).thenReturn(previous);
        when(experiments.save(experiment)).thenReturn(experiment);
        doAnswer(invocation -> {
            currentRevision.incrementAndGet();
            return null;
        }).when(experiment).update("Saved title", previous);

        ExperimentDtos.Response response = service.restore(authentication, projectId, experimentId, 1);

        assertEquals(4, response.currentRevision());
        verify(experiment).update("Saved title", previous);
        ArgumentCaptor<ExperimentRevision> snapshot = ArgumentCaptor.forClass(ExperimentRevision.class);
        verify(revisions).save(snapshot.capture());
        assertEquals(4, snapshot.getValue().getRevisionNumber());
        assertEquals("Saved title", snapshot.getValue().getTitle());
        assertEquals(previous, snapshot.getValue().getSpecification());
    }
}
