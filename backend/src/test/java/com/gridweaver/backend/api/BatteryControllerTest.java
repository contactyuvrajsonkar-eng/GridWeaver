package com.gridweaver.backend.api;
import org.springframework.http.ResponseEntity;
import com.gridweaver.backend.battery.BatteryState;
import com.gridweaver.backend.battery.FaultCause;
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

	@BeforeEach
	void setUp() {
		store = new DeviceStateStore();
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

	    ResponseStatusException exception = assertThrows(
	        ResponseStatusException.class,
	        () -> controller.resetBattery("battery-01")
	    );

	    assertEquals(409, exception.getStatusCode().value());
	}
	@Test
	void resetBatteryShouldReturnConflictWhenFaultCauseIsNotCleared() {

	    store.update(createBatteryEvent());

	    store.updateBatteryState("battery-01", BatteryState.FAULT);

	    store.updateFaultCause("battery-01", FaultCause.REPORTED_FAULT);

	    ResponseEntity<TransitionResult> response =
	            controller.resetBattery("battery-01");

	    assertEquals(409, response.getStatusCode().value());
	    assertEquals(BatteryState.FAULT, response.getBody().newState());
	    assertEquals("RESET rejected: fault cause is not cleared",
	            response.getBody().reason());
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
	    assertEquals(
	    	    BatteryState.IDLE,
	    	    store.getAll().get("battery-01").getBatteryState()
	    	);
	}

}
