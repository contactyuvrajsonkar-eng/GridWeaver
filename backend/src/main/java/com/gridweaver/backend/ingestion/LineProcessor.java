package com.gridweaver.backend.ingestion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.UUID;
import com.gridweaver.backend.ingestion.DuplicateEventIdCache;
import org.springframework.beans.factory.annotation.Value;
import com.gridweaver.backend.battery.FaultCause;
import com.gridweaver.backend.battery.BatteryInput;

import com.gridweaver.backend.battery.BatteryState;
import com.gridweaver.backend.battery.BatteryStateMachine;
import com.gridweaver.backend.state.DeviceState;
import java.util.List;
import java.time.Duration;
import java.time.Instant;
import com.gridweaver.backend.state.DeviceStateStore;
import org.springframework.stereotype.Component;

import com.gridweaver.backend.telemetry.TelemetryEvent;
import com.gridweaver.backend.telemetry.TelemetryValidator;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;

@Component
public class LineProcessor {
	private static final Logger logger =LoggerFactory.getLogger(LineProcessor.class);
	private final ObjectMapper mapper;
	private final TelemetryValidator validator;
	private final IngestionMetrics metrics;
	private final DeviceStateStore store;
	private final BatteryStateMachine machine;
	private final long freshnessSeconds;
	private final DuplicateEventIdCache duplicateCache;

	public LineProcessor(ObjectMapper mapper, TelemetryValidator validator, IngestionMetrics metrics,DeviceStateStore store,BatteryStateMachine machine,@Value("${gridweaver.battery.freshness-seconds}") long freshnessSeconds, DuplicateEventIdCache duplicateCache) {
		this.mapper = mapper;
		this.validator = validator;
		this.metrics = metrics;
		this.store=store;
		this.machine=machine;
		this.freshnessSeconds = freshnessSeconds;
		this.duplicateCache = duplicateCache;

	}

	public void process(String line) {
		TelemetryEvent event = null;
		try {
			event = mapper.readValue(line, TelemetryEvent.class);
		} catch (JacksonException e) {
			metrics.incrementMalformedJson();
			metrics.incrementRejected();
			return;
		}

		List<String> problems = validator.validate(event);
		if (problems.isEmpty()) {

		    boolean accepted = store.update(event);
		    UUID eventId = UUID.fromString(event.eventId());

		    if (duplicateCache.contains(eventId)) {
		        metrics.incrementDuplicate();
		        metrics.incrementRejected();
		        return;
		    }

		    if (accepted) {
		    	duplicateCache.remember(eventId);
		    	if (event.deviceType().equals("BATTERY")) {
		    	DeviceState deviceState = store.getAll().get(event.deviceId());
		    	BatteryState currentState = deviceState.getBatteryState();
		    	long secondsInState = Duration.between(
		    		    deviceState.getStateChangedAt(),
		    		    Instant.now()
		    		).getSeconds();
		    	Instant observedAt = Instant.parse(event.observedAt());
		    	long telemetryAgeSeconds = Duration.between(observedAt, Instant.now()).getSeconds();
		    	boolean telemetryFresh = telemetryAgeSeconds >= 0
		    	        && telemetryAgeSeconds <= freshnessSeconds;
		    	BatteryInput input = new BatteryInput(event.batterySocPct(),Boolean.TRUE.equals(event.fault()),null,null,secondsInState,telemetryFresh,store.isConsistent(event.deviceId()),false,null,event.batteryPowerKw());
		    	var result = machine.evaluate(currentState, input);
		    	if (currentState != BatteryState.FAULT
		    	        && result.newState() == BatteryState.FAULT) {

		    	    FaultCause cause = input.batteryPowerKw() != null
		    	            && input.soc() != null
		    	            && input.soc() >= 100.0
		    	            && input.batteryPowerKw() < 0
		    	                    ? FaultCause.INCONSISTENT_TELEMETRY
		    	                    : FaultCause.REPORTED_FAULT;

		    	    store.updateFaultCause(event.deviceId(), cause);
		    	}
		    	if (currentState == BatteryState.FAULT
		    	        && Boolean.FALSE.equals(event.fault())
		    	        && telemetryFresh
		    	        && store.isConsistent(event.deviceId())&& !(event.batterySocPct() != null
		    	                && event.batterySocPct() >= 100.0
		    	                && event.batteryPowerKw() != null
		    	                && event.batteryPowerKw() < 0)) {

		    	    store.updateFaultCause(event.deviceId(), null);
		    	}
		    	store.applyBatteryTransition(
		    	        event.deviceId(),
		    	        result.newState(),
		    	        result.reason()
		    	);
		    	}
		        metrics.incrementParsed();
		    } else {
		        metrics.incrementStale();
		        metrics.incrementRejected();
		    }

		} else {
		    metrics.incrementValidationFailed();
		    metrics.incrementRejected();
		    logger.warn("Rejected event for device {}: {}", event.deviceId(), problems.get(0));
		}
	}
}
