package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ResearchPaperServiceTest {
    @Mock
    private ResearchProjectService projects;

    @Mock
    private ExperimentRepository experiments;

    @Mock
    private ExperimentRevisionRepository experimentRevisions;

    @Mock
    private ResearchPaperSourceService sourceService;

    @Mock
    private ResearchPaperDraftRepository drafts;

    @Mock
    private ResearchPaperRevisionRepository revisions;

    @Mock
    private ResearchPaperGenerationProvider provider;

    private ResearchPaperService service;

    @BeforeEach
    void setUp() {
        service = new ResearchPaperService(
                projects,
                experiments,
                experimentRevisions,
                sourceService,
                drafts,
                revisions,
                List.of(provider));
    }

    @Test
    void createsEditableDraftFromResolvedProjectSourcesAndPersistsInitialRevision() {
        Authentication authentication = mock(Authentication.class);
        UUID projectId = UUID.randomUUID();
        UUID experimentId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();
        ResearchProject project = mock(ResearchProject.class);
        when(project.getTitle()).thenReturn("Field study");
        ExperimentSpecification.Variable variable = new ExperimentSpecification.Variable(
                "growth", VariableRole.DEPENDENT, "cm", "");
        Experiment experiment = new Experiment(
                projectId,
                "Seedling growth",
                new ExperimentSpecification(
                        ResearchDomain.BIOLOGY,
                        "Does light affect growth?",
                        "More light increases growth.",
                        "Measure weekly.",
                        List.of(variable)));
        ResearchPaperDtos.SourceSnapshot source = new ResearchPaperDtos.SourceSnapshot(
                ResearchPaperSourceType.SYNTHETIC_MEASUREMENTS,
                runId,
                "Synthetic measurements",
                2,
                "google-gemini",
                "test-model",
                null,
                "1",
                true,
                null,
                "Synthetic summary only.",
                "| Variable | Summary |\n|---|---|\n| growth | mean 12.5; min 10; max 15 |",
                new ResearchPaperDtos.FigureData(
                        "Synthetic observations",
                        "Observation number",
                        "growth (cm)",
                        List.of(new ResearchPaperDtos.FigureSeries(
                                "growth",
                                List.of(new ResearchPaperDtos.FigurePoint(1, 10), new ResearchPaperDtos.FigurePoint(2, 15))))));
        when(projects.requireActive(authentication, projectId)).thenReturn(project);
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));
        when(sourceService.resolveSources(
                        projectId,
                        experimentId,
                        List.of(new ResearchPaperDtos.SourceSelection(
                                ResearchPaperSourceType.SYNTHETIC_MEASUREMENTS, runId))))
                .thenReturn(List.of(source));
        when(drafts.saveAndFlush(any(ResearchPaperDraft.class))).thenAnswer(invocation -> {
            ResearchPaperDraft draft = invocation.getArgument(0);
            draft.onCreate();
            return draft;
        });

        ResearchPaperDtos.Response response = service.create(
                authentication,
                projectId,
                experimentId,
                new ResearchPaperDtos.CreateRequest(List.of(new ResearchPaperDtos.SourceSelection(
                        ResearchPaperSourceType.SYNTHETIC_MEASUREMENTS, runId))));

        assertEquals(1, response.sourceCount());
        assertEquals(runId, response.sourceSnapshots().get(0).runId());
        assertEquals(2, response.sourceSnapshots().get(0).sourceRevision());
        assertTrue(response.manuscriptMarkdown().contains("SYNTHETIC DATA ONLY"));
        assertTrue(response.sourceSnapshots().get(0).tableMarkdown().contains("mean 12.5; min 10; max 15"));
        assertTrue(response.manuscriptMarkdown().contains("No citations were generated."));
        assertTrue(response.manuscriptMarkdown().contains("Not peer-reviewed."));
        verify(revisions).save(any(ResearchPaperRevision.class));
    }

    @Test
    void refusesDraftCreationWhenProjectOwnershipCheckFails() {
        Authentication authentication = mock(Authentication.class);
        UUID projectId = UUID.randomUUID();
        UUID experimentId = UUID.randomUUID();
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND))
                .when(projects).requireActive(authentication, projectId);

        assertThrows(
                ResponseStatusException.class,
                () -> service.create(
                        authentication,
                        projectId,
                        experimentId,
                        new ResearchPaperDtos.CreateRequest(List.of())));
        verify(experiments, never()).findByIdAndProjectId(any(), any());
        verify(drafts, never()).saveAndFlush(any());
    }

    @Test
    void generationUsesTheDraftsPinnedExperimentRevisionAndPreservesReferences() {
        Authentication authentication = mock(Authentication.class);
        UUID projectId = UUID.randomUUID();
        UUID experimentId = UUID.randomUUID();
        UUID draftId = UUID.randomUUID();
        ResearchProject project = mock(ResearchProject.class);
        ExperimentSpecification pinnedSpecification =
                new ExperimentSpecification(ResearchDomain.BIOLOGY, "Old research question", "", "", List.of());
        ExperimentSpecification currentSpecification =
                new ExperimentSpecification(ResearchDomain.BIOLOGY, "New research question", "", "", List.of());
        Experiment experiment = new Experiment(projectId, "Current plan", currentSpecification);
        experiment.update("Current plan", currentSpecification);
        ExperimentRevision pinnedRevision =
                new ExperimentRevision(experimentId, 1, "Pinned plan", pinnedSpecification);
        ResearchPaperDraft draft = new ResearchPaperDraft(
                projectId,
                experimentId,
                1,
                List.of(),
                "Manuscript",
                "## References\n\nManual references stay untouched.\n");
        draft.onCreate();
        when(projects.requireActive(authentication, projectId)).thenReturn(project);
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));
        when(experimentRevisions.findByExperimentIdAndRevisionNumber(experimentId, 1))
                .thenReturn(Optional.of(pinnedRevision));
        when(drafts.findForUpdate(draftId, projectId, experimentId)).thenReturn(Optional.of(draft));
        when(provider.isConfigured()).thenReturn(true);
        when(provider.providerKey()).thenReturn("google-gemini");
        when(provider.modelKey()).thenReturn("test-model");
        when(provider.generate(any())).thenReturn(new ResearchPaperDtos.GeneratedSections(
                "Cautious abstract.",
                "Add verified background.",
                "Interpret only supplied summaries.",
                "Uncertainty was not quantified.",
                "The model has limited scope.",
                "No broader conclusion is supported."));
        when(drafts.saveAndFlush(any(ResearchPaperDraft.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ResearchPaperDtos.Response response = service.generate(
                authentication,
                projectId,
                experimentId,
                draftId,
                new ResearchPaperDtos.GenerateRequest(true));

        ArgumentCaptor<ResearchPaperGenerationProvider.GenerationContext> context =
                ArgumentCaptor.forClass(ResearchPaperGenerationProvider.GenerationContext.class);
        verify(provider).generate(context.capture());
        assertEquals("Pinned plan", context.getValue().experimentTitle());
        assertEquals(1, context.getValue().experimentRevision());
        assertEquals(2, response.revisionNumber());
        assertEquals("google-gemini", response.aiProviderKey());
        assertTrue(response.manuscriptMarkdown().contains("Cautious abstract."));
        assertTrue(response.manuscriptMarkdown().contains("Manual references stay untouched."));
        assertTrue(response.manuscriptMarkdown().contains("AI-assisted prose was generated by"));
    }

    @Test
    void requiresExplicitExternalProcessingConsentBeforeProviderIsCalled() {
        Authentication authentication = mock(Authentication.class);
        UUID projectId = UUID.randomUUID();
        UUID experimentId = UUID.randomUUID();
        UUID draftId = UUID.randomUUID();
        when(projects.requireActive(authentication, projectId)).thenReturn(mock(ResearchProject.class));
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(
                new Experiment(projectId, "Experiment",
                        new ExperimentSpecification(ResearchDomain.OTHER, "Question", "", "", List.of()))));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.generate(
                        authentication,
                        projectId,
                        experimentId,
                        draftId,
                        new ResearchPaperDtos.GenerateRequest(false)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(provider, never()).generate(any());
        verify(drafts, never()).findForUpdate(any(), any(), any());
    }
}
