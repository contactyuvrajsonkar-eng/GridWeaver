package com.gridweaver.backend.battery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class TransitionLogTest {

	@Test
	void shouldStoreTransitionRecord() {
		UUID id = UUID.randomUUID();
		Instant time = Instant.now();
		TransitionRecord record = new TransitionRecord(id, "event-101", "battery-101", "region-01", BatteryState.IDLE,
				BatteryState.CHARGING, "Charging started", time);
		TransitionLog log = new TransitionLog(3);
		log.add(record);
		assertEquals(1, log.size());
	}

	@Test
	void shouldRemoveOldestRecordWhenCapacityExceeded() {
		TransitionLog log = new TransitionLog(3);
		UUID id = UUID.randomUUID();
		UUID id2 = UUID.randomUUID();
		UUID id3 = UUID.randomUUID();
		UUID id4 = UUID.randomUUID();
		Instant time = Instant.now();
		TransitionRecord record1 = new TransitionRecord(id, "event-101", "battery-101", "region-01", BatteryState.IDLE,
				BatteryState.CHARGING, "Charging started", time);
		TransitionRecord record2 = new TransitionRecord(id2, "event-102", "battery-101", "region-01", BatteryState.IDLE,
				BatteryState.CHARGING, "Charging started", time);
		TransitionRecord record3 = new TransitionRecord(id3, "event-103", "battery-101", "region-01", BatteryState.IDLE,
				BatteryState.CHARGING, "Charging started", time);
		TransitionRecord record4 = new TransitionRecord(id4, "event-104", "battery-101", "region-01", BatteryState.IDLE,
				BatteryState.CHARGING, "Charging started", time);
		log.add(record1);
		log.add(record2);
		log.add(record3);
		log.add(record4);
		assertEquals(3, log.size());
		assertEquals(record2, log.getAll().get(0));
	}

	@Test
	void shouldNeverExceedCapacity() {
		TransitionLog log = new TransitionLog(2);
		UUID id = UUID.randomUUID();
		UUID id2 = UUID.randomUUID();
		UUID id3 = UUID.randomUUID();
		Instant time = Instant.now();
		TransitionRecord record1 = new TransitionRecord(id, "event-201", "battery-101", "region-01", BatteryState.IDLE,
				BatteryState.CHARGING, "Charging started", time);
		TransitionRecord record2 = new TransitionRecord(id2, "event-202", "battery-101", "region-01", BatteryState.IDLE,
				BatteryState.CHARGING, "Charging started", time);
		TransitionRecord record3 = new TransitionRecord(id3, "event-203", "battery-101", "region-01", BatteryState.IDLE,
				BatteryState.CHARGING, "Charging started", time);
		log.add(record1);
		log.add(record2);
		log.add(record3);
		assertEquals(2, log.size());
		assertEquals(record2, log.getAll().get(0));
		
	}
	
	@Test
	void shouldReturnRecordsInInsertionOrder() {
		TransitionLog log = new TransitionLog(3);
		UUID id = UUID.randomUUID();
		UUID id2 = UUID.randomUUID();
		UUID id3 = UUID.randomUUID();
		Instant time = Instant.now();
		TransitionRecord record1 = new TransitionRecord(id, "event-301", "battery-101", "region-01", BatteryState.IDLE,
				BatteryState.CHARGING, "Charging started", time);
		TransitionRecord record2 = new TransitionRecord(id2, "event-302", "battery-101", "region-01", BatteryState.IDLE,
				BatteryState.CHARGING, "Charging started", time);
		TransitionRecord record3 = new TransitionRecord(id3, "event-303", "battery-101", "region-01", BatteryState.IDLE,
				BatteryState.CHARGING, "Charging started", time);
		log.add(record1);
		log.add(record2);
		log.add(record3);
		assertEquals(3, log.size());
		assertEquals(record1, log.getAll().get(0));
		assertEquals(record2, log.getAll().get(1));
		assertEquals(record3, log.getAll().get(2));
	}
	@Test
	void shouldRejectInvalidCapacity() {
		assertThrows(IllegalArgumentException.class, () -> new TransitionLog(0));
		assertThrows(IllegalArgumentException.class, () -> new TransitionLog(-1));
	}
	
	@Test
	void shouldRejectNullRecord() {

		TransitionLog log = new TransitionLog(3);

		assertThrows(NullPointerException.class, () -> log.add(null));
	}

}
