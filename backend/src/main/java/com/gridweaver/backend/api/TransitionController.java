package com.gridweaver.backend.api;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.gridweaver.backend.battery.TransitionLog;
import com.gridweaver.backend.battery.TransitionRecord;

@RestController
@RequestMapping("/api/transitions")
public class TransitionController {

	private final TransitionLog transitionLog;

	public TransitionController(TransitionLog transitionLog) {
		this.transitionLog = transitionLog;
	}

	@GetMapping
	public TransitionResponse getTransitions(@RequestParam(required = false) String deviceId,
			@RequestParam(required = false) String regionId, @RequestParam(required = false) Long after,
			@RequestParam(defaultValue = "50") int limit) {
		if (limit < 1) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Limit must be at least 1");
		}
		int effectiveLimit = Math.min(limit, 200);

		List<TransitionRecord> records = transitionLog.getAll().stream()
				.filter(record -> (deviceId == null || record.deviceId().equals(deviceId))
						&& (regionId == null || record.regionId().equals(regionId))
						&& (after == null || record.sequence() > after))
				.limit(effectiveLimit).toList();
		Long nextCursor = null;

		if (!records.isEmpty()) {
			nextCursor = records.get(records.size() - 1).sequence();
		}
		return new TransitionResponse(records, nextCursor);
	}
}
