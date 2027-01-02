package com.gridweaver.backend.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.ObjectMapper;
import org.springframework.web.socket.TextMessage;
import com.gridweaver.backend.websocket.GridWebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.stereotype.Component;

@Component
public class GridWebSocketBroadcaster {
	private static final Logger logger = LoggerFactory.getLogger(GridWebSocketBroadcaster.class);

	private final ObjectMapper objectMapper = new ObjectMapper();
	private final java.util.Set<WebSocketSession> sessions = java.util.concurrent.ConcurrentHashMap.newKeySet();

	private final java.util.concurrent.atomic.AtomicLong streamVersion = new java.util.concurrent.atomic.AtomicLong(0);

	public void addSession(WebSocketSession session) {
		sessions.add(session);
	}

	public void removeSession(WebSocketSession session) {
		sessions.remove(session);
	}

	public long nextStreamVersion() {
		return streamVersion.incrementAndGet();
	}

	public void broadcast(String type, Object payload) {

		try {
			var message = new GridWebSocketMessage<>("1.0", nextStreamVersion(), type, java.time.Instant.now(),
					payload);

			String json = objectMapper.writeValueAsString(message);

			for (WebSocketSession session : sessions) {
				if (session.isOpen()) {
					try {
						synchronized (session) {
							session.sendMessage(new TextMessage(json));
						}
					} catch (Exception e) {
						logger.warn("Failed to send WebSocket update to session {}", session.getId(), e);
						removeSession(session);
					}
				} else {
					removeSession(session);
				}
			}

		} catch (Exception e) {
			logger.error("Failed to create WebSocket message", e);
		}
	}
}
