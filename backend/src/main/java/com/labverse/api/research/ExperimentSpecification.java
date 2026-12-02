package com.labverse.api.research;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ExperimentSpecification(
        @NotNull ResearchDomain domain,
        @NotBlank @Size(max = 2000) String researchQuestion,
        @Size(max = 4000) String hypothesis,
        @Size(max = 10000) String methodology,
        @NotNull @Size(max = 32) List<@Valid Variable> variables) {
    public ExperimentSpecification {
        researchQuestion = researchQuestion == null ? null : researchQuestion.trim();
        hypothesis = hypothesis == null ? "" : hypothesis.trim();
        methodology = methodology == null ? "" : methodology.trim();
    }

    public record Variable(
            @NotBlank @Size(max = 100) String name,
            @NotNull VariableRole role,
            @Size(max = 40) String unit,
            @Size(max = 500) String description) {
        public Variable {
            name = name == null ? null : name.trim();
            unit = unit == null ? "" : unit.trim();
            description = description == null ? "" : description.trim();
        }
    }
}
