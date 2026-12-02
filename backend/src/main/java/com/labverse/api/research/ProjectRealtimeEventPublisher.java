package com.labverse.api.research;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

@Component
public class ProjectRealtimeEventPublisher {
    private static final Logger logger = LoggerFactory.getLogger(ProjectRealtimeEventPublisher.class);

    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<UUID, Set<WebSocketSession>> subscribers = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, UUID> userBySession = new ConcurrentHashMap<>();

    public ProjectRealtimeEventPublisher(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void subscribe(UUID projectId, WebSocketSession session, UUID userId) {
        userBySession.put(session.getId(), userId);
        subscribers.computeIfAbsent(projectId, ignored -> new CopyOnWriteArraySet<>()).add(session);
    }

    public void unsubscribe(UUID projectId, WebSocketSession session) {
        Set<WebSocketSession> sessions = subscribers.get(projectId);
        if (sessions != null) {
            sessions.remove(session);
            if (sessions.isEmpty()) {
                subscribers.remove(projectId, sessions);
            }
        }
    }

    public void remove(WebSocketSession session) {
        subscribers.forEach((projectId, sessions) -> unsubscribe(projectId, session));
        userBySession.remove(session.getId());
    }

    public void unsubscribeUser(UUID projectId, UUID userId) {
        Set<WebSocketSession> sessions = subscribers.get(projectId);
        if (sessions == null) {
            return;
        }
        sessions.removeIf(session -> userId.equals(userBySession.get(session.getId())));
        if (sessions.isEmpty()) {
            subscribers.remove(projectId, sessions);
        }
    }

    public void publish(ProjectRealtimeEvent event) {
        Set<WebSocketSession> sessions = subscribers.get(event.projectId());
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            logger.error("Could not serialize project collaboration event {}", event.type(), exception);
            return;
        }
        for (WebSocketSession session : sessions) {
            try {
                synchronized (session) {
                    if (session.isOpen()) {
                        session.sendMessage(new TextMessage(payload));
                    }
                }
            } catch (IOException exception) {
                logger.warn("Could not deliver a collaboration event to websocket session {}", session.getId(), exception);
                remove(session);
                try {
                    session.close(CloseStatus.SERVER_ERROR);
                } catch (IOException closeException) {
                    logger.warn("Could not close failed websocket session {}", session.getId(), closeException);
                }
            }
        }
    }
}
