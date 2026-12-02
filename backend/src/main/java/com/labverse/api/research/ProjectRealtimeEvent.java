package com.labverse.api.research;

import java.util.UUID;

public record ProjectRealtimeEvent(UUID projectId, String type, Object data) {
}
