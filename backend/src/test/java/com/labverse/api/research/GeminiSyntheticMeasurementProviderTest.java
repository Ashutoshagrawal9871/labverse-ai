package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class GeminiSyntheticMeasurementProviderTest {
    private static final String API_BASE_URL = "https://generativelanguage.googleapis.com";
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void requestsJsonAndMapsTheGeminiResponseToExperimentColumns() throws Exception {
        RestClient.Builder builder = RestClient.builder().baseUrl(API_BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ObjectNode response = objectMapper.createObjectNode();
        ObjectNode candidate = response.putArray("candidates").addObject();
        candidate.put("finishReason", "STOP");
        candidate.putObject("content")
                .putArray("parts")
                .addObject()
                .put("text", "{\"observations\":[[\"21.5\"],[\"24.0\"]]}");
        server.expect(requestTo(API_BASE_URL + "/v1beta/models/gemini-3.8-flash:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-gemini-key"))
                .andExpect(jsonPath("$.store").value(false))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andExpect(jsonPath("$.generationConfig.responseJsonSchema.properties.observations.type")
                        .value("array"))
                .andRespond(withSuccess(objectMapper.writeValueAsString(response), MediaType.APPLICATION_JSON));
        GeminiSyntheticMeasurementProvider provider = new GeminiSyntheticMeasurementProvider(
                "test-gemini-key", "gemini-3.8-flash", builder.build(), objectMapper);
        ExperimentSpecification.Variable variable =
                new ExperimentSpecification.Variable("Temperature", VariableRole.INDEPENDENT, "°C", "");
        ExperimentSpecification specification = new ExperimentSpecification(
                ResearchDomain.CHEMISTRY, "Temperature effect", "", "", List.of(variable));

        SyntheticMeasurementProvider.GeneratedDataset dataset = provider.generate(
                new SyntheticMeasurementProvider.GenerationContext("Reaction", 3, specification, 2));

        assertTrue(provider.isConfigured());
        assertEquals(List.of(variable), dataset.variables());
        assertEquals(List.of(List.of("21.5"), List.of("24.0")), dataset.observations());
        server.verify();
    }

    @Test
    void refusesToCallGeminiWhenTheBackendKeyIsMissing() {
        GeminiSyntheticMeasurementProvider provider = new GeminiSyntheticMeasurementProvider(
                "", "gemini-3.8-flash", RestClient.builder().build(), objectMapper);
        ExperimentSpecification specification = new ExperimentSpecification(
                ResearchDomain.BIOLOGY, "Population growth", "", "", List.of());

        assertFalse(provider.isConfigured());
        assertThrows(
                ResponseStatusException.class,
                () -> provider.generate(
                        new SyntheticMeasurementProvider.GenerationContext("Growth", 1, specification, 1)));
    }

    @Test
    void reportsOnlyTheUpstreamStatusForUnexpectedGeminiErrors() {
        RestClient.Builder builder = RestClient.builder().baseUrl(API_BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(API_BASE_URL + "/v1beta/models/gemini-3.8-flash:generateContent"))
                .andRespond(withBadRequest().body("{\"error\":{\"message\":\"private provider details\"}}"));
        GeminiSyntheticMeasurementProvider provider = new GeminiSyntheticMeasurementProvider(
                "test-gemini-key", "gemini-3.8-flash", builder.build(), objectMapper);
        ExperimentSpecification specification = new ExperimentSpecification(
                ResearchDomain.PHYSICS,
                "Wingbeat frequency and lift",
                "",
                "",
                List.of(new ExperimentSpecification.Variable("Lift", VariableRole.DEPENDENT, "N", "")));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> provider.generate(
                        new SyntheticMeasurementProvider.GenerationContext("Robotic butterfly", 3, specification, 20)));

        assertEquals(502, exception.getStatusCode().value());
        assertTrue(exception.getReason().contains("HTTP 400"));
        assertFalse(exception.getReason().contains("private provider details"));
        server.verify();
    }
}
