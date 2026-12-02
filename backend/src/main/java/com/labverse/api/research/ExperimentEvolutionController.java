package com.labverse.api.research;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/evolution")
public class ExperimentEvolutionController {
    private final ExperimentEvolutionService evolution;

    public ExperimentEvolutionController(ExperimentEvolutionService evolution) {
        this.evolution = evolution;
    }

    @GetMapping("/availability")
    public ExperimentEvolutionDtos.Availability availability() {
        return evolution.availability();
    }

    @GetMapping("/history")
    public ExperimentEvolutionDtos.History history(
            Authentication authentication, @PathVariable UUID projectId) {
        return evolution.history(authentication, projectId);
    }

    @GetMapping("/recommendations")
    public ExperimentEvolutionDtos.Recommendations recommendations(
            Authentication authentication, @PathVariable UUID projectId) {
        return evolution.listRecommendations(authentication, projectId);
    }

    @PostMapping("/recommendations")
    public ExperimentEvolutionDtos.Recommendations generateRecommendations(
            Authentication authentication,
            @PathVariable UUID projectId,
            @Valid @RequestBody ExperimentEvolutionDtos.GenerateRequest request) {
        return evolution.generateRecommendations(authentication, projectId, request);
    }

    @PostMapping("/recommendations/{recommendationId}/approve")
    public ExperimentEvolutionDtos.Recommendation approve(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID recommendationId) {
        return evolution.approve(authentication, projectId, recommendationId);
    }

    @PostMapping("/recommendations/{recommendationId}/dismiss")
    public ExperimentEvolutionDtos.Recommendation dismiss(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID recommendationId) {
        return evolution.dismiss(authentication, projectId, recommendationId);
    }

    @PostMapping("/branches")
    public ExperimentEvolutionDtos.BranchResponse branch(
            Authentication authentication,
            @PathVariable UUID projectId,
            @Valid @RequestBody ExperimentEvolutionDtos.BranchRequest request) {
        return evolution.branch(authentication, projectId, request.sourceExperimentId(), request);
    }

    @PostMapping("/comparisons")
    public ExperimentEvolutionDtos.Comparison compare(
            Authentication authentication,
            @PathVariable UUID projectId,
            @Valid @RequestBody ExperimentEvolutionDtos.ComparisonRequest request) {
        return evolution.compare(authentication, projectId, request);
    }
}
