package com.gridweaver.backend.websocket;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import com.gridweaver.backend.websocket.GridWebSocketHandler;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
	private final GridWebSocketHandler gridWebSocketHandler;

	public WebSocketConfig(GridWebSocketHandler gridWebSocketHandler) {
		this.gridWebSocketHandler = gridWebSocketHandler;
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(gridWebSocketHandler, "/ws/grid");
	}
}
