package com.gridweaver.simulator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** The solar subset of the draft telemetry-v1 contract. No backend state decisions. */
public record SolarTelemetryEvent(
        UUID eventId,
        String deviceId,
        String regionId,
        long sequence,
        Instant observedAt,
        BigDecimal generationKw,
        boolean fault,
        Scenario scenario) {

    public static final long MAX_SEQUENCE = 9_007_199_254_740_991L;
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,63}");
    private static final Instant EARLIEST_TIME = Instant.parse("0001-01-01T00:00:00Z");
    private static final Instant LATEST_TIME_EXCLUSIVE = Instant.parse("+10000-01-01T00:00:00Z");

    public enum Scenario {
        NORMAL, STORM
    }

    public SolarTelemetryEvent {
        Objects.requireNonNull(eventId, "eventId");
        requireIdentifier(deviceId, "deviceId");
        requireIdentifier(regionId, "regionId");
        if (sequence < 1 || sequence > MAX_SEQUENCE) {
            throw new IllegalArgumentException("sequence must be between 1 and " + MAX_SEQUENCE);
        }
        Objects.requireNonNull(observedAt, "observedAt");
        if (observedAt.isBefore(EARLIEST_TIME) || !observedAt.isBefore(LATEST_TIME_EXCLUSIVE)) {
            throw new IllegalArgumentException("observedAt must have a four-digit UTC year from 0001 to 9999");
        }
        Objects.requireNonNull(generationKw, "generationKw");
        if (generationKw.signum() < 0) {
            throw new IllegalArgumentException("generationKw must not be negative");
        }
        Objects.requireNonNull(scenario, "scenario");
    }

    private static void requireIdentifier(String value, String name) {
        Objects.requireNonNull(value, name);
        if (!IDENTIFIER.matcher(value).matches()) {
            throw new IllegalArgumentException(name + " must match " + IDENTIFIER.pattern());
        }
    }

    /**
     * All text values are typed UUID/Instant/enum or restricted identifiers, so
     * they cannot contain quotes, backslashes or control characters. Keep this
     * limited writer scoped to this fixed event; arbitrary text needs a JSON library.
     */
    public String toJson() {
        return String.format(Locale.ROOT,
                "{\"schemaVersion\":\"1.0\",\"eventId\":\"%s\",\"deviceId\":\"%s\","
                        + "\"regionId\":\"%s\",\"deviceType\":\"SOLAR\",\"sequence\":%d,"
                        + "\"observedAt\":\"%s\",\"generationKw\":%s,\"fault\":%s,\"scenario\":\"%s\"}",
                eventId, deviceId, regionId, sequence, observedAt,
                generationKw.toPlainString(), fault, scenario.name());
    }
}
