package com.gridweaver.backend.ingestion;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DuplicateEventIdCacheTest {

	private static class MutableClock extends Clock {

		private Instant currentTime;

		MutableClock(Instant currentTime) {
			this.currentTime = currentTime;
		}

		public void advance(Duration duration) {
			currentTime = currentTime.plus(duration);
		}

		@Override
		public ZoneOffset getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(java.time.ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return currentTime;
		}
	}

	@Test
	void shouldExpireOldEventId() {

		MutableClock clock = new MutableClock(Instant.parse("2026-12-29T10:00:00Z"));

		DuplicateEventIdCache cache = new DuplicateEventIdCache(clock, Duration.ofMinutes(10), 100);

		UUID eventId = UUID.randomUUID();

		cache.remember(eventId);

		assertTrue(cache.contains(eventId));

		clock.advance(Duration.ofMinutes(11));

		assertFalse(cache.contains(eventId));
	}

	@Test
	void shouldEvictOldestEventWhenCacheIsFull() {
		MutableClock clock = new MutableClock(
			    Instant.parse("2026-12-29T10:00:00Z")
			);

			DuplicateEventIdCache cache = new DuplicateEventIdCache(
			    clock,
			    Duration.ofMinutes(10),
			    2
			);
			UUID firstId = UUID.randomUUID();
		    UUID secondId = UUID.randomUUID();
		    UUID thirdId = UUID.randomUUID();
		    cache.remember(firstId);
		    cache.remember(secondId);
		    cache.remember(thirdId);
		    assertFalse(cache.contains(firstId));
		    assertTrue(cache.contains(secondId));
		    assertTrue(cache.contains(thirdId));
	}
}
