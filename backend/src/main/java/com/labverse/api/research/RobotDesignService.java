package com.labverse.api.research;

import jakarta.validation.Validator;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RobotDesignService {
    private final ResearchProjectService projectService;
    private final RobotDesignRepository designs;
    private final RobotDesignRevisionRepository revisions;
    private final RobotArmSimulationRunRepository runs;
    private final RobotArmModel model;
    private final Validator validator;

    public RobotDesignService(
            ResearchProjectService projectService,
            RobotDesignRepository designs,
            RobotDesignRevisionRepository revisions,
            RobotArmSimulationRunRepository runs,
            RobotArmModel model,
            Validator validator) {
        this.projectService = projectService;
        this.designs = designs;
        this.revisions = revisions;
        this.runs = runs;
        this.model = model;
        this.validator = validator;
    }

    @Transactional(readOnly = true)
    public List<RobotDesignDtos.Summary> list(Authentication authentication, UUID projectId) {
        projectService.requireOwned(authentication, projectId);
        return designs.findAllByProjectIdOrderByUpdatedAtDesc(projectId).stream()
                .map(design -> RobotDesignDtos.Summary.from(
                        design,
                        requireRevision(design.getId(), design.getCurrentRevision())))
                .toList();
    }

    @Transactional
    public RobotDesignDtos.Revision create(
            Authentication authentication,
            UUID projectId,
            RobotDesignDtos.SaveRequest request) {
        ResearchProject project = projectService.requireActive(authentication, projectId);
        RobotDesignDtos.SaveRequest normalized = normalizeAndValidate(request);
        RobotDesign design = designs.save(new RobotDesign(project.getId()));
        RobotDesignRevision revision = revisions.save(toRevision(design.getId(), 1, normalized));
        project.touch();
        return RobotDesignDtos.Revision.from(revision);
    }

    @Transactional(readOnly = true)
    public RobotDesignDtos.Revision get(
            Authentication authentication,
            UUID projectId,
            UUID designId,
            Integer revisionNumber) {
        projectService.requireOwned(authentication, projectId);
        RobotDesign design = requireDesign(projectId, designId);
        int selectedRevision = revisionNumber == null ? design.getCurrentRevision() : revisionNumber;
        return RobotDesignDtos.Revision.from(requireRevision(designId, selectedRevision));
    }

    @Transactional
    public RobotDesignDtos.Revision createRevision(
            Authentication authentication,
            UUID projectId,
            UUID designId,
            RobotDesignDtos.SaveRequest request) {
        ResearchProject project = projectService.requireActive(authentication, projectId);
        RobotDesign design = designs.findForUpdateByIdAndProjectId(designId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Robot design not found."));
        RobotDesignDtos.SaveRequest normalized = normalizeAndValidate(request);
        int nextRevision = design.getCurrentRevision() + 1;
        design.advanceRevision(nextRevision);
        designs.saveAndFlush(design);
        RobotDesignRevision revision = revisions.save(toRevision(designId, nextRevision, normalized));
        project.touch();
        return RobotDesignDtos.Revision.from(revision);
    }

    @Transactional(readOnly = true)
    public RobotDesignDtos.History history(
            Authentication authentication,
            UUID projectId,
            UUID designId) {
        projectService.requireOwned(authentication, projectId);
        requireDesign(projectId, designId);
        List<RobotDesignDtos.Revision> history = revisions
                .findAllByDesignIdOrderByRevisionNumberDesc(designId).stream()
                .map(RobotDesignDtos.Revision::from)
                .toList();
        return new RobotDesignDtos.History(history);
    }

    @Transactional
    public RobotDesignDtos.RunResponse simulate(
            Authentication authentication,
            UUID projectId,
            UUID designId,
            int revisionNumber,
            RobotDesignDtos.SimulationRequest request) {
        ResearchProject project = projectService.requireActive(authentication, projectId);
        requireDesign(projectId, designId);
        RobotDesignRevision revision = requireRevision(designId, revisionNumber);
        validateSimulationRequest(request);
        RobotArmModel.Output output = model.simulate(revision.getParameters(), request.parameters());
        RobotArmSimulationRun run = runs.save(new RobotArmSimulationRun(
                designId,
                revisionNumber,
                RobotArmModel.KEY,
                RobotArmModel.VERSION,
                request.parameters(),
                output));
        project.touch();
        return RobotDesignDtos.RunResponse.from(run);
    }

    @Transactional(readOnly = true)
    public List<RobotDesignDtos.RunSummary> runHistory(
            Authentication authentication,
            UUID projectId,
            UUID designId) {
        projectService.requireOwned(authentication, projectId);
        requireDesign(projectId, designId);
        return runs.findAllByDesignIdOrderByCreatedAtDesc(designId).stream()
                .map(RobotDesignDtos.RunSummary::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public RobotDesignDtos.RunResponse getRun(
            Authentication authentication,
            UUID projectId,
            UUID designId,
            UUID runId) {
        projectService.requireOwned(authentication, projectId);
        requireDesign(projectId, designId);
        RobotArmSimulationRun run = runs.findByIdAndDesignId(runId, designId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Robot simulation not found."));
        return RobotDesignDtos.RunResponse.from(run);
    }

    private RobotDesignRevision toRevision(
            UUID designId,
            int revisionNumber,
            RobotDesignDtos.SaveRequest request) {
        return new RobotDesignRevision(
                designId,
                revisionNumber,
                request.title(),
                request.naturalLanguageSpecification(),
                request.parameters(),
                model.assess(request.parameters()),
                RobotArmModel.VERSION,
                request.sourceRepositoryUrl(),
                request.sourceLicense());
    }

    private RobotDesignDtos.SaveRequest normalizeAndValidate(RobotDesignDtos.SaveRequest request) {
        if (request == null || !validator.validate(request).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Robot design details are invalid.");
        }
        RobotArmModel.DesignParameters parameters = request.parameters();
        RobotArmModel.DesignParameters normalizedParameters = new RobotArmModel.DesignParameters(
                parameters.upperArmLengthMm(),
                parameters.forearmLengthMm(),
                parameters.upperArmMassKg(),
                parameters.forearmMassKg(),
                parameters.gripperMassKg(),
                parameters.maxPayloadKg(),
                parameters.gripperOpeningMm(),
                parameters.shoulderRatedTorqueNm(),
                parameters.elbowRatedTorqueNm(),
                parameters.shoulderMinDegrees(),
                parameters.shoulderMaxDegrees(),
                parameters.elbowMinDegrees(),
                parameters.elbowMaxDegrees(),
                parameters.linkMaterial().trim());
        model.assess(normalizedParameters);

        String sourceUrl = normalizeOptional(request.sourceRepositoryUrl());
        String sourceLicense = normalizeOptional(request.sourceLicense());
        validateSource(sourceUrl, sourceLicense);
        return new RobotDesignDtos.SaveRequest(
                request.title().trim(),
                request.naturalLanguageSpecification().trim(),
                normalizedParameters,
                sourceUrl,
                sourceLicense);
    }

    private void validateSimulationRequest(RobotDesignDtos.SimulationRequest request) {
        if (request == null || !validator.validate(request).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Robot simulation details are invalid.");
        }
    }

    private void validateSource(String sourceUrl, String sourceLicense) {
        if (sourceUrl == null) {
            if (sourceLicense != null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Add a source repository URL before specifying its license.");
            }
            return;
        }
        if (sourceLicense == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "A source license is required when importing an open-source design.");
        }
        try {
            URI uri = new URI(sourceUrl);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "A design source must be an absolute HTTPS repository URL.");
            }
        } catch (URISyntaxException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The design source URL is invalid.");
        }
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private RobotDesign requireDesign(UUID projectId, UUID designId) {
        return designs.findByIdAndProjectId(designId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Robot design not found."));
    }

    private RobotDesignRevision requireRevision(UUID designId, int revisionNumber) {
        return revisions.findByDesignIdAndRevisionNumber(designId, revisionNumber)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Robot design revision not found."));
    }
}
