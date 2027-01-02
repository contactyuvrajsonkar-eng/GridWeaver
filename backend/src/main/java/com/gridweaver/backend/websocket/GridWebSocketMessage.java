package com.gridweaver.backend.websocket;
import java.time.Instant;
public record GridWebSocketMessage<T>( String schemaVersion,
        long streamVersion,
        String type,
        Instant generatedAt,
        T payload) {

}
