package com.gridweaver.simulator;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class PacingScheduleTest {
    @Test
    void completedWindowCountsTerminalSlotsEvenWhenWorkersNeverWakeAgain() {
        PacingSchedule schedule = new PacingSchedule(Duration.ofSeconds(600).toNanos(),
                Duration.ofSeconds(1).toNanos(), 10_000);
        // Reproduce the old run's observed 609.651 seconds and generated count.
        PacingSchedule.Ledger result = schedule.ledger(Duration.ofMillis(609_651).toNanos(), 5_256_254);
        assertEquals(6_000_000, result.planned());
        assertEquals(6_000_000, result.eligible());
        assertEquals(743_746, result.skipped());
        assertEquals(0, result.unreached());
        assertTrue(result.valid());
    }

    @Test
    void scheduleTicksAreStrictlyBeforeTheMeasurementBoundary() {
        PacingSchedule schedule = new PacingSchedule(1_000, 250, 3);
        assertEquals(12, schedule.plannedSlots());
        assertEquals(0, schedule.ledger(0, 0).eligible());
        assertEquals(3, schedule.ledger(1, 0).eligible());
        assertEquals(3, schedule.ledger(250, 0).eligible());
        assertEquals(6, schedule.ledger(251, 0).eligible());
        assertEquals(12, schedule.ledger(1_000, 0).eligible());
        assertEquals(12, schedule.ledger(Long.MAX_VALUE, 0).eligible());
    }

    @Test
    void earlyAbortSeparatesSkippedEligibleSlotsFromUnreachedFutureSlots() {
        PacingSchedule schedule = new PacingSchedule(1_000, 250, 3);
        PacingSchedule.Ledger result = schedule.ledger(500, 4);
        assertEquals(12, result.planned());
        assertEquals(6, result.eligible());
        assertEquals(2, result.skipped());
        assertEquals(6, result.unreached());
        assertTrue(result.valid());
        PacingSchedule.Ledger beforeMeasurement = schedule.ledger(0, 0);
        assertEquals(12, beforeMeasurement.unreached());
        assertEquals(0, beforeMeasurement.skipped());
    }

    @Test
    void impossibleAttemptCountsAreNotSilentlyClamped() {
        PacingSchedule.Ledger impossible = new PacingSchedule(1_000, 250, 3).ledger(250, 4);
        assertFalse(impossible.valid());
        assertEquals(-1, impossible.skipped());
    }

    @Test
    void fractionalRateUsesActualIntegerPacingPeriodAndLongCounters() {
        SimulatorOptions options = SimulatorOptions.parse(new String[] {"--mode", "tcp", "--report", "unused.json",
                "--duration-seconds", "1", "--events-per-device-per-second", "3", "--devices", "1", "--connections", "1"});
        PacingSchedule schedule = PacingSchedule.from(options);
        assertEquals(333_333_333, schedule.periodNanos());
        assertEquals(4, schedule.plannedSlots(), "0,333333333,666666666,999999999 are all before one second");
        PacingSchedule maximum = new PacingSchedule(Duration.ofDays(1).toNanos(), 1_000_000, 50_000);
        assertEquals(4_320_000_000_000L, maximum.plannedSlots());
        assertThrows(ArithmeticException.class, () -> new PacingSchedule(Long.MAX_VALUE, 1, 2));
    }
}
