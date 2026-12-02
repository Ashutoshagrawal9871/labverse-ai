package com.labverse.api.research;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.labverse.api.user.AuthenticatedUserService;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

class ProjectCollaborationWebSocketHandlerTest {
    @Test
    void rejectsNonObjectMessagesWithoutAttemptingProjectAccess() throws Exception {
        ResearchProjectService projects = mock(ResearchProjectService.class);
        ProjectRealtimeEventPublisher publisher = mock(ProjectRealtimeEventPublisher.class);
        AuthenticatedUserService authenticatedUsers = mock(AuthenticatedUserService.class);
        WebSocketSession session = mock(WebSocketSession.class);
        ProjectCollaborationWebSocketHandler handler = new ProjectCollaborationWebSocketHandler(
                new ObjectMapper(), projects, publisher, authenticatedUsers);

        handler.handleTextMessage(session, new TextMessage("null"));

        verify(session).sendMessage(any(TextMessage.class));
        verify(projects, never()).requireOwned(any(), any());
        verify(publisher, never()).subscribe(any(), any(), any());
    }
}
