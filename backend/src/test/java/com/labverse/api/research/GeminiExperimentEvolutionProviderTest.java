package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class GeminiExperimentEvolutionProviderTest {
    private static final String API_BASE_URL = "https://generativelanguage.googleapis.com";
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void sendsBoundedProjectSummaryAndParsesFollowUpSpecification() throws Exception {
        RestClient.Builder builder = RestClient.builder().baseUrl(API_BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ObjectNode response = objectMapper.createObjectNode();
        response.putArray("candidates").addObject()
                .put("finishReason", "STOP")
                .putObject("content")
                .putArray("parts")
                .addObject()
                .put("text", """
                        {"recommendations":[{"sourceExperimentIndex":0,"title":"Test a second temperature",
                        "rationale":"The current plan studies one temperature.","specification":{
                        "domain":"CHEMISTRY","researchQuestion":"Does the second temperature change output?",
                        "hypothesis":"Higher temperature changes the output.","methodology":"Compare two temperatures.",
                        "variables":[{"name":"Temperature","role":"INDEPENDENT","unit":"°C","description":""},
                        {"name":"Yield","role":"DEPENDENT","unit":"g","description":""}]}}]}
                        """);
        UUID experimentId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();
        server.expect(requestTo(API_BASE_URL + "/v1beta/models/gemini-3.8-flash:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-gemini-key"))
                .andExpect(jsonPath("$.store").value(false))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("Reaction")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(not(containsString(experimentId.toString()))))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("21.5")))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(not(containsString(runId.toString()))))
                .andRespond(withSuccess(objectMapper.writeValueAsString(response), MediaType.APPLICATION_JSON));
        GeminiExperimentEvolutionProvider provider = new GeminiExperimentEvolutionProvider(
                "test-gemini-key", "gemini-3.8-flash", builder.build(), objectMapper);
        ExperimentSpecification source = new ExperimentSpecification(
                ResearchDomain.CHEMISTRY,
                "Does temperature affect reaction output?",
                "",
                "",
                List.of(new ExperimentSpecification.Variable(
                        "Temperature", VariableRole.INDEPENDENT, "°C", "")));
        ExperimentEvolutionDtos.History history = new ExperimentEvolutionDtos.History(
                List.of(new ExperimentEvolutionDtos.ExperimentSummary(
                        experimentId,
                        "Reaction",
                        2,
                        source,
                        Instant.parse("2026-01-01T00:00:00Z"),
                        List.of(new ExperimentEvolutionDtos.MeasurementSummary(
                                runId,
                                2,
                                Instant.parse("2026-01-01T00:00:00Z"),
                                2,
                                List.of(new ExperimentEvolutionDtos.VariableMean("Temperature", "°C", 21.5)))))),
                List.of(),
                false);

        List<ExperimentEvolutionProvider.Suggestion> suggestions = provider.suggest(history);

        assertEquals(1, suggestions.size());
        assertEquals(0, suggestions.get(0).sourceExperimentIndex());
        assertEquals("Does the second temperature change output?", suggestions.get(0).specification().researchQuestion());
        assertEquals(2, suggestions.get(0).specification().variables().size());
        server.verify();
    }

    @Test
    void refusesToCallGeminiWithoutAnApiKey() {
        GeminiExperimentEvolutionProvider provider = new GeminiExperimentEvolutionProvider(
                "", "gemini-3.8-flash", RestClient.builder().build(), objectMapper);
        ExperimentEvolutionDtos.History history = new ExperimentEvolutionDtos.History(List.of(), List.of(), false);

        assertThrows(ResponseStatusException.class, () -> provider.suggest(history));
    }
}
