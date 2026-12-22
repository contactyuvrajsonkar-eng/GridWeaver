package com.gridweaver.simulator;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TcpSimulatorTest {
    @TempDir Path temporary;

    @Test
    void mixedDeviceSamplesHaveOnlyTheirOwnFieldsAndContractValues() {
        Result result = run("--device-type", "mixed");
        assertEquals(0, result.code());
        assertEquals(6, result.output().lines().count());
        for (String line : result.output().lines().toList()) validateEvent(line);
        String batteryNormal = result.output().lines().filter(line -> line.contains("\"deviceType\":\"BATTERY\""))
                .findFirst().orElseThrow();
        assertTrue(batteryNormal.contains("\"batteryPowerKw\":-1.0"));
        assertTrue(result.output().contains("\"batteryPowerKw\":2.0"));
    }

    @Test
    void loopbackTcpUsesJsonLinesOneOwnerPerDeviceIncreasingSequencesAndStorm() throws Exception {
        Path report = temporary.resolve("mixed-run.json");
        try (Collector collector = new Collector(false)) {
            Result result = run(tcp(collector.port(), report, "--devices", "6", "--connections", "2",
                    "--device-type", "mixed", "--events-per-device-per-second", "20",
                    "--duration-seconds", "0.6", "--storm-after-seconds", "0.25"));
            assertEquals(0, result.code(), result.error());
            assertEquals("", result.output(), "load mode must not flood stdout");
            String summary = Files.readString(report);
            long sent = longField(summary, "framesSent");
            collector.awaitFrames(sent);
            assertEquals(sent, collector.frames.size());
            assertEquals(2, longField(summary, "connectedBeforeMeasurement"));
            assertEquals(2, longField(summary, "measurementMinConnections"));
            assertTrue(doubleField(summary, "measurementElapsedSeconds") >= 0.6);
            assertEquals(0, longField(summary, "framesFailed"));
            assertEquals(0, longField(summary, "framesPending"));
            assertEquals(sent, longField(summary, "framesSubmitted"));
            assertScheduleAccounting(summary);
            assertEquals(72, longField(summary, "plannedScheduleSlots"));
            assertEquals(0, longField(summary, "unreachedScheduleSlots"));
            assertEquals(6, longField(summary, "distinctStormDevicesSent"));
            assertTrue(longField(summary, "normalFramesSent") > 0);
            assertTrue(longField(summary, "stormFramesSent") > 0);
            assertTrue(summary.contains("\"allStormDevicesSentAt\":\""));
            Map<String, Long> sequences = new HashMap<>();
            Map<String, Integer> owner = new HashMap<>();
            Map<String, Set<String>> scenarios = new HashMap<>();
            Set<String> eventIds = new HashSet<>();
            Set<String> types = new HashSet<>();
            for (Frame frame : collector.frames) {
                validateEvent(frame.line());
                String device = textField(frame.line(), "deviceId");
                long sequence = longField(frame.line(), "sequence");
                assertTrue(sequence > sequences.getOrDefault(device, 0L));
                sequences.put(device, sequence);
                assertEquals(owner.computeIfAbsent(device, ignored -> frame.connection()), frame.connection());
                assertTrue(eventIds.add(textField(frame.line(), "eventId")));
                scenarios.computeIfAbsent(device, ignored -> new HashSet<>()).add(textField(frame.line(), "scenario"));
                types.add(textField(frame.line(), "deviceType"));
                if (frame.line().contains("\"deviceType\":\"SOLAR\"")) {
                    double expected = textField(frame.line(), "scenario").equals("STORM") ? 0.5 : 5.0;
                    assertEquals(expected, doubleField(frame.line(), "generationKw"), 0.000001);
                }
            }
            assertEquals(6, sequences.size());
            assertEquals(Set.of("SOLAR", "BATTERY", "CONSUMER"), types);
            scenarios.values().forEach(found -> assertEquals(Set.of("NORMAL", "STORM"), found));
        }
    }

    @Test
    void disconnectedReceiverCausesReportedReconnectWithoutDeviceSequenceReset() throws Exception {
        Path report = temporary.resolve("reconnect.json");
        try (Collector collector = new Collector(true)) {
            Result result = run(tcp(collector.port(), report, "--devices", "1", "--connections", "1",
                    "--device-type", "solar", "--events-per-device-per-second", "20",
                    "--duration-seconds", "0.6", "--retry-delay-ms", "1"));
            assertEquals(0, result.code(), result.error());
            String summary = Files.readString(report);
            assertTrue(longField(summary, "reconnects") >= 1, summary);
            assertTrue(longField(summary, "sendErrors") >= 1, summary);
            assertTrue(longField(summary, "framesRetried") >= 1, summary);
            assertEquals(0, longField(summary, "framesPending"));
            Thread.sleep(100);
            long previous = 0;
            String deviceId = null;
            for (Frame frame : collector.frames) {
                long sequence = longField(frame.line(), "sequence");
                assertTrue(sequence > previous, "reconnect must not reset the per-device stream");
                previous = sequence;
                if (deviceId == null) deviceId = textField(frame.line(), "deviceId");
                assertEquals(deviceId, textField(frame.line(), "deviceId"));
            }
            assertTrue(collector.frames.size() >= 2);
        }
    }

    @Test
    void refusedConnectionFailsBoundedlyAndStillWritesAnHonestReport() throws Exception {
        int unusedPort;
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            unusedPort = socket.getLocalPort();
        }
        Path report = temporary.resolve("refused.json");
        Result result = assertTimeoutPreemptively(Duration.ofSeconds(4), () -> run(tcp(unusedPort, report,
                "--devices", "1", "--connections", "1", "--reconnect-attempts", "0",
                "--connect-timeout-ms", "50", "--startup-timeout-seconds", "0.5", "--duration-seconds", "0.1")));
        assertEquals(1, result.code());
        assertEquals("", result.output());
        String summary = Files.readString(report);
        assertEquals("FAILED", textField(summary, "status"));
        assertEquals(0, longField(summary, "connectedBeforeMeasurement"));
        assertEquals(0, longField(summary, "framesSubmitted"));
        assertEquals(0, longField(summary, "framesPending"));
        assertTrue(longField(summary, "connectFailures") >= 1);
        assertScheduleAccounting(summary);
        assertEquals(0, longField(summary, "eligibleScheduleSlots"));
    }

    @Test
    void independentRunsUseDifferentSafeDevicePrefixes() throws Exception {
        List<String> prefixes = new ArrayList<>();
        try (Collector collector = new Collector(false)) {
            for (int index = 0; index < 2; index++) {
                Path report = temporary.resolve("identity-" + index + ".json");
                Result result = run(tcp(collector.port(), report, "--devices", "1", "--connections", "1",
                        "--duration-seconds", "0.1", "--scenario", "normal"));
                assertEquals(0, result.code(), result.error());
                prefixes.add(textField(Files.readString(report), "devicePrefix"));
            }
        }
        assertNotEquals(prefixes.get(0), prefixes.get(1));
        prefixes.forEach(prefix -> assertTrue(prefix.matches("[A-Za-z0-9_-]{1,50}")));
    }

    @Test
    void ordinaryPersistentTcpRestartKeepsPhysicalDeviceAndAdvancesPastReservedHighWater() throws Exception {
        Path state = temporary.resolve("restart-state");
        List<String> firstRun = new ArrayList<>();
        try (Collector collector = new Collector(false)) {
            Path report1 = temporary.resolve("persistent-first.json");
            Result firstResult = run("--mode", "tcp", "--port", Integer.toString(collector.port()),
                    "--device-prefix", "physical", "--state-dir", state.toString(), "--devices", "1", "--connections", "1",
                    "--device-type", "solar", "--scenario", "normal", "--duration-seconds", "0.15",
                    "--events-per-device-per-second", "20", "--report", report1.toString());
            assertEquals(0, firstResult.code(), firstResult.error());
            collector.awaitFrames(longField(Files.readString(report1), "framesSent"));
            collector.frames.forEach(frame -> firstRun.add(frame.line()));
            long highestReserved = longField(Files.readString(report1), "reservedThroughMax");
            long lastSent = firstRun.stream().mapToLong(line -> longField(line, "sequence")).max().orElseThrow();
            assertEquals(1, longField(firstRun.get(0), "sequence"));
            int firstCount = collector.frames.size();
            Path report2 = temporary.resolve("persistent-second.json");
            Result secondResult = run("--mode", "tcp", "--port", Integer.toString(collector.port()),
                    "--device-prefix", "physical", "--state-dir", state.toString(), "--devices", "1", "--connections", "1",
                    "--device-type", "solar", "--scenario", "normal", "--duration-seconds", "0.15",
                    "--events-per-device-per-second", "20", "--report", report2.toString());
            assertEquals(0, secondResult.code(), secondResult.error());
            collector.awaitFrames(firstCount + longField(Files.readString(report2), "framesSent"));
            String resumed = collector.frames.get(firstCount).line();
            assertEquals("physical-d0", textField(resumed, "deviceId"));
            assertEquals(textField(firstRun.get(0), "deviceId"), textField(resumed, "deviceId"));
            assertTrue(longField(resumed, "sequence") > lastSent);
            assertEquals(highestReserved + 1, longField(resumed, "sequence"));
            assertEquals("persistent", textField(Files.readString(report2), "identityMode"));
        }
    }

    @Test
    void controllerInterruptionClosesOwnSocketsAndWritesInterruptedReport() throws Exception {
        Path report = temporary.resolve("interrupted.json");
        try (Collector collector = new Collector(false)) {
            AtomicReference<Result> result = new AtomicReference<>();
            Thread controller = Thread.ofPlatform().start(() -> result.set(run(tcp(collector.port(), report,
                    "--devices", "2", "--connections", "1", "--duration-seconds", "5"))));
            collector.awaitFrames(1);
            assertFalse(collector.frames.isEmpty());
            controller.interrupt();
            controller.join(4000);
            assertFalse(controller.isAlive(), "interrupted run must stop boundedly");
            assertEquals(130, result.get().code());
            String summary = Files.readString(report);
            assertEquals("INTERRUPTED", textField(summary, "status"));
            assertEquals(0, longField(summary, "framesPending"));
            assertEquals(0, longField(summary, "activeConnectionsAtEnd"));
            assertScheduleAccounting(summary);
            assertTrue(longField(summary, "unreachedScheduleSlots") > 0);
        }
    }

    @Test
    void generationStallAcrossDeadlineCountsTerminalSlotsWithoutCatchupOrLateWireFrames() throws Exception {
        Path report = temporary.resolve("deadline-stall.json");
        try (Collector collector = new Collector(false)) {
            StringWriter output = new StringWriter();
            StringWriter errors = new StringWriter();
            int code = SimulatorMain.run(tcp(collector.port(), report, "--devices", "1", "--connections", "1",
                    "--device-type", "solar", "--events-per-device-per-second", "4", "--duration-seconds", "0.5"),
                    Clock.systemUTC(), () -> {
                        try { Thread.sleep(750); }
                        catch (InterruptedException error) { throw new IllegalStateException(error); }
                        return UUID.randomUUID();
                    }, new PrintWriter(output, true), new PrintWriter(errors, true));
            assertEquals(1, code, errors.toString());
            String summary = Files.readString(report);
            assertEquals("COMPLETED_WITH_ERRORS", textField(summary, "status"));
            assertEquals(2, longField(summary, "plannedScheduleSlots"));
            assertEquals(2, longField(summary, "eligibleScheduleSlots"));
            assertEquals(1, longField(summary, "framesSubmitted"));
            assertEquals(1, longField(summary, "framesFailed"));
            assertEquals(0, longField(summary, "framesSent"));
            assertEquals(1, longField(summary, "skippedScheduleSlots"));
            assertEquals(0, longField(summary, "overdueSlotsObservedDuringRun"));
            assertTrue(collector.frames.isEmpty(), "must not send a catch-up frame after deadline");
            assertScheduleAccounting(summary);
        }
    }

    @Test
    void invalidLoadArgumentsFailBeforeAnyOutputOrRunReport() {
        for (String[] args : new String[][] {
                {"--mode", "tcp"},
                {"--mode", "tcp", "--report", "ignored.json", "--devices", "1", "--connections", "2"},
                {"--mode", "tcp", "--report", "ignored.json", "--devices", "50001"},
                {"--mode", "tcp", "--report", "ignored.json", "--connections", "10001"},
                {"--mode", "tcp", "--report", "ignored.json", "--duration-seconds", "NaN"},
                {"--mode", "tcp", "--report", "ignored.json", "--events-per-device-per-second", "Infinity"},
                {"--mode", "tcp", "--report", "ignored.json", "--storm-factor", "1.1"},
                {"--mode", "tcp", "--report", "ignored.json", "--port", "0"},
                {"--mode", "tcp", "--report", "ignored.json", "--duration-seconds", "0"},
                {"--mode", "tcp", "--report", "ignored.json", "--reconnect-attempts", "-1"},
                {"--mode", "tcp", "--report", "ignored.json", "--scenario", "snow"},
                {"--mode", "tcp", "--report", "ignored.json", "--device-type", "generator"},
                {"--devices", "3"}, {"--scenario", "normal", "--scenario", "storm"}}) {
            Result result = run(args);
            assertEquals(2, result.code(), java.util.Arrays.toString(args));
            assertEquals("", result.output());
            assertTrue(result.error().contains("Usage:"));
        }
    }

    private static void validateEvent(String json) {
        assertTrue(json.startsWith("{") && json.endsWith("}"));
        assertFalse(json.contains("\r"));
        UUID.fromString(textField(json, "eventId"));
        Instant.parse(textField(json, "observedAt"));
        assertEquals("1.0", textField(json, "schemaVersion"));
        assertTrue(textField(json, "deviceId").matches("[A-Za-z0-9][A-Za-z0-9_-]{0,63}"));
        assertTrue(longField(json, "sequence") > 0);
        assertTrue(json.contains("\"fault\":false"));
        switch (textField(json, "deviceType")) {
            case "SOLAR" -> {
                assertTrue(doubleField(json, "generationKw") >= 0);
                assertFalse(json.contains("\"demandKw\"") || json.contains("\"batterySocPct\""));
            }
            case "CONSUMER" -> {
                assertTrue(doubleField(json, "demandKw") >= 0);
                assertFalse(json.contains("\"generationKw\"") || json.contains("\"batterySocPct\""));
            }
            case "BATTERY" -> {
                double soc = doubleField(json, "batterySocPct");
                assertTrue(soc >= 0 && soc <= 100);
                assertTrue(Double.isFinite(doubleField(json, "batteryPowerKw")));
                assertFalse(json.contains("\"generationKw\"") || json.contains("\"demandKw\""));
            }
            default -> fail("unknown device type");
        }
    }

    private static String[] tcp(int port, Path report, String... extra) {
        List<String> args = new ArrayList<>(List.of("--mode", "tcp", "--identity-mode", "isolated", "--host", "127.0.0.1", "--port",
                Integer.toString(port), "--report", report.toString()));
        args.addAll(List.of(extra));
        return args.toArray(String[]::new);
    }

    private static Result run(String... args) {
        StringWriter output = new StringWriter();
        StringWriter error = new StringWriter();
        int code = SimulatorMain.run(args, Clock.systemUTC(), UUID::randomUUID,
                new PrintWriter(output, true), new PrintWriter(error, true));
        return new Result(code, output.toString(), error.toString());
    }

    private record Result(int code, String output, String error) { }
    private record Frame(int connection, String line) { }

    private static String field(String json, String name) {
        Matcher match = Pattern.compile("\\\"" + Pattern.quote(name) + "\\\":(\\\"[^\\\"]*\\\"|-?[0-9]+(?:\\.[0-9]+)?(?:[Ee][+-]?[0-9]+)?|true|false|null)").matcher(json);
        assertTrue(match.find(), "missing field " + name + " in " + json);
        return match.group(1);
    }
    private static String textField(String json, String name) {
        String value = field(json, name);
        return value.substring(1, value.length() - 1);
    }
    private static long longField(String json, String name) { return new BigDecimal(field(json, name)).longValueExact(); }
    private static double doubleField(String json, String name) { return Double.parseDouble(field(json, name)); }
    private static void assertScheduleAccounting(String json) {
        assertEquals(longField(json, "plannedScheduleSlots"),
                longField(json, "eligibleScheduleSlots") + longField(json, "unreachedScheduleSlots"));
        assertEquals(longField(json, "eligibleScheduleSlots"),
                longField(json, "framesSubmitted") + longField(json, "skippedScheduleSlots"));
        assertEquals(longField(json, "framesSubmitted"), longField(json, "framesSent")
                + longField(json, "framesFailed") + longField(json, "framesPending"));
        assertEquals("true", field(json, "scheduleAccountingComplete"));
    }

    private static final class Collector implements AutoCloseable {
        final List<Frame> frames = new CopyOnWriteArrayList<>();
        final List<Socket> sockets = new CopyOnWriteArrayList<>();
        final List<Thread> readers = new CopyOnWriteArrayList<>();
        final ServerSocket server;
        final Thread accepting;
        final AtomicBoolean stopped = new AtomicBoolean();
        final boolean dropFirst;

        Collector(boolean dropFirst) throws IOException {
            this.dropFirst = dropFirst;
            server = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
            accepting = Thread.ofVirtual().start(() -> {
                while (!stopped.get()) {
                    try {
                        Socket socket = server.accept();
                        int connection = sockets.size();
                        sockets.add(socket);
                        readers.add(Thread.ofVirtual().start(() -> read(socket, connection)));
                    } catch (IOException error) { if (!stopped.get()) throw new RuntimeException(error); }
                }
            });
        }

        int port() { return server.getLocalPort(); }

        void read(Socket socket, int connection) {
            try (socket; var input = socket.getInputStream()) {
                ByteArrayOutputStream line = new ByteArrayOutputStream();
                byte[] buffer = new byte[1024];
                int length;
                while ((length = input.read(buffer)) != -1) {
                    for (int index = 0; index < length; index++) {
                        if (buffer[index] == '\n') {
                            frames.add(new Frame(connection, line.toString(StandardCharsets.UTF_8)));
                            line.reset();
                            if (dropFirst && connection == 0) {
                                socket.setSoLinger(true, 0);
                                return;
                            }
                        } else line.write(buffer[index]);
                    }
                }
                if (line.size() != 0 && !stopped.get()) fail("partial JSONL frame received");
            } catch (IOException ignored) { /* Intentional reset/cleanup is part of these tests. */ }
        }

        void awaitFrames(long expected) throws InterruptedException {
            long deadline = System.nanoTime() + Duration.ofSeconds(2).toNanos();
            while (frames.size() < expected && System.nanoTime() < deadline) Thread.sleep(5);
        }

        @Override public void close() throws Exception {
            stopped.set(true);
            server.close();
            for (Socket socket : sockets) socket.close();
            accepting.join(500);
            for (Thread reader : readers) reader.join(500);
        }
    }
}
