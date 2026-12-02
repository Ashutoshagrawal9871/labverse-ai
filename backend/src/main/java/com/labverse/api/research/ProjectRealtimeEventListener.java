package com.labverse.api.research;

import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ProjectRealtimeEventListener {
    private final ProjectRealtimeEventPublisher publisher;

    public ProjectRealtimeEventListener(ProjectRealtimeEventPublisher publisher) {
        this.publisher = publisher;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishAfterCommit(ProjectRealtimeEvent event) {
        if (event.type().equals("collaboration.member.removed")
                && event.data() instanceof Map<?, ?> data
                && data.get("userId") instanceof UUID userId) {
            publisher.unsubscribeUser(event.projectId(), userId);
        }
        publisher.publish(event);
    }
}
