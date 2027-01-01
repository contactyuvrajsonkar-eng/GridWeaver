package com.gridweaver.backend.battery;
import java.util.UUID;
import java.time.Instant;

public record TransitionRecord(long sequence,UUID transitionId,String eventId,String deviceId,String regionId,BatteryState previousState,BatteryState newState,String reason,Instant processedAt) {

}
