package com.gridweaver.simulator;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SimulatorIdentityTest {
    @TempDir Path temporary;

    @Test
    void unusedReservedSlotsAreSkippedAndNewDevicesStartNaturally() throws Exception {
        SimulatorOptions firstOptions = options("stable", 2, "solar");
        long last;
        try (SimulatorIdentity first = reserve(firstOptions)) {
            assertEquals(1, first.first(0));
            assertEquals(1, first.first(1));
            last = first.last(0);
        }
        // No event was emitted: a reserved but unused range must still be burned.
        try (SimulatorIdentity second = reserve(options("stable", 1, "solar"))) {
            assertEquals(last + 1, second.first(0));
        }
        try (SimulatorIdentity third = reserve(options("stable", 3, "solar"))) {
            assertTrue(third.first(0) > last + 1);
            assertEquals(last + 1, third.first(1), "temporarily unused devices retain their own high water");
            assertEquals(1, third.first(2), "a genuinely new device has no previous stream");
        }
    }

    @Test
    void abruptProcessHaltAfterReservationCannotReuseItsRange() throws Exception {
        Path state = temporary.resolve("crash-state");
        Process child = crashProbe(state);
        assertTrue(child.waitFor(8, TimeUnit.SECONDS), "crash probe should finish boundedly");
        assertEquals(23, child.exitValue(), new String(child.getErrorStream().readAllBytes()));
        String[] range = new String(child.getInputStream().readAllBytes()).trim().split(",");
        assertEquals("1", range[0]);
        long reserved = Long.parseLong(range[1]);
        try (SimulatorIdentity restarted = reserve(optionsAt(state, "crash", 2, "solar"))) {
            assertEquals(reserved + 1, restarted.first(0));
            assertEquals(reserved + 1, restarted.first(1));
        }
    }

    @Test
    void namespaceLockRejectsBothSameJvmAndAnotherProcess() throws Exception {
        Path state = temporary.resolve("lock-state");
        SimulatorOptions options = optionsAt(state, "crash", 2, "solar");
        try (SimulatorIdentity owner = reserve(options)) {
            IOException overlap = assertThrows(IOException.class, () -> reserve(options));
            assertTrue(overlap.getMessage().contains("already owned"));
            Process competitor = crashProbe(state);
            assertTrue(competitor.waitFor(8, TimeUnit.SECONDS));
            assertNotEquals(23, competitor.exitValue(), "a competing process must not reserve or emit");
            assertTrue(new String(competitor.getErrorStream().readAllBytes()).contains("already owned"));
        }
        assertDoesNotThrow(() -> { try (SimulatorIdentity ignored = reserve(options)) { } });
    }

    @Test
    void corruptAndMissingPrimaryStateFailClosedWithoutReset() throws Exception {
        for (String prefix : new String[] {"corrupt", "missing"}) {
            SimulatorOptions options = options(prefix, 1, "solar");
            try (SimulatorIdentity ignored = reserve(options)) { }
            Path primary = options.stateDirectory().resolve(prefix + ".state");
            if (prefix.equals("missing")) Files.delete(primary);
            else {
                byte[] data = Files.readAllBytes(primary);
                data[data.length - 1] ^= 1;
                Files.write(primary, data);
            }
            assertThrows(IOException.class, () -> reserve(options));
            assertTrue(Files.exists(options.stateDirectory().resolve(prefix + ".identity")));
            if (prefix.equals("missing")) assertFalse(Files.exists(primary), "must not recreate a missing existing namespace at sequence 1");
        }
    }

    @Test
    void validButRolledBackSnapshotOrPartialCommitFailsClosed() throws Exception {
        for (String suffix : new String[] {"state", "guard"}) {
            String prefix = "rollback-" + suffix;
            SimulatorOptions options = options(prefix, 1, "solar");
            try (SimulatorIdentity ignored = reserve(options)) { }
            Path snapshot = options.stateDirectory().resolve(prefix + "." + suffix);
            byte[] olderValidSnapshot = Files.readAllBytes(snapshot);
            try (SimulatorIdentity ignored = reserve(options)) { }
            // State rollback, or the guard lagging after a crash between atomic replacements.
            Files.write(snapshot, olderValidSnapshot);
            IOException error = assertThrows(IOException.class, () -> reserve(options));
            assertTrue(error.getMessage().contains("mismatch"));
            assertArrayEquals(olderValidSnapshot, Files.readAllBytes(snapshot), "fail closed without silent repair/reset");
        }
    }

    @Test
    void deviceTypeChangesAndSequenceOverflowAreRejected() throws Exception {
        SimulatorOptions options = options("capacity", 1, "solar");
        String namespace;
        try (SimulatorIdentity first = reserve(options)) { namespace = first.report().get("namespaceId").toString(); }
        assertThrows(IOException.class, () -> reserve(options("capacity", 1, "battery")));
        byte[] maximum = snapshot(namespace, "capacity", "solar", 1, SolarTelemetryEvent.MAX_SEQUENCE);
        Files.write(options.stateDirectory().resolve("capacity.state"), maximum);
        Files.write(options.stateDirectory().resolve("capacity.guard"), maximum);
        IOException overflow = assertThrows(IOException.class, () -> reserve(options));
        assertTrue(overflow.getMessage().contains("safe limit"));
    }

    @Test
    void defaultsArePersistentAndPrefixesMustBeSafe() {
        SimulatorOptions defaults = SimulatorOptions.parse(new String[] {"--mode", "tcp", "--report", "unused.json"});
        assertEquals("persistent", defaults.identityMode());
        assertEquals("sim", defaults.devicePrefix());
        for (String bad : new String[] {"", "../sim", "two devices", "-sim", "x".repeat(41)}) {
            assertThrows(IllegalArgumentException.class, () -> SimulatorOptions.parse(new String[] {
                    "--mode", "tcp", "--report", "unused.json", "--device-prefix", bad}));
        }
    }

    private SimulatorOptions options(String prefix, int devices, String type) {
        return optionsAt(temporary.resolve("state"), prefix, devices, type);
    }
    private SimulatorOptions optionsAt(Path state, String prefix, int devices, String type) {
        return SimulatorOptions.parse(new String[] {"--mode", "tcp", "--device-prefix", prefix,
                "--state-dir", state.toString(), "--devices", Integer.toString(devices), "--connections", "1",
                "--device-type", type, "--duration-seconds", "0.1", "--events-per-device-per-second", "10",
                "--report", temporary.resolve("unused.json").toString()});
    }
    private static SimulatorIdentity reserve(SimulatorOptions options) throws IOException {
        return SimulatorIdentity.reserve(options, UUID.randomUUID().toString());
    }
    private static Process crashProbe(Path state) throws Exception {
        Path executable = Path.of(System.getProperty("java.home"), "bin", System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java");
        String mainClasses = Path.of(SimulatorIdentity.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        String testClasses = Path.of(IdentityCrashProbe.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        return new ProcessBuilder(executable.toString(), "-Xms16m", "-Xmx64m", "-cp",
                mainClasses + java.io.File.pathSeparator + testClasses, IdentityCrashProbe.class.getName(), state.toString()).start();
    }
    private static byte[] snapshot(String namespace, String prefix, String type, long generation, long high) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream data = new DataOutputStream(bytes)) {
            data.writeInt(0x47575331); data.writeInt(1); data.writeUTF(namespace);
            data.writeUTF(prefix); data.writeUTF(type); data.writeLong(generation); data.writeInt(1); data.writeLong(high);
        }
        byte[] body = bytes.toByteArray();
        bytes.write(MessageDigest.getInstance("SHA-256").digest(body));
        return bytes.toByteArray();
    }
}
