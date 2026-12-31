package com.gridweaver.backend.ingestion;

import org.springframework.stereotype.Component;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Component
public class DuplicateEventIdCache {

	private final Map<UUID, Long> events = new LinkedHashMap<>();
	private final long maxAgeMillis;
	private final int maxEntries;
	private final Clock clock;

	public DuplicateEventIdCache(Clock clock, Duration maxAge, int maxEntries) {
		this.clock = clock;
		this.maxAgeMillis = maxAge.toMillis();
		this.maxEntries = maxEntries;
	}

	public DuplicateEventIdCache() {
		this(Clock.systemUTC(), Duration.ofMinutes(10), 100_000);
	}

	public synchronized boolean contains(UUID eventId) {
		long now = clock.millis();

		events.entrySet().removeIf(entry -> now - entry.getValue() >= maxAgeMillis);

		return events.containsKey(eventId);

	}

	public synchronized void remember(UUID eventId) {
		long now = clock.millis();

		if (events.size() >= maxEntries) {
			UUID oldest = events.keySet().iterator().next();
			events.remove(oldest);
		}

		events.put(eventId, now);
	}

	public synchronized boolean rememberIfNew(UUID eventId) {
		long now = clock.millis();

		events.entrySet().removeIf(entry -> now - entry.getValue() >= maxAgeMillis);

		if (events.containsKey(eventId)) {
			return false;
		}

		if (events.size() >= maxEntries) {
			UUID oldest = events.keySet().iterator().next();
			events.remove(oldest);
		}

		events.put(eventId, now);
		return true;
	}
}
