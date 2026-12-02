package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class GeminiResearchPaperProviderTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final GeminiResearchPaperProvider provider = new GeminiResearchPaperProvider(
            "test-key",
            "test-model",
            RestClient.builder().baseUrl("https://example.invalid").build(),
            objectMapper);

    @Test
    void generationContextContainsSummariesButNotRawTablesFiguresOrRunIdentifiers() {
        UUID runId = UUID.randomUUID();
        ResearchPaperDtos.SourceSnapshot source = new ResearchPaperDtos.SourceSnapshot(
                ResearchPaperSourceType.SYNTHETIC_MEASUREMENTS,
                runId,
                "Synthetic run",
                1,
                "google-gemini",
                "test-model",
                null,
                "1",
                true,
                null,
                "Summary only",
                "RAW_OBSERVATION_SENTINEL: 987654",
                new ResearchPaperDtos.FigureData(
                        "Figure",
                        "x",
                        "y",
                        List.of(new ResearchPaperDtos.FigureSeries(
                                "Raw values",
                                List.of(new ResearchPaperDtos.FigurePoint(1, 987654))))));
        ResearchPaperGenerationProvider.GenerationContext context =
                new ResearchPaperGenerationProvider.GenerationContext(
                        "Experiment",
                        1,
                        new ExperimentSpecification(ResearchDomain.OTHER, "Question", "", "", List.of()),
                        List.of(source));

        String request = provider.createRequest(context).toString();

        assertTrue(request.contains("Summary only"));
        assertFalse(request.contains("RAW_OBSERVATION_SENTINEL"));
        assertFalse(request.contains("987654"));
        assertFalse(request.contains(runId.toString()));
    }

    @Test
    void acceptsStructuredProseWithoutCitations() throws Exception {
        String text = """
                {"abstractText":"A cautious abstract.","introduction":"Add verified background.",
                "discussion":"Interpret within the model.","uncertainty":"Uncertainty was not quantified.",
                "limitations":"The simulation has limited scope.","conclusion":"No broad conclusion is supported."}
                """;
        String response = objectMapper.writeValueAsString(objectMapper.readTree("""
                {"candidates":[{"finishReason":"STOP","content":{"parts":[{"text":%s}]}}]}
                """.formatted(objectMapper.writeValueAsString(text))));

        ResearchPaperDtos.GeneratedSections generated = provider.parseResponse(objectMapper.readTree(response));

        assertEquals("A cautious abstract.", generated.abstractText());
    }

    @Test
    void rejectsGeneratedCitationsAndLinks() throws Exception {
        String text = """
                {"abstractText":"A claim based on reference [1].","introduction":"Add verified background.",
                "discussion":"Interpret within the model.","uncertainty":"Uncertainty was not quantified.",
                "limitations":"The simulation has limited scope.","conclusion":"No broad conclusion is supported."}
                """;
        String response = objectMapper.writeValueAsString(objectMapper.readTree("""
                {"candidates":[{"finishReason":"STOP","content":{"parts":[{"text":%s}]}}]}
                """.formatted(objectMapper.writeValueAsString(text))));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> provider.parseResponse(objectMapper.readTree(response)));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
    }

    @Test
    void rejectsAuthorYearCitationsInGeneratedProse() throws Exception {
        String text = """
                {"abstractText":"Prior work by Smith et al. (2020) supports this.",
                "introduction":"Add verified background.","discussion":"Interpret within the model.",
                "uncertainty":"Uncertainty was not quantified.","limitations":"The simulation has limited scope.",
                "conclusion":"No broader conclusion is supported."}
                """;
        String response = objectMapper.writeValueAsString(objectMapper.readTree("""
                {"candidates":[{"finishReason":"STOP","content":{"parts":[{"text":%s}]}}]}
                """.formatted(objectMapper.writeValueAsString(text))));

        assertThrows(
                ResponseStatusException.class,
                () -> provider.parseResponse(objectMapper.readTree(response)));
    }

    @Test
    void rejectsParentheticalAuthorYearCitationsInGeneratedProse() throws Exception {
        String text = """
                {"abstractText":"Smith (2020) reports this result.",
                "introduction":"Add verified background.","discussion":"Interpret within the model.",
                "uncertainty":"Uncertainty was not quantified.","limitations":"The simulation has limited scope.",
                "conclusion":"No broader conclusion is supported."}
                """;
        String response = objectMapper.writeValueAsString(objectMapper.readTree("""
                {"candidates":[{"finishReason":"STOP","content":{"parts":[{"text":%s}]}}]}
                """.formatted(objectMapper.writeValueAsString(text))));

        assertThrows(
                ResponseStatusException.class,
                () -> provider.parseResponse(objectMapper.readTree(response)));
    }
}
