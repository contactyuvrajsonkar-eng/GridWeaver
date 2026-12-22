package com.gridweaver.benchmarks;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ConcurrencyBenchmarkTest {
    @Test void virtualWorkersAreAllLiveBeforeGateRelease() throws Exception {
        var result = ConcurrencyBenchmark.run(new ConcurrencyBenchmark.Config("virtual", 120, 4, 5, 10));
        assertAll(() -> assertEquals(120, result.waitingWorkersAtRelease()),
                () -> assertEquals(120, result.peakLiveVirtualWorkers()),
                () -> assertEquals(0, result.peakLivePlatformWorkers()),
                () -> assertEquals(0, result.queuedTasksAtRelease()),
                () -> assertEquals(120, result.completedTasks()),
                () -> assertTrue(result.latencyP99Millis() >= result.latencyP50Millis()));
    }

    @Test void platformPoolBoundsNativeWorkersAndCountsQueue() throws Exception {
        var result = ConcurrencyBenchmark.run(new ConcurrencyBenchmark.Config("platform", 40, 4, 2, 10));
        assertAll(() -> assertEquals(4, result.waitingWorkersAtRelease()),
                () -> assertEquals(4, result.peakLivePlatformWorkers()),
                () -> assertEquals(36, result.queuedTasksAtRelease()),
                () -> assertEquals(40, result.completedTasks()),
                () -> assertEquals(0, result.failedTasks()));
    }

    @Test void rejectsUnboundedNativePoolAndInvalidWorkload() {
        assertThrows(IllegalArgumentException.class, () -> new ConcurrencyBenchmark.Config("platform", 50_000, 50_000, 10, 10));
        assertThrows(IllegalArgumentException.class, () -> new ConcurrencyBenchmark.Config("virtual", 0, 4, 10, 10));
    }
}
