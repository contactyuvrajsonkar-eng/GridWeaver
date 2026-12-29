package com.gridweaver.backend.ingestion;

import com.gridweaver.backend.battery.BatteryStateMachine;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import tools.jackson.databind.ObjectMapper;
import com.gridweaver.backend.telemetry.TelemetryValidator;
import com.gridweaver.backend.ingestion.LineProcessor;
import com.gridweaver.backend.state.DeviceStateStore;

class LineProcessorTest {

	ObjectMapper mapper=new ObjectMapper();
	TelemetryValidator validator=new TelemetryValidator();
	DeviceStateStore store=new DeviceStateStore();
	IngestionMetrics metrics=new IngestionMetrics();
	
	LineProcessor processor = new LineProcessor(
		    mapper, validator, metrics, store, new BatteryStateMachine(), 5,new DuplicateEventIdCache()
		);
	@Test
	void shouldCountRejectionsCorrectly() {

		processor.process("bad data");
		
		assertEquals(1, metrics.getMalformedJsonCount());
		assertEquals(1, metrics.getRejectedCount());
		String invalidJson = "{\"deviceId\":\"test-solar-01\",\"eventId\":\"event-101\",\"observedAt\":\"2026-12-26T10:00:00Z\",\"deviceType\":\"SOLAR\",\"schemaVersion\":\"1.0\",\"regionId\":\"zone-a\",\"sequence\":1,\"generationKw\":10.5,\"demandKw\":null,\"batterySocPct\":null,\"batteryPowerKw\":null}";
		processor.process(invalidJson);
		assertEquals(1,metrics.getValidationFailedCount());
		assertEquals(2,metrics.getRejectedCount());
		assertEquals(metrics.getMalformedJsonCount()+metrics.getValidationFailedCount()+metrics.getOversizedCount()+metrics.getInvalidUtf8Count()+metrics.getStaleCount(),metrics.getRejectedCount());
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

}
