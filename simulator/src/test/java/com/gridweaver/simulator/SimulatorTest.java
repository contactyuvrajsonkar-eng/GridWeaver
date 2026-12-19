package com.gridweaver.simulator;

import static org.junit.jupiter.api.Assertions.*;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.gridweaver.simulator.SolarTelemetryEvent.Scenario;

class SimulatorTest {
    private static final Instant TIME = Instant.parse("2026-12-14T10:00:00Z");

    @Test
    void defaultRunPrintsNormalThenStormForTheSameDevice() {
        Result result = run();
        assertEquals(0, result.status());
        assertEquals("", result.error());
        String[] lines = result.output().lines().toArray(String[]::new);
        assertEquals(2, lines.length);
        assertAll(
                () -> assertTrue(lines[0].contains("\"scenario\":\"NORMAL\"")),
                () -> assertTrue(lines[0].contains("\"generationKw\":5.0")),
                () -> assertTrue(lines[0].contains("\"sequence\":1")),
                () -> assertTrue(lines[1].contains("\"scenario\":\"STORM\"")),
                () -> assertTrue(lines[1].contains("\"generationKw\":0.5")),
                () -> assertTrue(lines[1].contains("\"sequence\":2")));
        for (String line : lines) {
            assertTrue(line.contains("\"deviceId\":\"solar-0001\""));
            assertTrue(line.contains("\"observedAt\":\"2026-12-14T10:00:00Z\""));
            assertTrue(line.contains("\"fault\":false"));
        }
        assertTrue(lines[0].contains("00000000-0000-0000-0000-000000000001"));
        assertTrue(lines[1].contains("00000000-0000-0000-0000-000000000002"));
    }

    @Test
    void eachScenarioCanBePrintedIndividuallyAndValuesAreCaseInsensitive() {
        Result normal = run("--scenario", "NORMAL");
        Result storm = run("--scenario", "storm");
        assertEquals(0, normal.status());
        assertEquals(0, storm.status());
        assertEquals(1, normal.output().lines().count());
        assertEquals(1, storm.output().lines().count());
        assertTrue(normal.output().contains("\"scenario\":\"NORMAL\""));
        assertTrue(storm.output().contains("\"scenario\":\"STORM\""));
        assertEquals(2, run("--scenario", "both").output().lines().count());
    }

    @Test
    void invalidArgumentsFailBeforePrintingAnyEvents() {
        for (String[] args : new String[][] {
                {"--scenario"}, {"--scenario", "snow"}, {"--unknown"},
                {"--scenario", "normal", "extra"}, {"--help", "extra"}}) {
            Result result = run(args);
            assertEquals(2, result.status());
            assertEquals("", result.output());
            assertTrue(result.error().contains("Usage:"));
        }
    }

    @Test
    void helpReturnsSuccessAndExplainsTheScope() {
        Result result = run("--help");
        assertEquals(0, result.status());
        assertEquals("", result.error());
        assertTrue(result.output().contains("Usage:"));
        assertTrue(result.output().contains("no network traffic"));
    }

    @Test
    void identifiersCannotInjectTextIntoJson() {
        for (String bad : new String[] {"", "solar node", "node\"injected", "node\\path", "-node", "a".repeat(65)}) {
            assertThrows(IllegalArgumentException.class,
                    () -> event(bad, "zone-a", 1, TIME, new BigDecimal("5.0")));
            assertThrows(IllegalArgumentException.class,
                    () -> event("solar-0001", bad, 1, TIME, new BigDecimal("5.0")));
        }
    }

    @Test
    void sequenceUsesPositiveJavascriptSafeIntegers() {
        for (long bad : new long[] {-1, 0, SolarTelemetryEvent.MAX_SEQUENCE + 1}) {
            assertThrows(IllegalArgumentException.class,
                    () -> event("solar-0001", "zone-a", bad, TIME, new BigDecimal("5.0")));
        }
        assertDoesNotThrow(() -> event("solar-0001", "zone-a", SolarTelemetryEvent.MAX_SEQUENCE,
                TIME, BigDecimal.ZERO));
    }

    @Test
    void powerCannotBeNegativeAndZeroIsValid() {
        assertThrows(IllegalArgumentException.class,
                () -> event("solar-0001", "zone-a", 1, TIME, new BigDecimal("-0.1")));
        assertDoesNotThrow(() -> event("solar-0001", "zone-a", 1, TIME, BigDecimal.ZERO));
    }

    @Test
    void timestampsMustStayWithinTheContractsFourDigitYearRange() {
        assertThrows(IllegalArgumentException.class,
                () -> event("solar-0001", "zone-a", 1, Instant.MIN, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> event("solar-0001", "zone-a", 1, Instant.MAX, BigDecimal.ZERO));
    }

    @Test
    void jsonNumbersDoNotDependOnTheMachinesLocale() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            String json = event("solar-0001", "zone-a", 1, TIME, new BigDecimal("0.5")).toJson();
            assertTrue(json.contains("\"generationKw\":0.5"));
            assertFalse(json.contains("0,5"));
        } finally {
            Locale.setDefault(original);
        }
    }

    private static SolarTelemetryEvent event(String deviceId, String regionId, long sequence,
            Instant observedAt, BigDecimal generationKw) {
        return new SolarTelemetryEvent(UUID.fromString("00000000-0000-0000-0000-000000000001"),
                deviceId, regionId, sequence, observedAt, generationKw, false, Scenario.NORMAL);
    }

    private static Result run(String... args) {
        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        AtomicInteger counter = new AtomicInteger();
        int status = SimulatorMain.run(args, Clock.fixed(TIME, ZoneOffset.UTC),
                () -> new UUID(0, counter.incrementAndGet()),
                new PrintWriter(out, true), new PrintWriter(err, true));
        return new Result(status, out.toString(), err.toString());
    }

    private record Result(int status, String output, String error) {
    }
}
