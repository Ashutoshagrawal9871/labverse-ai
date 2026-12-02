package com.labverse.api.research;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.labverse.api.user.AuthenticatedUserService;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class ProjectCollaborationWebSocketHandler extends TextWebSocketHandler {
    private final ObjectMapper objectMapper;
    private final ResearchProjectService projects;
    private final ProjectRealtimeEventPublisher publisher;
    private final AuthenticatedUserService authenticatedUsers;

    public ProjectCollaborationWebSocketHandler(
            ObjectMapper objectMapper,
            ResearchProjectService projects,
            ProjectRealtimeEventPublisher publisher,
            AuthenticatedUserService authenticatedUsers) {
        this.objectMapper = objectMapper;
        this.projects = projects;
        this.publisher = publisher;
        this.authenticatedUsers = authenticatedUsers;
    }

    @Override
    public void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        JsonNode request;
        try {
            request = objectMapper.readTree(message.getPayload());
        } catch (JsonProcessingException exception) {
            sendError(session, "Invalid websocket message.");
            return;
        }
        if (request == null || !request.isObject()) {
            sendError(session, "Invalid websocket message.");
            return;
        }

        String action = request.path("action").asText();
        UUID projectId;
        try {
            projectId = UUID.fromString(request.path("projectId").asText());
        } catch (IllegalArgumentException exception) {
            sendError(session, "A valid project id is required.");
            return;
        }

        if (action.equals("subscribe")) {
            Authentication authentication = authentication(session);
            if (authentication == null) {
                sendError(session, "Sign in to subscribe to project updates.");
                return;
            }
            try {
                projects.requireOwned(authentication, projectId);
            } catch (ResponseStatusException exception) {
                sendError(session, "You do not have access to that project.");
                return;
            }
            publisher.subscribe(projectId, session, authenticatedUsers.requireUser(authentication).getId());
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(
                    Map.of("type", "subscribed", "projectId", projectId))));
        } else if (action.equals("unsubscribe")) {
            publisher.unsubscribe(projectId, session);
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(
                    Map.of("type", "unsubscribed", "projectId", projectId))));
        } else {
            sendError(session, "Unsupported websocket action.");
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        publisher.remove(session);
    }

    private Authentication authentication(WebSocketSession session) {
        return session.getPrincipal() instanceof Authentication authentication ? authentication : null;
    }

    private void sendError(WebSocketSession session, String message) throws IOException {
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(
                Map.of("type", "error", "message", message))));
    }
}
