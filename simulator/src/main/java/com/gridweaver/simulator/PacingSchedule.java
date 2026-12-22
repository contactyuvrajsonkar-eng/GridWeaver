package com.gridweaver.simulator;

/** Counts logical schedule slots without queuing events or depending on workers waking again. */
record PacingSchedule(long durationNanos, long periodNanos, int devices) {
    PacingSchedule {
        if (durationNanos <= 0 || periodNanos <= 0 || devices <= 0) {
            throw new IllegalArgumentException("duration, pacing period and device count must be positive");
        }
        Math.multiplyExact(Math.ceilDiv(durationNanos, periodNanos), devices);
    }

    static PacingSchedule from(SimulatorOptions options) {
        return new PacingSchedule((long) (options.durationSeconds() * 1_000_000_000d),
                Math.max(1, (long) (1_000_000_000d / options.eventsPerDevicePerSecond())), options.devices());
    }

    long plannedSlots() { return Math.multiplyExact(Math.ceilDiv(durationNanos, periodNanos), devices); }

    Ledger ledger(long elapsedNanos, long submitted) {
        // Ticks occur at 0, period, 2*period, ... strictly before the end of the window.
        long window = Math.max(0, Math.min(durationNanos, elapsedNanos));
        long eligible = Math.multiplyExact(Math.ceilDiv(window, periodNanos), devices);
        return new Ledger(plannedSlots(), eligible, plannedSlots() - eligible, submitted, eligible - submitted);
    }

    record Ledger(long planned, long eligible, long unreached, long submitted, long skipped) {
        boolean valid() {
            return submitted >= 0 && submitted <= eligible && eligible <= planned
                    && unreached >= 0 && skipped >= 0
                    && planned == eligible + unreached && eligible == submitted + skipped;
        }
    }
}
