package com.gridweaver.backend.telemetry;

public record TelemetryEvent(String deviceId, String eventId,String observedAt,String deviceType,String schemaVersion,String regionId,Integer sequence,Boolean fault,Double generationKw,Double demandKw,Integer batterySocPct,Double batteryPowerKw) {
	

}
