package com.labverse.api.research;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

class ProjectRealtimeEventListenerTest {
    @Test
    void removedCollaboratorNoLongerReceivesProjectEvents() throws Exception {
        UUID projectId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn("collaborator-session");
        when(session.isOpen()).thenReturn(true);

        ProjectRealtimeEventPublisher publisher = new ProjectRealtimeEventPublisher(new ObjectMapper());
        publisher.subscribe(projectId, session, userId);
        ProjectRealtimeEventListener listener = new ProjectRealtimeEventListener(publisher);

        listener.publishAfterCommit(new ProjectRealtimeEvent(
                projectId, "collaboration.member.removed", Map.of("userId", userId)));

        verify(session, never()).sendMessage(any(TextMessage.class));
    }
}
