package com.gridweaver.backend.websocket;
import org.springframework.web.socket.CloseStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.gridweaver.backend.snapshot.SnapshotService;

import tools.jackson.databind.ObjectMapper;

@Component
public class GridWebSocketHandler extends TextWebSocketHandler {
	private final SnapshotService snapshotService;
	private final ObjectMapper objectMapper = new ObjectMapper();
	private final GridWebSocketBroadcaster broadcaster;

	public GridWebSocketHandler(SnapshotService snapshotService, GridWebSocketBroadcaster broadcaster) {
		this.snapshotService = snapshotService;
		this.broadcaster = broadcaster;
	}

	@Override
	public void afterConnectionEstablished(WebSocketSession session) throws Exception {

		broadcaster.addSession(session);
		var snapshot = snapshotService.getSnapshot();

		var message = new GridWebSocketMessage<>("1.0", broadcaster.nextStreamVersion(), "SNAPSHOT",
				java.time.Instant.now(), snapshot);

		String json = objectMapper.writeValueAsString(message);
		session.sendMessage(new TextMessage(json));
	}

	@Override
	public void afterConnectionClosed(WebSocketSession session, org.springframework.web.socket.CloseStatus status)
			throws Exception {
		broadcaster.removeSession(session);
	}
	@Override
	public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
	    broadcaster.removeSession(session);
	}
}
