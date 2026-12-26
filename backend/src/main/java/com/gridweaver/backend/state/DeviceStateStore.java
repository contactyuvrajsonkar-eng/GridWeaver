package com.gridweaver.backend.state;
import org.springframework.stereotype.Component;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import com.gridweaver.backend.telemetry.TelemetryEvent;
@Component
public class DeviceStateStore {

	private final ConcurrentHashMap<String, TelemetryEvent> devices = new ConcurrentHashMap<>();
	public boolean update(TelemetryEvent event) {

	    final boolean[] accepted = {false};

	    devices.compute(event.deviceId(), (deviceId, existing) -> {

	        if (existing == null || event.sequence() > existing.sequence()) {
	            accepted[0] = true;
	            return event;
	        }

	        return existing;
	    });

	    return accepted[0];
	}
	public Map<String, TelemetryEvent> getAll() {
	    return Map.copyOf(devices);
	}
}
