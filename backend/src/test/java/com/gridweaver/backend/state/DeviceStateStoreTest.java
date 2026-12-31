package com.gridweaver.backend.state;
import com.gridweaver.backend.battery.BatteryState;
import com.gridweaver.backend.battery.TransitionRecord;
import com.gridweaver.backend.battery.TransitionLog;

import com.gridweaver.backend.state.DeviceStateStore;
import com.gridweaver.backend.telemetry.TelemetryEvent;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DeviceStateStoreTest {

	@Test
	void shouldAcceptNewDevice() {
		DeviceStateStore store = new DeviceStateStore(new TransitionLog(1000));

		TelemetryEvent event = createEvent("battery-01", 10);

		assertTrue(store.update(event));
	}
	@Test
	void shouldAcceptHigherSequence() {

	    DeviceStateStore store = new DeviceStateStore(new TransitionLog(1000));

	    TelemetryEvent first = createEvent("battery-01", 10);
	    TelemetryEvent second = createEvent("battery-01", 12);

	    assertTrue(store.update(first));
	    assertTrue(store.update(second));
	}
	@Test
	void shouldRejectEqualSequence() {

	    DeviceStateStore store = new DeviceStateStore(new TransitionLog(1000));

	    TelemetryEvent first = createEvent("battery-01", 10);
	    TelemetryEvent second = createEvent("battery-01", 10);

	    assertTrue(store.update(first));
	    assertFalse(store.update(second));
	}
	@Test
	void shouldRejectLowerSequence() {

	    DeviceStateStore store = new DeviceStateStore(new TransitionLog(1000));

	    TelemetryEvent first = createEvent("battery-01", 15);
	    TelemetryEvent second = createEvent("battery-01", 12);

	    assertTrue(store.update(first));
	    assertFalse(store.update(second));
	}
	@Test
	void shouldHandleDifferentDevicesIndependently() {

	    DeviceStateStore store = new DeviceStateStore(new TransitionLog(1000));

	    TelemetryEvent first = createEvent("battery-01", 10);
	    TelemetryEvent second = createEvent("battery-02", 5);

	    assertTrue(store.update(first));
	    assertTrue(store.update(second));
	}
	@Test
	void shouldReturnLatestEventForDevice() {
	    DeviceStateStore store = new DeviceStateStore(new TransitionLog(1000));

	    TelemetryEvent first = createEvent("battery-01", 10);
	    TelemetryEvent latest = createEvent("battery-01", 12);

	    store.update(first);
	    store.update(latest);

	    assertEquals(12, store.getAll().get("battery-01").getLastAcceptedSequence());
	}
	@Test
	void shouldIncrementSnapshotVersionOnlyForAcceptedEvents() {

	    DeviceStateStore store = new DeviceStateStore(new TransitionLog(1000));

	    TelemetryEvent first = createEvent("battery-01", 10);
	    TelemetryEvent second = createEvent("battery-01", 12);
	    TelemetryEvent duplicate = createEvent("battery-01", 12);

	    assertEquals(0, store.getSnapshotVersion());

	    assertTrue(store.update(first));
	    assertEquals(1, store.getSnapshotVersion());

	    assertTrue(store.update(second));
	    assertEquals(2, store.getSnapshotVersion());

	    assertFalse(store.update(duplicate));
	    assertEquals(2, store.getSnapshotVersion());
	}

	@Test
	void shouldCreateAuditRecordWhenBatteryStateChanges() {

		TransitionLog log = new TransitionLog(1000);
		DeviceStateStore store = new DeviceStateStore(log);

		TelemetryEvent event = createEvent("battery-01", 10);
		store.update(event);

		BatteryState previousState = store.getAll().get("battery-01").getBatteryState();

		store.applyBatteryTransition("battery-01", BatteryState.CHARGING, "Test charging transition");

		assertEquals(1, log.size());

		TransitionRecord record = log.getAll().get(0);

		assertEquals(previousState, record.previousState());
		assertEquals(BatteryState.CHARGING, record.newState());
		assertEquals("battery-01", record.deviceId());
		assertEquals("Test charging transition", record.reason());
	}

	@Test
	void shouldNotCreateAuditRecordWhenBatteryStateDoesNotChange() {

		TransitionLog log = new TransitionLog(1000);
		DeviceStateStore store = new DeviceStateStore(log);

		TelemetryEvent event = createEvent("battery-01", 10);
		store.update(event);

		store.applyBatteryTransition("battery-01", BatteryState.IDLE, "No state change");

		assertEquals(0, log.size());
	}
	private TelemetryEvent createEvent(String deviceId, Integer sequence) {
		return new TelemetryEvent(deviceId, "event-" + sequence, "2026-12-26T10:00:00Z", "BATTERY", "1.0", "zone-a",
				sequence, false, null, null, 50.0, 0.0);
	}

}
