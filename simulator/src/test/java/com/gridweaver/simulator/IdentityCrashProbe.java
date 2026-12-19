package com.gridweaver.simulator;

import java.nio.file.Path;
import java.util.UUID;

/** Test-only subprocess: deliberately halts without closing its namespace lock. */
public final class IdentityCrashProbe {
    public static void main(String[] args) throws Exception {
        Path directory = Path.of(args[0]);
        SimulatorOptions options = SimulatorOptions.parse(new String[] {"--mode", "tcp", "--device-prefix", "crash",
                "--state-dir", directory.toString(), "--devices", "2", "--connections", "1", "--device-type", "solar",
                "--duration-seconds", "0.1", "--events-per-device-per-second", "10",
                "--report", directory.resolve("unused-report.json").toString()});
        SimulatorIdentity identity = SimulatorIdentity.reserve(options, UUID.randomUUID().toString());
        System.out.println(identity.first(0) + "," + identity.last(0));
        System.out.flush();
        Runtime.getRuntime().halt(23);
    }
}
