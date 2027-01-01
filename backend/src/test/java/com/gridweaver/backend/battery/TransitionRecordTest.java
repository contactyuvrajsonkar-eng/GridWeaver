package com.gridweaver.backend.battery;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class TransitionRecordTest {

	@Test
	void shouldStoreTransitionId() {
		UUID id = UUID.randomUUID();
		Instant time = Instant.now();
		TransitionRecord record= new TransitionRecord(0L,id,"event-101","battery-101","region-01",BatteryState.IDLE,BatteryState.CHARGING,"Charging started",time);
		assertEquals(id,record.transitionId());
	}

	@Test
	void shouldStoreEventId() {
		UUID id = UUID.randomUUID();
		Instant time = Instant.now();
		TransitionRecord record= new TransitionRecord(0L,id,"event-101","battery-101","region-01",BatteryState.IDLE,BatteryState.CHARGING,"Charging started",time);
		assertEquals("event-101",record.eventId());
	}
	
	@Test
	void shouldStoreDeviceId() {
		UUID id = UUID.randomUUID();
		Instant time = Instant.now();
		TransitionRecord record= new TransitionRecord(0L,id,"event-101","battery-101","region-01",BatteryState.IDLE,BatteryState.CHARGING,"Charging started",time);
		assertEquals("battery-101",record.deviceId());
	}
	@Test
	void shouldStoreRegionId() {
		UUID id = UUID.randomUUID();
		Instant time = Instant.now();
		TransitionRecord record= new TransitionRecord(0L,id,"event-101","battery-101","region-01",BatteryState.IDLE,BatteryState.CHARGING,"Charging started",time);
		assertEquals("region-01",record.regionId());
	}
	@Test
	void shouldStorePreviousState() {
		UUID id = UUID.randomUUID();
		Instant time = Instant.now();
		TransitionRecord record= new TransitionRecord(0L,id,"event-101","battery-101","region-01",BatteryState.IDLE,BatteryState.CHARGING,"Charging started",time);
		assertEquals(BatteryState.IDLE,record.previousState());
	}
	@Test
	void shouldStoreNewState() {
		UUID id = UUID.randomUUID();
		Instant time = Instant.now();
		TransitionRecord record= new TransitionRecord(0L,id,"event-101","battery-101","region-01",BatteryState.IDLE,BatteryState.CHARGING,"Charging started",time);
		assertEquals(BatteryState.CHARGING,record.newState());
	}
	@Test
	void shouldStoreReason() {
		UUID id = UUID.randomUUID();
		Instant time = Instant.now();
		TransitionRecord record= new TransitionRecord(0L,id,"event-101","battery-101","region-01",BatteryState.IDLE,BatteryState.CHARGING,"Charging started",time);
		assertEquals("Charging started",record.reason());
	}
	
	@Test
	void shouldStoreProcessedAt() {
		UUID id = UUID.randomUUID();
		Instant time = Instant.now();
		TransitionRecord record= new TransitionRecord(0L,id,"event-101","battery-101","region-01",BatteryState.IDLE,BatteryState.CHARGING,"Charging started",time);
		assertEquals(time,record.processedAt());
	}
}
