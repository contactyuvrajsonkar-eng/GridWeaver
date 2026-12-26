package com.gridweaver.backend.ingestion;

import java.util.List;
import com.gridweaver.backend.state.DeviceStateStore;
import org.springframework.stereotype.Component;

import com.gridweaver.backend.telemetry.TelemetryEvent;
import com.gridweaver.backend.telemetry.TelemetryValidator;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;

@Component
public class LineProcessor {

	private final ObjectMapper mapper;
	private final TelemetryValidator validator;
	private final IngestionMetrics metrics;
	private final DeviceStateStore store;

	public LineProcessor(ObjectMapper mapper, TelemetryValidator validator, IngestionMetrics metrics,DeviceStateStore store) {
		this.mapper = mapper;
		this.validator = validator;
		this.metrics = metrics;
		this.store=store;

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

		    if (accepted) {
		        metrics.incrementParsed();
		    } else {
		        metrics.incrementStale();
		        metrics.incrementRejected();
		    }

		} else {
		    metrics.incrementValidationFailed();
		    metrics.incrementRejected();
		}
	}
}
