package com.gridweaver.backend.ingestion;
import com.gridweaver.backend.config.DeviceCoordinateProperties;
import com.gridweaver.backend.snapshot.SnapshotService;
import com.gridweaver.backend.battery.TransitionRecord;
import com.gridweaver.backend.api.NodeView;
import com.gridweaver.backend.websocket.GridWebSocketBroadcaster;
import com.gridweaver.backend.websocket.GridWebSocketBroadcaster;
import org.slf4j.Logger;
import com.gridweaver.backend.region.RegionalMetricsService;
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
	private static final Logger logger = LoggerFactory.getLogger(LineProcessor.class);
	private final ObjectMapper mapper;
	private final TelemetryValidator validator;
	private final IngestionMetrics metrics;
	private final DeviceStateStore store;
	private final GridWebSocketBroadcaster broadcaster;
	private final BatteryStateMachine machine;
	private final long freshnessSeconds;
	private final DuplicateEventIdCache duplicateCache;
	private final RegionalMetricsService regionalMetricsService;
	private final SnapshotService snapshotService;
	private final DeviceCoordinateProperties coordinateProperties;

	public LineProcessor(ObjectMapper mapper, TelemetryValidator validator, IngestionMetrics metrics,
			DeviceStateStore store, BatteryStateMachine machine,GridWebSocketBroadcaster broadcaster,RegionalMetricsService regionalMetricsService,
			@Value("${gridweaver.battery.freshness-seconds}") long freshnessSeconds,
			DuplicateEventIdCache duplicateCache,SnapshotService snapshotService,DeviceCoordinateProperties coordinateProperties) {
		this.mapper = mapper;
		this.validator = validator;
		this.metrics = metrics;
		this.store = store;
		this.broadcaster = broadcaster;
		this.machine = machine;
		this.freshnessSeconds = freshnessSeconds;
		this.duplicateCache = duplicateCache;
		this.regionalMetricsService = regionalMetricsService;
		this.snapshotService = snapshotService;
		this.coordinateProperties = coordinateProperties;
	}

	public void process(String line) {
		TelemetryEvent event = null;
		try {
			event = mapper.readValue(line, TelemetryEvent.class);
		} catch (JacksonException e) {
			metrics.incrementMalformedJson();
			metrics.incrementRejected();
			broadcaster.broadcast("METRICS", snapshotService.getMetrics());
			return;
		}

		List<String> problems = validator.validate(event);
		if (problems.isEmpty()) {

			UUID eventId = UUID.fromString(event.eventId());

			if (!duplicateCache.rememberIfNew(eventId)) {
				metrics.incrementDuplicate();
				metrics.incrementRejected();
				broadcaster.broadcast("METRICS", snapshotService.getMetrics());
				return;
			}

			boolean accepted = store.update(event);

			if (accepted) {
				if (event.deviceType().equals("BATTERY")) {
					DeviceState deviceState = store.getAll().get(event.deviceId());
					BatteryState currentState = deviceState.getBatteryState();
					long secondsInState = Duration.between(deviceState.getStateChangedAt(), Instant.now()).getSeconds();
					Instant observedAt = Instant.parse(event.observedAt());
					long telemetryAgeSeconds = Duration.between(observedAt, Instant.now()).getSeconds();
					boolean telemetryFresh = telemetryAgeSeconds >= 0 && telemetryAgeSeconds <= freshnessSeconds;
					var regionalMetrics = regionalMetricsService.calculate().get(event.regionId());
					Integer gridLoadPct = regionalMetrics == null || regionalMetrics.gridLoadPct() == null
					        ? null : (int) Math.round(regionalMetrics.gridLoadPct());

					Integer surplusPct = regionalMetrics == null || regionalMetrics.surplusPct() == null
					        ? null : (int) Math.round(regionalMetrics.surplusPct());
					BatteryInput input = new BatteryInput(event.batterySocPct(), Boolean.TRUE.equals(event.fault()),
							gridLoadPct, surplusPct, secondsInState, telemetryFresh,
							store.isConsistent(event.deviceId()), false, null, event.batteryPowerKw());
					var result = machine.evaluate(currentState, input);
					if (currentState != BatteryState.FAULT && result.newState() == BatteryState.FAULT) {

						FaultCause cause = input.batteryPowerKw() != null && input.soc() != null && input.soc() >= 100.0
								&& input.batteryPowerKw() < 0 ? FaultCause.INCONSISTENT_TELEMETRY
										: FaultCause.REPORTED_FAULT;

						store.updateFaultCause(event.deviceId(), cause);
					}
					if (currentState == BatteryState.FAULT && Boolean.FALSE.equals(event.fault()) && telemetryFresh
							&& store.isConsistent(event.deviceId())
							&& !(event.batterySocPct() != null && event.batterySocPct() >= 100.0
									&& event.batteryPowerKw() != null && event.batteryPowerKw() < 0)) {

						store.updateFaultCause(event.deviceId(), null);
					}
					TransitionRecord transition =
					        store.applyBatteryTransition(event.deviceId(), result.newState(), result.reason());

					if (transition != null) {
					    broadcaster.broadcast("STATE_TRANSITION", transition);
					}
				}
				metrics.incrementParsed();
				broadcaster.broadcast("METRICS", snapshotService.getMetrics());
				var deviceState = store.getAll().get(event.deviceId());

				var coordinates = coordinateProperties.getDevices().get(event.deviceId());

				Double latitude = coordinates == null ? null : coordinates.getLatitude();
				Double longitude = coordinates == null ? null : coordinates.getLongitude();

				NodeView node = new NodeView(event.deviceId(), event.deviceType(), event.regionId(), latitude,
						longitude, "ONLINE",
						deviceState.getBatteryState() == null ? null : deviceState.getBatteryState().name(),
						deviceState.getLastAcceptedSequence(), event.observedAt(), event.generationKw(),
						event.demandKw(), event.batterySocPct(), event.batteryPowerKw(), event.fault());

				broadcaster.broadcast("NODE_UPDATE", node);
				var updatedRegion = regionalMetricsService.calculate().get(event.regionId());

				if (updatedRegion != null) {
				    broadcaster.broadcast("REGION_UPDATE", updatedRegion);
				}
			} else {
				metrics.incrementStale();
				metrics.incrementRejected();
				broadcaster.broadcast("METRICS", snapshotService.getMetrics());
			}

		} else {
			metrics.incrementValidationFailed();
			metrics.incrementRejected();
			broadcaster.broadcast("METRICS", snapshotService.getMetrics());
			logger.warn("Rejected event for device {}: {}", event.deviceId(), problems.get(0));
		}
	}
}
