package com.gridweaver.simulator;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Validated limits keep the generator bounded; these are client limits, not capacity claims. */
record SimulatorOptions(String mode, String scenario, String deviceType, String host, int port,
        int devices, int connections, double eventsPerDevicePerSecond, double durationSeconds,
        double stormAfterSeconds, double stormFactor, double connectRatePerSecond,
        int connectTimeoutMs, double startupTimeoutSeconds, int writeTimeoutMs,
        int reconnectAttempts, int retryDelayMs, Path report, String identityMode, String devicePrefix,
        Path stateDirectory) {

    private static final Set<String> FLAGS = Set.of("--mode", "--scenario", "--device-type", "--host", "--port",
            "--devices", "--connections", "--events-per-device-per-second", "--duration-seconds",
            "--storm-after-seconds", "--storm-factor", "--connect-rate-per-second", "--connect-timeout-ms",
            "--startup-timeout-seconds", "--write-timeout-ms", "--reconnect-attempts", "--retry-delay-ms", "--report",
            "--identity-mode", "--device-prefix", "--state-dir");

    static SimulatorOptions parse(String[] args) {
        Map<String, String> values = new HashMap<>();
        for (int index = 0; index < args.length; index += 2) {
            String flag = args[index];
            if (!FLAGS.contains(flag) || index + 1 >= args.length || args[index + 1].startsWith("--")) {
                throw new IllegalArgumentException("unrecognised or incomplete argument: " + flag);
            }
            if (values.putIfAbsent(flag, args[index + 1]) != null) {
                throw new IllegalArgumentException("duplicate argument: " + flag);
            }
        }
        String mode = choice(values, "--mode", "sample", Set.of("sample", "tcp"));
        String scenario = choice(values, "--scenario", "both", Set.of("normal", "storm", "both"));
        String type = choice(values, "--device-type", mode.equals("sample") ? "solar" : "mixed",
                Set.of("solar", "battery", "consumer", "mixed"));
        if (mode.equals("sample")) {
            for (String flag : values.keySet()) {
                if (!Set.of("--mode", "--scenario", "--device-type").contains(flag)) {
                    throw new IllegalArgumentException(flag + " is only available with --mode tcp");
                }
            }
        }
        int devices = integer(values, "--devices", 100, 1, 50_000);
        int connections = integer(values, "--connections", Math.min(devices, 100), 1, 10_000);
        if (devices < connections) throw new IllegalArgumentException("--devices must be >= --connections");
        double duration = number(values, "--duration-seconds", 10, 0.05, 86_400);
        double stormAfter = number(values, "--storm-after-seconds", duration / 2, 0, duration);
        String host = values.getOrDefault("--host", "127.0.0.1");
        if (host.isBlank() || host.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("--host must be a nonblank hostname or IP address");
        }
        Path report = values.containsKey("--report") ? Path.of(values.get("--report")).toAbsolutePath() : null;
        if (mode.equals("tcp") && report == null) throw new IllegalArgumentException("--report <file.json> is required in TCP mode");
        String identityMode = choice(values, "--identity-mode", "persistent", Set.of("persistent", "isolated"));
        String devicePrefix = values.getOrDefault("--device-prefix", "sim");
        if (!devicePrefix.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,39}")) {
            throw new IllegalArgumentException("--device-prefix must be 1-40 ASCII letters/digits/_/-, starting with a letter or digit");
        }
        Path projectRoot = Path.of(System.getProperty("gridweaver.root", System.getProperty("user.dir")));
        Path stateDirectory = values.containsKey("--state-dir") ? Path.of(values.get("--state-dir"))
                : projectRoot.resolve(".tools").resolve("simulator-state");
        stateDirectory = stateDirectory.toAbsolutePath().normalize();
        return new SimulatorOptions(mode, scenario, type, host,
                integer(values, "--port", 9000, 1, 65_535), devices, connections,
                number(values, "--events-per-device-per-second", 1, 0.01, 1000), duration, stormAfter,
                number(values, "--storm-factor", 0.1, 0, 1),
                number(values, "--connect-rate-per-second", 1000, 0.1, 50_000),
                integer(values, "--connect-timeout-ms", 3000, 1, 60_000),
                number(values, "--startup-timeout-seconds", 120, 0.05, 3600),
                integer(values, "--write-timeout-ms", 5000, 1, 60_000),
                integer(values, "--reconnect-attempts", 2, 0, 20),
                integer(values, "--retry-delay-ms", 100, 0, 60_000), report, identityMode, devicePrefix, stateDirectory);
    }

    Map<String, Object> reportConfig() {
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("host", host); result.put("port", port); result.put("devices", devices);
        result.put("connections", connections); result.put("deviceType", deviceType);
        result.put("scenario", scenario); result.put("eventsPerDevicePerSecond", eventsPerDevicePerSecond);
        result.put("durationSeconds", durationSeconds); result.put("stormAfterSeconds", stormAfterSeconds);
        result.put("stormFactor", stormFactor); result.put("connectRatePerSecond", connectRatePerSecond);
        result.put("connectTimeoutMs", connectTimeoutMs); result.put("startupTimeoutSeconds", startupTimeoutSeconds);
        result.put("writeTimeoutMs", writeTimeoutMs); result.put("reconnectAttempts", reconnectAttempts);
        result.put("retryDelayMs", retryDelayMs); result.put("report", report.toString());
        result.put("identityMode", identityMode);
        result.put("devicePrefix", identityMode.equals("persistent") ? devicePrefix : null);
        result.put("stateDirectory", identityMode.equals("persistent") ? stateDirectory.toString() : null);
        return result;
    }

    private static String choice(Map<String, String> values, String flag, String fallback, Set<String> choices) {
        String value = values.getOrDefault(flag, fallback).toLowerCase(Locale.ROOT);
        if (!choices.contains(value)) throw new IllegalArgumentException(flag + " must be one of " + choices);
        return value;
    }

    private static int integer(Map<String, String> values, String flag, int fallback, int minimum, int maximum) {
        String text = values.get(flag);
        try {
            int value = text == null ? fallback : Integer.parseInt(text);
            if (value < minimum || value > maximum) throw new NumberFormatException();
            return value;
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException(flag + " must be an integer from " + minimum + " through " + maximum);
        }
    }

    private static double number(Map<String, String> values, String flag, double fallback, double minimum, double maximum) {
        String text = values.get(flag);
        try {
            double value = text == null ? fallback : Double.parseDouble(text);
            if (!Double.isFinite(value) || value < minimum || value > maximum) throw new NumberFormatException();
            return value;
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException(flag + " must be a finite number from " + minimum + " through " + maximum);
        }
    }
}
