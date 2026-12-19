package com.gridweaver.simulator;

import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

import com.gridweaver.simulator.SolarTelemetryEvent.Scenario;

/** Local sample events by default; bounded TCP load generation is explicitly opt-in. */
public final class SimulatorMain {
    private SimulatorMain() {
    }

    public static void main(String[] args) {
        PrintWriter out = new PrintWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8), true);
        PrintWriter err = new PrintWriter(new OutputStreamWriter(System.err, StandardCharsets.UTF_8), true);
        int status = run(args, Clock.systemUTC(), UUID::randomUUID, out, err);
        if (status != 0) {
            System.exit(status);
        }
    }

    static int run(String[] args, Clock clock, Supplier<UUID> eventIds, PrintWriter out, PrintWriter err) {
        if (args.length == 1 && "--help".equals(args[0])) {
            usage(out);
            return 0;
        }

        SimulatorOptions options;
        try {
            options = SimulatorOptions.parse(args);
        } catch (IllegalArgumentException error) {
            err.println("Error: " + error.getMessage());
            usage(err);
            return 2;
        }
        if (options.mode().equals("tcp")) return new TcpLoadSimulator(options, clock, eventIds, err).run();
        List<Scenario> scenarios = switch (options.scenario()) {
            case "normal" -> List.of(Scenario.NORMAL);
            case "storm" -> List.of(Scenario.STORM);
            default -> List.of(Scenario.NORMAL, Scenario.STORM);
        };

        for (Scenario scenario : scenarios) {
            if (!options.deviceType().equals("solar")) {
                List<String> types = options.deviceType().equals("mixed")
                        ? List.of("solar", "battery", "consumer") : List.of(options.deviceType());
                for (String type : types) {
                    out.println(DeviceTelemetryEvent.generate(eventIds.get(), type + "-0001", 0, type,
                            scenario == Scenario.NORMAL ? 1 : 2, clock.instant(), scenario, 0.1).toJson());
                }
                continue;
            }
            // Both modes describe the same sample device. Storm is a generation
            // drop, not a hardware failure. Sequences identify the two sample steps.
            SolarTelemetryEvent event = new SolarTelemetryEvent(
                    eventIds.get(), "solar-0001", "zone-a",
                    scenario == Scenario.NORMAL ? 1 : 2,
                    clock.instant(),
                    new BigDecimal(scenario == Scenario.NORMAL ? "5.0" : "0.5"),
                    false, scenario);
            out.println(event.toJson());
        }
        if (out.checkError()) {
            err.println("Error: could not write telemetry to stdout.");
            return 1;
        }
        return 0;
    }

    private static void usage(PrintWriter target) {
        target.println("Usage: run-simulator.cmd [--mode sample|tcp] [options] | --help");
        target.println("Default sample: --scenario normal|storm|both (both), --device-type solar|battery|consumer|mixed (solar).");
        target.println("No-args sample: solar-0001 normal 5.0 kW/sequence1, storm 0.5 kW/sequence2; no network traffic is sent.");
        target.println("TCP mode requires --report <file.json>; progress goes to stderr, not stdout.");
        target.println("  --host 127.0.0.1 --port 9000 --devices 100 --connections 100");
        target.println("  --device-type solar|battery|consumer|mixed (TCP default mixed)");
        target.println("  --events-per-device-per-second 1 --duration-seconds 10");
        target.println("  --scenario normal|storm|both --storm-after-seconds <half-duration> --storm-factor 0.1");
        target.println("  --connect-rate-per-second 1000 --connect-timeout-ms 3000 --startup-timeout-seconds 120");
        target.println("  --write-timeout-ms 5000 --reconnect-attempts 2 --retry-delay-ms 100");
        target.println("  --identity-mode persistent|isolated (TCP default persistent)");
        target.println("  --device-prefix sim --state-dir <project>/.tools/simulator-state (persistent mode)");
        target.println("Persistent mode holds a namespace lock and fsyncs sequence ranges before emission; restarts skip unused slots.");
        target.println("Keep all identity state intact; missing/corrupt/mismatched files fail closed, never auto-reset.");
        target.println("Use --identity-mode isolated explicitly for benchmarks needing fresh run identities.");
        target.println("Limits: 1-50000 devices, 1-10000 connections, devices>=connections; finite bounded duration 0.05-86400s.");
        target.println("All requested TCP connections must be established before the measurement duration starts.");
        target.println("Each connection has one virtual worker and owns its device sequences; JSONL is UTF-8 object+LF.");
        target.println("Rate is an upper pacing target per device. No unbounded queue/catch-up; missed slots are reported.");
        target.println("Port 9000 is a configurable client default, not proof an existing Harsh backend listens there.");
    }
}
