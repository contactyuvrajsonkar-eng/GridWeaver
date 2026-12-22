package com.gridweaver.simulator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

import com.gridweaver.simulator.SolarTelemetryEvent.Scenario;

/** Type-specific telemetry only; it does not implement backend battery state decisions. */
record DeviceTelemetryEvent(UUID eventId, String deviceId, String regionId, String deviceType,
        long sequence, Instant observedAt, BigDecimal generationKw, BigDecimal demandKw,
        BigDecimal batterySocPct, BigDecimal batteryPowerKw, boolean fault, Scenario scenario) {

    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,63}");
    private static final Instant EARLIEST_TIME = Instant.parse("0001-01-01T00:00:00Z");
    private static final Instant LATEST_TIME_EXCLUSIVE = Instant.parse("+10000-01-01T00:00:00Z");
    private static final BigDecimal SOLAR_NORMAL = new BigDecimal("5.0");
    private static final BigDecimal CONSUMER_DEMAND = new BigDecimal("3.0");
    private static final BigDecimal BATTERY_SOC = new BigDecimal("60.0");
    private static final BigDecimal BATTERY_CHARGING = new BigDecimal("-1.0");
    private static final BigDecimal BATTERY_DISCHARGING = new BigDecimal("2.0");

    DeviceTelemetryEvent {
        Objects.requireNonNull(eventId, "eventId");
        if (deviceId == null || !IDENTIFIER.matcher(deviceId).matches()
                || regionId == null || !IDENTIFIER.matcher(regionId).matches()) {
            throw new IllegalArgumentException("deviceId and regionId must be safe identifiers of 1-64 characters");
        }
        if (sequence < 1 || sequence > SolarTelemetryEvent.MAX_SEQUENCE) throw new IllegalArgumentException("invalid sequence");
        Objects.requireNonNull(observedAt, "observedAt");
        if (observedAt.isBefore(EARLIEST_TIME) || !observedAt.isBefore(LATEST_TIME_EXCLUSIVE)) {
            throw new IllegalArgumentException("observedAt must have a four-digit UTC year");
        }
        Objects.requireNonNull(scenario, "scenario");
        switch (deviceType) {
            case "SOLAR" -> {
                requireNonnegative(generationKw, "generationKw");
                if (demandKw != null || batterySocPct != null || batteryPowerKw != null) throw new IllegalArgumentException("solar fields only");
            }
            case "CONSUMER" -> {
                requireNonnegative(demandKw, "demandKw");
                if (generationKw != null || batterySocPct != null || batteryPowerKw != null) throw new IllegalArgumentException("consumer fields only");
            }
            case "BATTERY" -> {
                Objects.requireNonNull(batterySocPct, "batterySocPct");
                Objects.requireNonNull(batteryPowerKw, "batteryPowerKw");
                if (batterySocPct.signum() < 0 || batterySocPct.compareTo(BigDecimal.valueOf(100)) > 0) throw new IllegalArgumentException("SOC must be 0-100");
                if (generationKw != null || demandKw != null) throw new IllegalArgumentException("battery fields only");
            }
            default -> throw new IllegalArgumentException("unknown deviceType");
        }
    }

    static DeviceTelemetryEvent generate(UUID eventId, String deviceId, int index, String requestedType,
            long sequence, Instant instant, Scenario scenario, double stormFactor) {
        String type = requestedType.equals("mixed")
                ? switch (index % 3) { case 0 -> "SOLAR"; case 1 -> "BATTERY"; default -> "CONSUMER"; }
                : switch (requestedType) {
                    case "solar" -> "SOLAR";
                    case "consumer" -> "CONSUMER";
                    case "battery" -> "BATTERY";
                    default -> requestedType.toUpperCase(Locale.ROOT);
                };
        BigDecimal solar = type.equals("SOLAR") ? SOLAR_NORMAL : null;
        if (solar != null && scenario == Scenario.STORM) solar = solar.multiply(BigDecimal.valueOf(stormFactor));
        return new DeviceTelemetryEvent(eventId, deviceId, index % 2 == 0 ? "zone-a" : "zone-b", type,
                sequence, instant, solar, type.equals("CONSUMER") ? CONSUMER_DEMAND : null,
                type.equals("BATTERY") ? BATTERY_SOC : null,
                type.equals("BATTERY") ? (scenario == Scenario.STORM ? BATTERY_DISCHARGING : BATTERY_CHARGING) : null,
                false, scenario);
    }

    String toJson() {
        // The constructor restricts every string to a typed UUID/Instant/enum or
        // safe identifier. This fixed writer is not for arbitrary user text.
        StringBuilder json = new StringBuilder(320).append("{\"schemaVersion\":\"1.0\",\"eventId\":\"")
                .append(eventId).append("\",\"deviceId\":\"").append(deviceId)
                .append("\",\"regionId\":\"").append(regionId).append("\",\"deviceType\":\"").append(deviceType)
                .append("\",\"sequence\":").append(sequence).append(",\"observedAt\":\"").append(observedAt)
                .append("\",\"fault\":").append(fault);
        if (generationKw != null) json.append(",\"generationKw\":").append(generationKw);
        if (demandKw != null) json.append(",\"demandKw\":").append(demandKw);
        if (batterySocPct != null) json.append(",\"batterySocPct\":").append(batterySocPct);
        if (batteryPowerKw != null) json.append(",\"batteryPowerKw\":").append(batteryPowerKw);
        return json.append(",\"scenario\":\"").append(scenario.name()).append("\"}").toString();
    }

    private static void requireNonnegative(BigDecimal value, String name) {
        if (value == null || value.signum() < 0) throw new IllegalArgumentException(name + " must be nonnegative");
    }
}
