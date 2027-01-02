package com.gridweaver.backend.api;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record NodeView(String deviceId, String deviceType, String regionId,
		@JsonInclude(JsonInclude.Include.ALWAYS) Double latitude,
		@JsonInclude(JsonInclude.Include.ALWAYS) Double longitude, String connectionStatus, String batteryState,
		Integer lastSequence, String lastObservedAt, Double generationKw, Double demandKw, Double batterySocPct,
		Double batteryPowerKw, Boolean fault) {
}
