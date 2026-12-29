package com.gridweaver.backend.state;

import java.time.Instant;

import com.gridweaver.backend.battery.FaultCause;
import com.gridweaver.backend.battery.BatteryState;
import com.gridweaver.backend.telemetry.TelemetryEvent;

public class DeviceState {
	private TelemetryEvent latestEvent;
	private Integer lastAcceptedSequence;
	private BatteryState batteryState;
	private FaultCause faultCause;
	private Instant stateChangedAt;	
	
	public DeviceState(TelemetryEvent latestEvent,Integer lastAcceptedSequence,BatteryState batteryState,Instant stateChangedAt,FaultCause faultCause) {
		this.latestEvent=latestEvent;
		this.lastAcceptedSequence=lastAcceptedSequence;
		this.batteryState=batteryState;
		this.stateChangedAt=stateChangedAt;
		this.faultCause=faultCause;
		
	}
	

	public TelemetryEvent getLatestEvent() {
		return latestEvent;
	}

	public Integer getLastAcceptedSequence() {
		return lastAcceptedSequence;
	}

	public BatteryState getBatteryState() {
		return batteryState;
	}

	public Instant getStateChangedAt() {
		return stateChangedAt;
	}
	
	public FaultCause getFaultCause() {
	    return faultCause;
	}

}
