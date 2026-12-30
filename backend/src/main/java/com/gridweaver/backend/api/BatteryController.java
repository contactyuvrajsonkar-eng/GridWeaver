package com.gridweaver.backend.api;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.time.Instant;
import java.time.Duration;
import com.gridweaver.backend.battery.BatteryInput;
import com.gridweaver.backend.battery.BatteryState;
import com.gridweaver.backend.battery.TransitionResult;
import com.gridweaver.backend.state.DeviceState;
import com.gridweaver.backend.state.DeviceStateStore;
import com.gridweaver.backend.battery.BatteryStateMachine;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;

@RestController
@RequestMapping("/api/batteries")
public class BatteryController {
	private final DeviceStateStore store;
	private final BatteryStateMachine machine;
	private final long freshnessSeconds;

	public BatteryController(DeviceStateStore store, BatteryStateMachine machine,@Value("${gridweaver.battery.freshness-seconds}") long freshnessSeconds) {
		this.store = store;
		this.machine = machine;
		this.freshnessSeconds = freshnessSeconds;
	}

	@PostMapping("/{deviceId}/reset")
	public ResponseEntity<TransitionResult> resetBattery(@PathVariable String deviceId) {

	    AtomicReference<TransitionResult> resultRef = new AtomicReference<>();

	    store.computeDevice(deviceId, deviceState -> {

	        if (deviceState == null) {
	            throw new ResponseStatusException(
	                    HttpStatus.NOT_FOUND, "Battery not found");
	        }

	        if (!deviceState.getLatestEvent().deviceType().equals("BATTERY")) {
	            throw new ResponseStatusException(
	                    HttpStatus.BAD_REQUEST, "Device is not a battery");
	        }

	        if (deviceState.getBatteryState() != BatteryState.FAULT) {
	            throw new ResponseStatusException(
	                    HttpStatus.CONFLICT, "Battery is not in FAULT state");
	        }

	        var event = deviceState.getLatestEvent();
	        Instant now = Instant.now();

	        Instant observedAt = Instant.parse(event.observedAt());

	        long telemetryAgeSeconds =
	                Duration.between(observedAt, now).getSeconds();

	        boolean telemetryFresh = telemetryAgeSeconds >= 0
	                && telemetryAgeSeconds <= freshnessSeconds;

	        boolean telemetryConsistent =
	                event.sequence() != null
	                && event.deviceId().equals(deviceId)
	                && event.deviceType().equals("BATTERY")
	                && event.sequence().equals(deviceState.getLastAcceptedSequence());

	        long secondsInState = deviceState.getStateChangedAt() == null
	                ? 0
	                : Duration.between(deviceState.getStateChangedAt(), now).getSeconds();

	        BatteryInput input = new BatteryInput(
	                event.batterySocPct(),
	                Boolean.TRUE.equals(event.fault()),
	                null,
	                null,
	                secondsInState,
	                telemetryFresh,
	                telemetryConsistent,
	                true,
	                deviceState.getFaultCause(),event.batteryPowerKw()
	        );

	        TransitionResult result =
	                machine.evaluate(deviceState.getBatteryState(), input);

	        resultRef.set(result);

	        if (result.newState() == deviceState.getBatteryState()) {
	            return deviceState;
	        }

	        return new DeviceState(
	                event,
	                deviceState.getLastAcceptedSequence(),
	                result.newState(),
	                now,
	                deviceState.getFaultCause()
	        );
	    });

	    TransitionResult result = resultRef.get();

	    if (result.reason().startsWith("RESET rejected:")) {
	        return ResponseEntity.status(HttpStatus.CONFLICT).body(result);
	    }

	    return ResponseEntity.ok(result);
	}

}
