package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.validation.Validation;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

class SyntheticMeasurementGenerationServiceTest {
    private final ResearchProjectService projects = mock(ResearchProjectService.class);
    private final ExperimentRepository experiments = mock(ExperimentRepository.class);
    private final SyntheticMeasurementRunRepository runs = mock(SyntheticMeasurementRunRepository.class);
    private final SyntheticMeasurementRunPersistence persistence = mock(SyntheticMeasurementRunPersistence.class);
    private final Experiment experiment = mock(Experiment.class);
    private final Authentication authentication = mock(Authentication.class);
    private final UUID projectId = UUID.randomUUID();
    private final UUID experimentId = UUID.randomUUID();
    private final ExperimentSpecification.Variable variable =
            new ExperimentSpecification.Variable("Temperature", VariableRole.INDEPENDENT, "°C", "");
    private final ExperimentSpecification specification = new ExperimentSpecification(
            ResearchDomain.CHEMISTRY, "How does temperature affect the reaction?", "", "", List.of(variable));

    @Test
    void reportsUnavailableWhenNoProviderAdapterIsInstalled() {
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));

        MeasurementGenerationDtos.Availability result = service(List.of()).availability(
                authentication, projectId, experimentId);

        assertFalse(result.available());
    }

    @Test
    void reportsUnavailableWhenGeminiHasNoApiKey() {
        SyntheticMeasurementProvider provider = mock(SyntheticMeasurementProvider.class);
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));

        MeasurementGenerationDtos.Availability result = service(List.of(provider)).availability(
                authentication, projectId, experimentId);

        assertFalse(result.available());
        assertTrue(result.message().contains("GEMINI_API_KEY"));
    }

    @Test
    void refusesToGenerateInsteadOfReturningFakeResultsWithoutAProvider() {
        when(projects.requireActive(authentication, projectId)).thenReturn(mock(ResearchProject.class));
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service(List.of()).run(
                        authentication, projectId, experimentId, new MeasurementGenerationDtos.RunRequest(3, false)));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
        verify(persistence, never()).save(
                any(), any(), any(), anyInt(), any(), any(), any(), any(), any());
    }

    @Test
    void savesProviderOutputAgainstTheExperimentRevisionAsSyntheticData() {
        ResearchProject project = mock(ResearchProject.class);
        SyntheticMeasurementProvider provider = mock(SyntheticMeasurementProvider.class);
        SyntheticMeasurementProvider.GeneratedDataset dataset =
                new SyntheticMeasurementProvider.GeneratedDataset(
                        List.of(variable), List.of(List.of("21.5"), List.of("24.0")));
        MeasurementGenerationDtos.RunRequest request = new MeasurementGenerationDtos.RunRequest(2, false);
        MeasurementGenerationDtos.Response saved = new MeasurementGenerationDtos.Response(
                UUID.randomUUID(),
                experimentId,
                7,
                "provider-neutral-test",
                "test-model",
                "1",
                request,
                dataset,
                true,
                MeasurementGenerationDtos.SYNTHETIC_DATA_WARNING,
                Instant.now());
        when(projects.requireActive(authentication, projectId)).thenReturn(project);
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));
        when(experiment.getId()).thenReturn(experimentId);
        when(experiment.getTitle()).thenReturn("Temperature response");
        when(experiment.getCurrentRevision()).thenReturn(7);
        when(experiment.getSpecification()).thenReturn(specification);
        when(provider.isConfigured()).thenReturn(true);
        when(provider.providerKey()).thenReturn("provider-neutral-test");
        when(provider.modelKey()).thenReturn("test-model");
        when(provider.adapterVersion()).thenReturn("1");
        when(provider.generate(any())).thenReturn(dataset);
        when(persistence.save(
                        eq(authentication),
                        eq(projectId),
                        eq(experimentId),
                        eq(7),
                        eq("provider-neutral-test"),
                        eq("test-model"),
                        eq("1"),
                        eq(request),
                        eq(dataset)))
                .thenReturn(saved);

        MeasurementGenerationDtos.Response response =
                service(List.of(provider)).run(authentication, projectId, experimentId, request);

        assertTrue(response.synthetic());
        assertEquals(MeasurementGenerationDtos.SYNTHETIC_DATA_WARNING, response.warning());
        assertEquals(7, response.experimentRevision());
        verify(provider).generate(new SyntheticMeasurementProvider.GenerationContext(
                "Temperature response", 7, specification, 2));
        verify(persistence).save(
                authentication, projectId, experimentId, 7, "provider-neutral-test", "test-model", "1",
                request, dataset);
    }

    @Test
    void requiresConsentBeforeSendingExperimentDetailsToAnExternalProvider() {
        SyntheticMeasurementProvider provider = mock(SyntheticMeasurementProvider.class);
        when(projects.requireActive(authentication, projectId)).thenReturn(mock(ResearchProject.class));
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));
        when(experiment.getSpecification()).thenReturn(specification);
        when(provider.isConfigured()).thenReturn(true);
        when(provider.requiresExternalProcessingConsent()).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service(List.of(provider)).run(
                        authentication, projectId, experimentId, new MeasurementGenerationDtos.RunRequest(2, false)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(provider, never()).generate(any());
    }

    @Test
    void rejectsMalformedProviderOutputWithoutPersistingIt() {
        SyntheticMeasurementProvider provider = mock(SyntheticMeasurementProvider.class);
        when(projects.requireActive(authentication, projectId)).thenReturn(mock(ResearchProject.class));
        when(experiments.findByIdAndProjectId(experimentId, projectId)).thenReturn(Optional.of(experiment));
        when(experiment.getTitle()).thenReturn("Temperature response");
        when(experiment.getCurrentRevision()).thenReturn(7);
        when(experiment.getSpecification()).thenReturn(specification);
        when(provider.isConfigured()).thenReturn(true);
        when(provider.providerKey()).thenReturn("provider-neutral-test");
        when(provider.modelKey()).thenReturn("test-model");
        when(provider.adapterVersion()).thenReturn("1");
        when(provider.generate(any())).thenReturn(new SyntheticMeasurementProvider.GeneratedDataset(
                List.of(variable), List.of(List.of("21.5"))));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service(List.of(provider)).run(
                        authentication, projectId, experimentId, new MeasurementGenerationDtos.RunRequest(2, false)));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
        verify(persistence, never()).save(
                any(), any(), any(), anyInt(), any(), any(), any(), any(), any());
    }

    private SyntheticMeasurementGenerationService service(List<SyntheticMeasurementProvider> providers) {
        return new SyntheticMeasurementGenerationService(
                projects,
                experiments,
                runs,
                persistence,
                providers,
                Validation.buildDefaultValidatorFactory().getValidator());
    }
}
