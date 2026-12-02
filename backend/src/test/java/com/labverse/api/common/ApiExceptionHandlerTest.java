package com.labverse.api.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ApiExceptionHandlerTest {
    @Test
    void exposesSafeApplicationStatusReasonsToApiClients() {
        var response = new ApiExceptionHandler().requestFailure(
                new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Set GEMINI_API_KEY on the backend."));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("Set GEMINI_API_KEY on the backend.", response.getBody().get("message"));
    }
}
