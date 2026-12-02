package com.labverse.api.config;

import com.labverse.api.research.ProjectCollaborationWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.support.HttpSessionHandshakeInterceptor;

@Configuration
@EnableWebSocket
public class ProjectWebSocketConfig implements WebSocketConfigurer {
    private final ProjectCollaborationWebSocketHandler handler;

    public ProjectWebSocketConfig(ProjectCollaborationWebSocketHandler handler) {
        this.handler = handler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws")
                .addInterceptors(new HttpSessionHandshakeInterceptor());
    }
}
