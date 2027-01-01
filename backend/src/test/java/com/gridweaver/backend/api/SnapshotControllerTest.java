package com.gridweaver.backend.api;
import com.gridweaver.backend.region.RegionalMetricsService;
import com.gridweaver.backend.battery.TransitionLog;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.gridweaver.backend.ingestion.IngestionMetrics;
import com.gridweaver.backend.state.DeviceStateStore;
import com.gridweaver.backend.telemetry.TelemetryEvent;

class SnapshotControllerTest {

	@Test
	void shouldReturnCurrentSnapshotVersion() {

		DeviceStateStore store = new DeviceStateStore(new TransitionLog(1000));
		IngestionMetrics metrics = new IngestionMetrics();

		SnapshotController controller = new SnapshotController(store, metrics,
				new RegionalMetricsService(store, 100.0, 100.0));

		TelemetryEvent first = createEvent("battery-01", 1);
		TelemetryEvent second = createEvent("battery-01", 2);

		store.update(first);
		store.update(second);

		SnapshotResponse response = controller.getSnapshot();

		assertEquals(2, response.snapshotVersion());
	}

	private TelemetryEvent createEvent(String deviceId, Integer sequence) {
		return new TelemetryEvent(deviceId, "event-" + sequence, "2026-12-26T10:00:00Z", "BATTERY", "1.0", "zone-a",
				sequence, false, null, null, 50.0, 0.0);
	}
}
