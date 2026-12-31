package com.gridweaver.backend.api;

import com.gridweaver.backend.battery.TransitionLog;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import org.springframework.http.ResponseEntity;
import com.gridweaver.backend.battery.BatteryState;
import com.gridweaver.backend.battery.FaultCause;
import com.gridweaver.backend.battery.TransitionLog;
import com.gridweaver.backend.battery.TransitionResult;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.gridweaver.backend.battery.BatteryStateMachine;
import com.gridweaver.backend.state.DeviceStateStore;
import com.gridweaver.backend.telemetry.TelemetryEvent;

class BatteryControllerTest {
	private DeviceStateStore store;
	private BatteryStateMachine machine;
	private BatteryController controller;
	private TransitionLog transitionLog;

	@BeforeEach
	void setUp() {
		transitionLog = new TransitionLog(1000);
		store = new DeviceStateStore(transitionLog);
		machine = new BatteryStateMachine();
		controller = new BatteryController(store, machine, 5);
	}

	private TelemetryEvent createSolarEvent() {
		return new TelemetryEvent("solar-01", "event-001", Instant.now().toString(), "SOLAR", "1.0", "region-01", 1,
				false, 50.0, null, null, null);
	}

	private TelemetryEvent createBatteryEvent() {
		return new TelemetryEvent("battery-01", "event-002", Instant.now().toString(), "BATTERY", "1.0", "region-01", 1,
				false, null, null, 55.5, 0.0);
	}

	@Test
	void resetBatteryShouldReturnBadRequestWhenDeviceIsNotBattery() {

		store.update(createSolarEvent());

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> controller.resetBattery("solar-01"));

		assertEquals(400, exception.getStatusCode().value());
	}

	@Test
	void resetBatteryShouldReturnNotFoundWhenBatteryDoesNotExist() {

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> controller.resetBattery("unknown-battery"));

		assertEquals(404, exception.getStatusCode().value());
	}

	@Test
	void resetBatteryShouldReturnConflictWhenBatteryIsNotInFault() {

		store.update(createBatteryEvent());

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> controller.resetBattery("battery-01"));

		assertEquals(409, exception.getStatusCode().value());
	}

	@Test
	void resetBatteryShouldReturnConflictWhenFaultCauseIsNotCleared() {

		store.update(createBatteryEvent());

		store.updateBatteryState("battery-01", BatteryState.FAULT);

		store.updateFaultCause("battery-01", FaultCause.REPORTED_FAULT);

		ResponseEntity<TransitionResult> response = controller.resetBattery("battery-01");

		assertEquals(409, response.getStatusCode().value());
		assertEquals(BatteryState.FAULT, response.getBody().newState());
		assertEquals("RESET rejected: fault cause is not cleared", response.getBody().reason());
		assertEquals(0, transitionLog.size());
	}

	@Test
	void resetBatteryShouldSucceedWhenFaultCauseIsCleared() {

		store.update(createBatteryEvent());

		store.updateBatteryState("battery-01", BatteryState.FAULT);

		store.updateFaultCause("battery-01", null);

		ResponseEntity<TransitionResult> response = controller.resetBattery("battery-01");
		TransitionResult result = response.getBody();
		assertEquals(200, response.getStatusCode().value());

		assertEquals(BatteryState.IDLE, result.newState());
		assertEquals("RESET accepted: all safety checks passed", result.reason());
		assertEquals(BatteryState.IDLE, store.getAll().get("battery-01").getBatteryState());
		assertEquals(1, transitionLog.size());

		assertEquals(BatteryState.FAULT, transitionLog.getAll().get(0).previousState());

		assertEquals(BatteryState.IDLE, transitionLog.getAll().get(0).newState());
	}

	@Test
	void resetEndpointShouldRejectInconsistentTelemetryAndAcceptAfterRecovery() throws Exception {

		MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

		// First, create a battery with inconsistent telemetry
		TelemetryEvent inconsistentEvent = new TelemetryEvent("battery-01", "event-003", Instant.now().toString(),
				"BATTERY", "1.0", "region-01", 2, false, null, null, 100.0, -5.0);

		store.update(inconsistentEvent);
		store.updateBatteryState("battery-01", BatteryState.FAULT);
		store.updateFaultCause("battery-01", FaultCause.INCONSISTENT_TELEMETRY);

		// RESET should be rejected
		mockMvc.perform(post("/api/batteries/battery-01/reset")).andExpect(status().isConflict());

		// Send consistent telemetry
		TelemetryEvent healthyEvent = new TelemetryEvent("battery-01", "event-004", Instant.now().toString(), "BATTERY",
				"1.0", "region-01", 3, false, null, null, 100.0, 0.0);

		store.update(healthyEvent);
		store.updateFaultCause("battery-01", null);

		// RESET should now succeed
		mockMvc.perform(post("/api/batteries/battery-01/reset")).andExpect(status().isOk())
				.andExpect(jsonPath("$.newState").value("IDLE")).andExpect(jsonPath("$.requestedPowerKw").value(0.0));
	}

	@Test
	void resetBatteryShouldRejectWhenTelemetryIsStale() {

		TelemetryEvent staleEvent = new TelemetryEvent("battery-01", "event-stale",
				Instant.now().minusSeconds(10).toString(), "BATTERY", "1.0", "region-01", 1, false, null, null, 55.5,
				0.0);

		store.update(staleEvent);
		store.updateBatteryState("battery-01", BatteryState.FAULT);
		store.updateFaultCause("battery-01", null);

		ResponseEntity<TransitionResult> response = controller.resetBattery("battery-01");

		assertEquals(409, response.getStatusCode().value());
		assertEquals(BatteryState.FAULT, response.getBody().newState());
		assertEquals("RESET rejected: telemetry is stale", response.getBody().reason());

		assertEquals(BatteryState.FAULT, store.getAll().get("battery-01").getBatteryState());

		assertEquals(0, transitionLog.size());
	}

	@Test
	void resetBatteryShouldRejectWhenFaultIsStillActive() {

		store.update(createBatteryEvent());

		store.updateBatteryState("battery-01", BatteryState.FAULT);
		store.updateFaultCause("battery-01", null);

		TelemetryEvent activeFaultEvent = new TelemetryEvent("battery-01", "event-active-fault",
				Instant.now().toString(), "BATTERY", "1.0", "region-01", 2, true, null, null, 55.5, 0.0);

		store.update(activeFaultEvent);

		ResponseEntity<TransitionResult> response = controller.resetBattery("battery-01");

		assertEquals(409, response.getStatusCode().value());
		assertEquals(BatteryState.FAULT, response.getBody().newState());
		assertEquals("RESET rejected: fault is still active", response.getBody().reason());

		assertEquals(BatteryState.FAULT, store.getAll().get("battery-01").getBatteryState());

		assertEquals(0, transitionLog.size());
	}

	@Test
	void healthyTelemetryAloneShouldNotClearFaultState() {

		store.update(createBatteryEvent());

		store.updateBatteryState("battery-01", BatteryState.FAULT);
		store.updateFaultCause("battery-01", FaultCause.REPORTED_FAULT);

	
		TelemetryEvent healthyEvent = new TelemetryEvent("battery-01", "event-healthy", Instant.now().toString(),
				"BATTERY", "1.0", "region-01", 2, false, null, null, 55.5, 0.0);

		store.update(healthyEvent);

		assertEquals(BatteryState.FAULT, store.getAll().get("battery-01").getBatteryState());

		assertEquals(FaultCause.REPORTED_FAULT, store.getAll().get("battery-01").getFaultCause());

		assertEquals(0, transitionLog.size());
	}
}
