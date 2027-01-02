package com.gridweaver.backend.ingestion;
import com.gridweaver.backend.config.DeviceCoordinateProperties;
import com.gridweaver.backend.snapshot.SnapshotService;
import com.gridweaver.backend.websocket.GridWebSocketBroadcaster;
import com.gridweaver.backend.region.RegionalMetricsService;
import com.gridweaver.backend.battery.TransitionLog;
import com.gridweaver.backend.battery.BatteryState;
import com.gridweaver.backend.battery.FaultCause;
import java.time.Instant;
import com.gridweaver.backend.state.DeviceState;
import com.gridweaver.backend.battery.BatteryStateMachine;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import tools.jackson.databind.ObjectMapper;
import com.gridweaver.backend.telemetry.TelemetryValidator;
import com.gridweaver.backend.ingestion.LineProcessor;
import com.gridweaver.backend.state.DeviceStateStore;

class LineProcessorTest {

	ObjectMapper mapper = new ObjectMapper();
	TelemetryValidator validator = new TelemetryValidator();
	DeviceStateStore store = new DeviceStateStore(new TransitionLog(1000));
	IngestionMetrics metrics = new IngestionMetrics();

	
	LineProcessor processor = new LineProcessor(mapper, validator, metrics, store, new BatteryStateMachine(),
			new GridWebSocketBroadcaster(), new RegionalMetricsService(store, 100.0, 100.0), 5,
			new DuplicateEventIdCache(), new SnapshotService(store, metrics,
					new RegionalMetricsService(store, 100.0, 100.0), new DeviceCoordinateProperties()),new DeviceCoordinateProperties());

	@Test
	void shouldCountRejectionsCorrectly() {

		processor.process("bad data");

		assertEquals(1, metrics.getMalformedJsonCount());
		assertEquals(1, metrics.getRejectedCount());
		String invalidJson = "{\"deviceId\":\"test-solar-01\",\"eventId\":\"event-101\",\"observedAt\":\"2026-12-26T10:00:00Z\",\"deviceType\":\"SOLAR\",\"schemaVersion\":\"1.0\",\"regionId\":\"zone-a\",\"sequence\":1,\"generationKw\":10.5,\"demandKw\":null,\"batterySocPct\":null,\"batteryPowerKw\":null}";
		processor.process(invalidJson);
		assertEquals(1, metrics.getValidationFailedCount());
		assertEquals(2, metrics.getRejectedCount());
		assertEquals(metrics.getMalformedJsonCount() + metrics.getValidationFailedCount() + metrics.getOversizedCount()
				+ metrics.getInvalidUtf8Count() + metrics.getStaleCount(), metrics.getRejectedCount());
	}

	@Test
	void shouldCountDuplicateEventId() {
		String event = "{\r\n" + "    \"schemaVersion\": \"1.0\",\r\n"
				+ "    \"eventId\": \"550e8400-e29b-41d4-a716-446655440000\",\r\n"
				+ "    \"deviceId\": \"battery-01\",\r\n" + "    \"regionId\": \"zone-a\",\r\n"
				+ "    \"deviceType\": \"BATTERY\",\r\n" + "    \"observedAt\": \"2026-12-29T10:00:00Z\",\r\n"
				+ "    \"sequence\": 1,\r\n" + "    \"fault\": false,\r\n" + "    \"batterySocPct\": 80,\r\n"
				+ "    \"batteryPowerKw\": 5.0,\r\n" + "    \"generationKw\": null,\r\n" + "    \"demandKw\": null\r\n"
				+ "}";
		processor.process(event);
		processor.process(event);
		assertEquals(1, metrics.getParsedCount());
		assertEquals(1, metrics.getDuplicateCount());
	}

	@Test
	void shouldKeepLatestEventForDeviceInSequenceOrder() {
		String event1 = """
				{
				    "schemaVersion": "1.0",
				    "eventId": "550e8400-e29b-41d4-a716-446655440001",
				    "deviceId": "solar-test-01",
				    "regionId": "zone-a",
				    "deviceType": "SOLAR",
				    "observedAt": "2026-12-30T09:00:00Z",
				    "sequence": 1,
				    "fault": false,
				    "generationKw": 5.0,
				    "demandKw": null,
				    "batterySocPct": null,
				    "batteryPowerKw": null
				}
				""";
		String event2 = """
				{
				    "schemaVersion": "1.0",
				    "eventId": "550e8400-e29b-41d4-a716-446655440002",
				    "deviceId": "solar-test-01",
				    "regionId": "zone-a",
				    "deviceType": "SOLAR",
				    "observedAt": "2026-12-30T09:00:00Z",
				    "sequence": 2,
				    "fault": false,
				    "generationKw": 6.0,
				    "demandKw": null,
				    "batterySocPct": null,
				    "batteryPowerKw": null
				}
				""";
		String event3 = """
				{
				    "schemaVersion": "1.0",
				    "eventId": "550e8400-e29b-41d4-a716-446655440003",
				    "deviceId": "solar-test-01",
				    "regionId": "zone-a",
				    "deviceType": "SOLAR",
				    "observedAt": "2026-12-30T09:00:00Z",
				    "sequence": 3,
				    "fault": false,
				    "generationKw": 7.0,
				    "demandKw": null,
				    "batterySocPct": null,
				    "batteryPowerKw": null
				}
				""";

		String olderEvent = """
					{
						"schemaVersion": "1.0",
				        "eventId": "550e8400-e29b-41d4-a716-446655440004",
				        "deviceId": "solar-test-01",
				        "regionId": "zone-a",
				        "deviceType": "SOLAR",
				        "observedAt": "2026-12-30T09:00:00Z",
				        "sequence": 2,
				        "fault": false,
				        "generationKw": 8.0,
				        "demandKw": null,
				        "batterySocPct": null,
				        "batteryPowerKw": null
					}
				""";
		processor.process(event1);
		processor.process(event3);
		processor.process(olderEvent);
		DeviceState stored = store.getAll().get("solar-test-01");

		assertEquals(3, stored.getLastAcceptedSequence());
		assertEquals(7.0, stored.getLatestEvent().generationKw());
		assertEquals(1, metrics.getStaleCount());
	}

	@Test
	void shouldMaintainIndependentSequenceForEachDevice() {
		String solarA1 = """
				{
				    "schemaVersion": "1.0",
				    "eventId": "550e8400-e29b-41d4-a716-446655440011",
				    "deviceId": "solar-A",
				    "regionId": "zone-a",
				    "deviceType": "SOLAR",
				    "observedAt": "2026-12-30T09:00:00Z",
				    "sequence": 1,
				    "fault": false,
				    "generationKw": 5.0,
				    "demandKw": null,
				    "batterySocPct": null,
				    "batteryPowerKw": null
				}
				""";
		String solarB1 = """
				{
				    "schemaVersion": "1.0",
				    "eventId": "550e8400-e29b-41d4-a716-446655440012",
				    "deviceId": "solar-B",
				    "regionId": "zone-a",
				    "deviceType": "SOLAR",
				    "observedAt": "2026-12-30T09:00:00Z",
				    "sequence": 1,
				    "fault": false,
				    "generationKw": 10.0,
				    "demandKw": null,
				    "batterySocPct": null,
				    "batteryPowerKw": null
				}
				""";
		String solarA2 = """
				{
				    "schemaVersion": "1.0",
				    "eventId": "550e8400-e29b-41d4-a716-446655440013",
				    "deviceId": "solar-A",
				    "regionId": "zone-a",
				    "deviceType": "SOLAR",
				    "observedAt": "2026-12-30T09:00:00Z",
				    "sequence": 2,
				    "fault": false,
				    "generationKw": 6.0,
				    "demandKw": null,
				    "batterySocPct": null,
				    "batteryPowerKw": null
				}
				""";

		String solarB2 = """
				{
				    "schemaVersion": "1.0",
				    "eventId": "550e8400-e29b-41d4-a716-446655440014",
				    "deviceId": "solar-B",
				    "regionId": "zone-a",
				    "deviceType": "SOLAR",
				    "observedAt": "2026-12-30T09:00:00Z",
				    "sequence": 2,
				    "fault": false,
				    "generationKw": 11.0,
				    "demandKw": null,
				    "batterySocPct": null,
				    "batteryPowerKw": null
				}
				""";

		String solarA3 = """
				{
				    "schemaVersion": "1.0",
				    "eventId": "550e8400-e29b-41d4-a716-446655440015",
				    "deviceId": "solar-A",
				    "regionId": "zone-a",
				    "deviceType": "SOLAR",
				    "observedAt": "2026-12-30T09:00:00Z",
				    "sequence": 3,
				    "fault": false,
				    "generationKw": 7.0,
				    "demandKw": null,
				    "batterySocPct": null,
				    "batteryPowerKw": null
				}
				""";
		processor.process(solarA1);
		processor.process(solarB1);
		processor.process(solarA2);
		processor.process(solarB2);
		processor.process(solarA3);

		// Read both devices from the store
		DeviceState storedA = store.getAll().get("solar-A");
		DeviceState storedB = store.getAll().get("solar-B");

		assertEquals(3, storedA.getLastAcceptedSequence());
		assertEquals(2, storedB.getLastAcceptedSequence());

		assertEquals(7.0, storedA.getLatestEvent().generationKw());
		assertEquals(11.0, storedB.getLatestEvent().generationKw());

	}

	@Test
	void shouldDetectInconsistentBatteryTelemetry() {

		String observedAt = Instant.now().toString();

		String event = """
				{
				    "schemaVersion": "1.0",
				    "eventId": "550e8400-e29b-41d4-a716-446655440099",
				    "deviceId": "battery-test-01",
				    "regionId": "zone-a",
				    "deviceType": "BATTERY",
				    "observedAt": "%s",
				    "sequence": 1,
				    "fault": false,
				    "generationKw": null,
				    "demandKw": null,
				    "batterySocPct": 100.0,
				    "batteryPowerKw": -5.0
				}
				""".formatted(observedAt);

		processor.process(event);

		DeviceState stored = store.getAll().get("battery-test-01");

		assertNotNull(stored);
		assertEquals(BatteryState.FAULT, stored.getBatteryState());
		assertEquals(FaultCause.INCONSISTENT_TELEMETRY, stored.getFaultCause());
	}

	@Test
	void shouldClearInconsistentTelemetryFaultCauseWhenReadingBecomesConsistent() {

		String deviceId = "battery-recovery-01";

		String event1 = """
				{
				    "schemaVersion": "1.0",
				    "eventId": "550e8400-e29b-41d4-a716-446655440101",
				    "deviceId": "battery-recovery-01",
				    "regionId": "zone-a",
				    "deviceType": "BATTERY",
				    "observedAt": "%s",
				    "sequence": 1,
				    "fault": false,
				    "generationKw": null,
				    "demandKw": null,
				    "batterySocPct": 100.0,
				    "batteryPowerKw": -5.0
				}
				""".formatted(Instant.now());

		processor.process(event1);

		DeviceState faulted = store.getAll().get(deviceId);

		assertEquals(BatteryState.FAULT, faulted.getBatteryState());
		assertEquals(FaultCause.INCONSISTENT_TELEMETRY, faulted.getFaultCause());

		String event2 = """
				{
				    "schemaVersion": "1.0",
				    "eventId": "550e8400-e29b-41d4-a716-446655440102",
				    "deviceId": "battery-recovery-01",
				    "regionId": "zone-a",
				    "deviceType": "BATTERY",
				    "observedAt": "%s",
				    "sequence": 2,
				    "fault": false,
				    "generationKw": null,
				    "demandKw": null,
				    "batterySocPct": 100.0,
				    "batteryPowerKw": 0.0
				}
				""".formatted(Instant.now());

		processor.process(event2);

		DeviceState recovered = store.getAll().get(deviceId);

		assertEquals(BatteryState.FAULT, recovered.getBatteryState());
		assertNull(recovered.getFaultCause());
	}

	@Test
	void shouldRejectReusedEventIdWithDifferentSequence() {

		String event1 = """
				{
				    "schemaVersion": "1.0",
				    "eventId": "550e8400-e29b-41d4-a716-446655440200",
				    "deviceId": "battery-duplicate-01",
				    "regionId": "zone-a",
				    "deviceType": "BATTERY",
				    "observedAt": "%s",
				    "sequence": 1,
				    "fault": false,
				    "generationKw": null,
				    "demandKw": null,
				    "batterySocPct": 60.0,
				    "batteryPowerKw": 5.0
				}
				""".formatted(Instant.now());

		String event2 = """
				{
				    "schemaVersion": "1.0",
				    "eventId": "550e8400-e29b-41d4-a716-446655440200",
				    "deviceId": "battery-duplicate-01",
				    "regionId": "zone-a",
				    "deviceType": "BATTERY",
				    "observedAt": "%s",
				    "sequence": 2,
				    "fault": false,
				    "generationKw": null,
				    "demandKw": null,
				    "batterySocPct": 70.0,
				    "batteryPowerKw": 6.0
				}
				""".formatted(Instant.now());

		processor.process(event1);

		DeviceState beforeDuplicate = store.getAll().get("battery-duplicate-01");

		processor.process(event2);

		DeviceState afterDuplicate = store.getAll().get("battery-duplicate-01");

		assertEquals(1, metrics.getParsedCount());
		assertEquals(1, metrics.getDuplicateCount());
		assertEquals(1, metrics.getRejectedCount());

		assertEquals(1, afterDuplicate.getLastAcceptedSequence());
		assertEquals(60.0, afterDuplicate.getLatestEvent().batterySocPct());
	}

}
