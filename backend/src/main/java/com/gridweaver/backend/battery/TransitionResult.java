package com.gridweaver.backend.battery;

public record TransitionResult(BatteryState newState, String reason, Double requestedPowerKw) {

}
