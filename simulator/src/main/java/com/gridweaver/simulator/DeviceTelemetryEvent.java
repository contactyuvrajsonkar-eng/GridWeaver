package com.gridweaver.simulator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

import com.gridweaver.simulator.SolarTelemetryEvent.Scenario;

/** Type-specific telemetry only; it does not implement backend battery state decisions. */
record DeviceTelemetryEvent(UUID eventId, String deviceId, String regionId, String deviceType,
        long sequence, Instant observedAt, BigDecimal generationKw, BigDecimal demandKw,
        BigDecimal batterySocPct, BigDecimal batteryPowerKw, boolean fault, Scenario scenario) {

    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,63}");

    DeviceTelemetryEvent {
        Objects.requireNonNull(eventId, "eventId");
        if (deviceId == null || !IDENTIFIER.matcher(deviceId).matches()
                || regionId == null || !IDENTIFIER.matcher(regionId).matches()) {
            throw new IllegalArgumentException("deviceId and regionId must be safe identifiers of 1-64 characters");
        }
        if (sequence < 1 || sequence > SolarTelemetryEvent.MAX_SEQUENCE) throw new IllegalArgumentException("invalid sequence");
        Objects.requireNonNull(observedAt, "observedAt");
        if (observedAt.atOffset(java.time.ZoneOffset.UTC).getYear() < 1
                || observedAt.atOffset(java.time.ZoneOffset.UTC).getYear() > 9999) {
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
                : requestedType.toUpperCase(Locale.ROOT);
        BigDecimal solar = type.equals("SOLAR") ? new BigDecimal("5.0") : null;
        if (solar != null && scenario == Scenario.STORM) solar = solar.multiply(BigDecimal.valueOf(stormFactor));
        return new DeviceTelemetryEvent(eventId, deviceId, index % 2 == 0 ? "zone-a" : "zone-b", type,
                sequence, instant, solar, type.equals("CONSUMER") ? new BigDecimal("3.0") : null,
                type.equals("BATTERY") ? new BigDecimal("60.0") : null,
                type.equals("BATTERY") ? new BigDecimal(scenario == Scenario.STORM ? "2.0" : "-1.0") : null,
                false, scenario);
    }

    String toJson() {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("schemaVersion", "1.0"); json.put("eventId", eventId.toString());
        json.put("deviceId", deviceId); json.put("regionId", regionId); json.put("deviceType", deviceType);
        json.put("sequence", sequence); json.put("observedAt", observedAt.toString()); json.put("fault", fault);
        if (generationKw != null) json.put("generationKw", generationKw);
        if (demandKw != null) json.put("demandKw", demandKw);
        if (batterySocPct != null) json.put("batterySocPct", batterySocPct);
        if (batteryPowerKw != null) json.put("batteryPowerKw", batteryPowerKw);
        json.put("scenario", scenario.name());
        return Json.write(json);
    }

    private static void requireNonnegative(BigDecimal value, String name) {
        if (value == null || value.signum() < 0) throw new IllegalArgumentException(name + " must be nonnegative");
    }
}
