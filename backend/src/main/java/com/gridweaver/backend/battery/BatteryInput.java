package com.gridweaver.backend.battery;

public record BatteryInput(Double soc, boolean fault, Integer gridLoadPct, Integer surplusPct, long secondsInState,
		boolean telemetryFresh, boolean telemetryConsistent, boolean resetRequested, FaultCause currentFaultCause,Double batteryPowerKw) {

}
