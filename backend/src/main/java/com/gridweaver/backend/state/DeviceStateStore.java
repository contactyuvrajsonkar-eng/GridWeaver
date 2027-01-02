package com.gridweaver.backend.state;

import com.gridweaver.backend.battery.TransitionRecord;
import java.util.UUID;
import com.gridweaver.backend.battery.TransitionLog;
import java.util.function.UnaryOperator;
import java.util.concurrent.atomic.AtomicLong;
import com.gridweaver.backend.battery.FaultCause;
import java.time.Instant;

import com.gridweaver.backend.battery.BatteryState;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import com.gridweaver.backend.telemetry.TelemetryEvent;

@Component
public class DeviceStateStore {

	private final ConcurrentHashMap<String, DeviceState> devices = new ConcurrentHashMap<>();
	private final AtomicLong snapshotVersion = new AtomicLong(0);
	private final TransitionLog transitionLog;

	public DeviceStateStore(TransitionLog transitionLog) {
		this.transitionLog = transitionLog;
	}

	public boolean update(TelemetryEvent event) {

		final boolean[] accepted = { false };

		devices.compute(event.deviceId(), (deviceId, existing) -> {

			if (existing == null || event.sequence() > existing.getLastAcceptedSequence()) {
				accepted[0] = true;
				snapshotVersion.incrementAndGet();
				if (existing == null) {
					BatteryState batteryState = event.deviceType().equals("BATTERY") ? BatteryState.IDLE : null;

					return new DeviceState(event, event.sequence(), batteryState,
							batteryState != null ? Instant.now() : null, null);

				}
				return new DeviceState(event, event.sequence(), existing.getBatteryState(),
						existing.getStateChangedAt(), existing.getFaultCause());
			}

			return existing;
		});

		return accepted[0];
	}

	public boolean isConsistent(String deviceId) {
		DeviceState deviceState = devices.get(deviceId);

		if (deviceState == null) {
			return false;
		}

		TelemetryEvent event = deviceState.getLatestEvent();
		if (event == null || event.sequence() == null) {
			return false;
		}
		return event.deviceType().equals("BATTERY") && event.deviceId().equals(deviceId)
				&& event.sequence().equals(deviceState.getLastAcceptedSequence());
	}

	public void updateBatteryState(String deviceId, BatteryState newState) {

		devices.compute(deviceId, (id, existing) -> {
			if (existing == null) {
				return null;
			}
			if (existing.getBatteryState() == newState) {
				return existing;
			}
			return new DeviceState(existing.getLatestEvent(), existing.getLastAcceptedSequence(), newState,
					Instant.now(), existing.getFaultCause());
		});

	}

	public TransitionRecord applyBatteryTransition(String deviceId, BatteryState newState, String reason) {
		java.util.concurrent.atomic.AtomicReference<TransitionRecord> transitionRef =
		        new java.util.concurrent.atomic.AtomicReference<>();
		devices.compute(deviceId, (id, existing) -> {

			if (existing == null) {

				return null;
			}
			BatteryState previousState = existing.getBatteryState();
			if (previousState != newState) {
				Instant now = Instant.now();
				DeviceState updated = new DeviceState(existing.getLatestEvent(), existing.getLastAcceptedSequence(),
						newState, now, existing.getFaultCause());
				TransitionRecord record = new TransitionRecord(0L, UUID.randomUUID(),
						existing.getLatestEvent().eventId(), existing.getLatestEvent().deviceId(),
						existing.getLatestEvent().regionId(), previousState, newState, reason, now);
				transitionRef.set(transitionLog.add(record));
				return updated;
			}
			return existing;
		});
		 return transitionRef.get();
	}

	public void updateFaultCause(String deviceId, FaultCause faultCause) {
		devices.compute(deviceId, (id, existing) -> {
			if (existing == null) {
				return null;
			}

			return new DeviceState(existing.getLatestEvent(), existing.getLastAcceptedSequence(),
					existing.getBatteryState(), existing.getStateChangedAt(), faultCause);
		});
	}

	public void computeDevice(String deviceId, UnaryOperator<DeviceState> operation) {
		devices.compute(deviceId, (id, existing) -> operation.apply(existing));
	}

	public Map<String, DeviceState> getAll() {
		return Map.copyOf(devices);
	}

	public long getSnapshotVersion() {
		return snapshotVersion.get();
	}
}
