package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.validation.Validation;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

class RobotDesignServiceTest {
    private final ResearchProjectService projects = mock(ResearchProjectService.class);
    private final RobotDesignRepository designs = mock(RobotDesignRepository.class);
    private final RobotDesignRevisionRepository revisions = mock(RobotDesignRevisionRepository.class);
    private final RobotArmSimulationRunRepository runs = mock(RobotArmSimulationRunRepository.class);
    private final Authentication authentication = mock(Authentication.class);
    private final UUID projectId = UUID.randomUUID();
    private final RobotArmModel model = new RobotArmModel();
    private final RobotDesignService service = new RobotDesignService(
            projects,
            designs,
            revisions,
            runs,
            model,
            Validation.buildDefaultValidatorFactory().getValidator());

    @Test
    void createsPrivateDesignAtRevisionOne() {
        ResearchProject project = mock(ResearchProject.class);
        when(project.getId()).thenReturn(projectId);
        when(projects.requireEditor(authentication, projectId)).thenReturn(project);
        when(designs.save(any(RobotDesign.class))).thenAnswer(invocation -> {
            RobotDesign design = invocation.getArgument(0);
            design.onCreate();
            return design;
        });
        when(revisions.save(any(RobotDesignRevision.class))).thenAnswer(invocation -> {
            RobotDesignRevision revision = invocation.getArgument(0);
            revision.onCreate();
            return revision;
        });

        RobotDesignDtos.Revision response = service.create(authentication, projectId, request());

        assertEquals(1, response.revisionNumber());
        assertEquals("Lab arm", response.title());
        assertEquals("Aluminum", response.parameters().linkMaterial());
        assertEquals("https://github.com/example/arm", response.sourceRepositoryUrl());
        assertEquals("CERN-OHL-S-2.0", response.sourceLicense());
        assertEquals(RobotArmModel.VERSION, response.feasibilityModelVersion());
        verify(project).touch();
        verify(projects).requireEditor(authentication, projectId);
    }

    @Test
    void eachSavedEditCreatesAnImmutableNextRevision() {
        RobotDesign design = design();
        UUID designId = design.getId();
        ResearchProject project = mock(ResearchProject.class);
        when(projects.requireEditor(authentication, projectId)).thenReturn(project);
        when(designs.findForUpdateByIdAndProjectId(designId, projectId)).thenReturn(Optional.of(design));
        when(designs.saveAndFlush(design)).thenReturn(design);
        when(revisions.save(any(RobotDesignRevision.class))).thenAnswer(invocation -> {
            RobotDesignRevision revision = invocation.getArgument(0);
            revision.onCreate();
            return revision;
        });

        RobotDesignDtos.Revision response = service.createRevision(authentication, projectId, designId, request());

        assertEquals(2, response.revisionNumber());
        assertEquals(2, design.getCurrentRevision());
        verify(designs).findForUpdateByIdAndProjectId(designId, projectId);
        verify(project).touch();
    }

    @Test
    void savedSimulationRecordsTheSelectedDesignRevision() {
        RobotDesign design = design();
        UUID designId = design.getId();
        RobotDesignRevision revision = revision(2, designId);
        ResearchProject project = mock(ResearchProject.class);
        when(projects.requireRunner(authentication, projectId)).thenReturn(project);
        when(designs.findByIdAndProjectId(designId, projectId)).thenReturn(Optional.of(design));
        when(revisions.findByDesignIdAndRevisionNumber(designId, 2)).thenReturn(Optional.of(revision));
        when(runs.save(any(RobotArmSimulationRun.class))).thenAnswer(invocation -> {
            RobotArmSimulationRun run = invocation.getArgument(0);
            run.onCreate();
            return run;
        });

        RobotDesignDtos.RunResponse response = service.simulate(
                authentication,
                projectId,
                designId,
                2,
                new RobotDesignDtos.SimulationRequest(new RobotArmModel.SimulationRequest(
                        new RobotArmModel.Point(350.0, 150.0),
                        new RobotArmModel.Point(450.0, 100.0),
                        0.2,
                        4.0,
                        21)));

        assertEquals(2, response.designRevision());
        assertEquals(RobotArmModel.KEY, response.modelKey());
        assertEquals(RobotArmModel.VERSION, response.modelVersion());
        assertEquals(21, response.results().samples().size());
        verify(project).touch();
    }

    @Test
    void rejectsUnlicensedAndNonHttpsOpenSourceReferences() {
        RobotDesignDtos.SaveRequest withoutLicense = new RobotDesignDtos.SaveRequest(
                "Lab arm", "A compact lab arm for small containers.", designParameters(),
                "https://github.com/example/arm", null);
        when(projects.requireEditor(authentication, projectId)).thenReturn(mock(ResearchProject.class));

        ResponseStatusException noLicense = assertThrows(
                ResponseStatusException.class,
                () -> service.create(authentication, projectId, withoutLicense));
        assertEquals(HttpStatus.BAD_REQUEST, noLicense.getStatusCode());

        RobotDesignDtos.SaveRequest unsafeUrl = new RobotDesignDtos.SaveRequest(
                "Lab arm", "A compact lab arm for small containers.", designParameters(),
                "javascript:alert(1)", "MIT");
        ResponseStatusException invalidUrl = assertThrows(
                ResponseStatusException.class,
                () -> service.create(authentication, projectId, unsafeUrl));
        assertEquals(HttpStatus.BAD_REQUEST, invalidUrl.getStatusCode());
        verify(designs, never()).save(any(RobotDesign.class));
    }

    @Test
    void archivedProjectsCannotCreateOrSimulateRobotDesigns() {
        when(projects.requireEditor(authentication, projectId)).thenThrow(
                new ResponseStatusException(HttpStatus.CONFLICT, "Archived projects are read-only."));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(authentication, projectId, request()));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(designs, never()).save(any(RobotDesign.class));
    }

    private RobotDesignDtos.SaveRequest request() {
        return new RobotDesignDtos.SaveRequest(
                " Lab arm ",
                "A compact desktop robot arm for picking small laboratory containers.",
                designParameters(),
                "https://github.com/example/arm",
                "CERN-OHL-S-2.0");
    }

    private RobotArmModel.DesignParameters designParameters() {
        return new RobotArmModel.DesignParameters(
                400.0, 300.0, 1.2, 0.8, 0.2, 0.5, 80.0, 25.0, 12.0,
                -120.0, 120.0, 0.0, 150.0, " Aluminum ");
    }

    private RobotDesign design() {
        RobotDesign design = new RobotDesign(projectId);
        design.onCreate();
        return design;
    }

    private RobotDesignRevision revision(int number, UUID designId) {
        RobotDesignRevision revision = new RobotDesignRevision(
                designId,
                number,
                "Lab arm",
                "A compact desktop robot arm.",
                designParameters(),
                model.assess(designParameters()),
                RobotArmModel.VERSION,
                null,
                null);
        revision.onCreate();
        return revision;
    }
}
