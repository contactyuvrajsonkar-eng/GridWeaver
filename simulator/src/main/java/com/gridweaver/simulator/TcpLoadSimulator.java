package com.gridweaver.simulator;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import com.gridweaver.simulator.SolarTelemetryEvent.Scenario;

/** Bounded, paced TCP client; it does not implement an ingestion server or backend state rules. */
final class TcpLoadSimulator {
    private final SimulatorOptions options;
    private final PacingSchedule pacing;
    private final Clock clock;
    private final Supplier<UUID> eventIds;
    private final PrintWriter err;
    private final String runId = UUID.randomUUID().toString();
    private final String devicePrefix;
    private volatile SimulatorIdentity identity;
    private final long runStartedNanos = System.nanoTime();
    private final Instant startedAt;
    private final long startupDeadline;
    private final Set<Socket> ownedSockets = ConcurrentHashMap.newKeySet();
    private final Worker[] workers;
    private final CountDownLatch ready;
    private final CountDownLatch startGate = new CountDownLatch(1);
    private final AtomicBoolean stopping = new AtomicBoolean();
    private final AtomicBoolean interrupted = new AtomicBoolean();
    private final AtomicBoolean measurementActive = new AtomicBoolean();
    private final AtomicReference<String> failure = new AtomicReference<>();
    private final AtomicInteger activeConnections = new AtomicInteger();
    private final AtomicInteger peakConnections = new AtomicInteger();
    private final AtomicInteger minimumConnections = new AtomicInteger(Integer.MAX_VALUE);
    private final AtomicInteger activeWorkers = new AtomicInteger();
    private final AtomicInteger peakWorkers = new AtomicInteger();
    private final AtomicLong workersCreated = new AtomicLong();
    private final AtomicLong connectAttempts = new AtomicLong();
    private final AtomicLong successfulConnects = new AtomicLong();
    private final AtomicLong connectFailures = new AtomicLong();
    private final AtomicLong reconnects = new AtomicLong();
    private final AtomicLong submitted = new AtomicLong();
    private final AtomicLong sent = new AtomicLong();
    private final AtomicLong failedFrames = new AtomicLong();
    private final AtomicLong retriedFrames = new AtomicLong();
    private final AtomicLong sendErrors = new AtomicLong();
    private final AtomicLong writeTimeouts = new AtomicLong();
    private final AtomicLong bytesSent = new AtomicLong();
    private final AtomicLong minimumSentSequence = new AtomicLong(Long.MAX_VALUE);
    private final AtomicLong maximumSentSequence = new AtomicLong();
    private final AtomicLong skippedSlots = new AtomicLong();
    private final AtomicLong normalSent = new AtomicLong();
    private final AtomicLong stormSent = new AtomicLong();
    private final AtomicLong stormDevices = new AtomicLong();
    private final AtomicLong stormSolarDevices = new AtomicLong();
    private final AtomicLong firstStormSent = new AtomicLong(Long.MAX_VALUE);
    private final AtomicLong lastFirstStormSent = new AtomicLong();
    private final AtomicLong lastFirstSolarStormSent = new AtomicLong();
    private final List<String> errorSamples = new ArrayList<>();
    private final AtomicLong peakHeap = new AtomicLong();
    private final long cpuAtStart = processCpuNanos();
    private volatile InetSocketAddress target;
    private volatile long measurementStartedNanos;
    private volatile long measurementEndedNanos;
    private volatile long measurementDeadline;
    private volatile Instant measurementStartedAt;
    private volatile int connectedBeforeMeasurement;
    private volatile String phase = "STARTUP";
    private boolean reportWritten;

    TcpLoadSimulator(SimulatorOptions options, Clock clock, Supplier<UUID> eventIds, PrintWriter err) {
        this.options = options;
        this.pacing = PacingSchedule.from(options);
        this.clock = clock;
        this.eventIds = eventIds;
        this.err = err;
        this.devicePrefix = options.identityMode().equals("isolated") ? "r" + runId.replace("-", "") : options.devicePrefix();
        this.startedAt = clock.instant();
        this.startupDeadline = runStartedNanos + nanos(options.startupTimeoutSeconds());
        this.ready = new CountDownLatch(options.connections());
        this.workers = new Worker[options.connections()];
    }

    int run() {
        Thread shutdownHook = Thread.ofPlatform().name("gridweaver-client-shutdown").unstarted(() -> {
            interrupted.set(true);
            failure.compareAndSet(null, "Interrupted by JVM shutdown (for example Ctrl-C)");
            stopping.set(true);
            markMeasurementEnded();
            startGate.countDown();
            closeOwnedSockets();
            interruptWorkers();
            waitForWorkers(2);
            closeIdentity();
            writeReport("INTERRUPTED");
        });
        Runtime.getRuntime().addShutdownHook(shutdownHook);
        try {
            if (Files.isDirectory(options.report())) throw new IOException("report path is a directory");
            Files.createDirectories(options.report().getParent());
            identity = SimulatorIdentity.reserve(options, runId);
            resolveTarget();
            for (int index = 0; index < workers.length; index++) {
                Worker worker = new Worker(index);
                workers[index] = worker;
                worker.thread = Thread.ofVirtual().name("gridweaver-connection-" + index)
                        .uncaughtExceptionHandler((thread, error) -> fail(thread.getName() + " terminated: " + error.getClass().getName()))
                        .unstarted(worker);
                worker.thread.start();
            }
            long nextProgress = System.nanoTime();
            while (ready.getCount() > 0 && failure.get() == null && System.nanoTime() < startupDeadline) {
                sampleHeap();
                if (System.nanoTime() >= nextProgress) {
                    progress();
                    nextProgress = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
                }
                Thread.sleep(25);
            }
            if (failure.get() == null && (ready.getCount() > 0 || activeConnections.get() != options.connections())) {
                fail("Startup barrier failed: required " + options.connections() + " open client sockets, established "
                        + activeConnections.get() + " before startup timeout");
            }
            if (failure.get() == null) {
                connectedBeforeMeasurement = activeConnections.get();
                minimumConnections.set(connectedBeforeMeasurement);
                measurementStartedAt = clock.instant();
                measurementStartedNanos = System.nanoTime();
                measurementDeadline = measurementStartedNanos + pacing.durationNanos();
                measurementActive.set(true);
                phase = "MEASUREMENT";
                startGate.countDown();
                progress();
                nextProgress = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
                while (System.nanoTime() < measurementDeadline && failure.get() == null && !interrupted.get()) {
                    checkWriteTimeouts();
                    sampleHeap();
                    if (System.nanoTime() >= nextProgress) {
                        progress();
                        nextProgress = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
                    }
                    Thread.sleep(25);
                }
            }
        } catch (InterruptedException error) {
            interrupted.set(true);
            fail("Client controller interrupted");
        } catch (Exception error) {
            fail(error.getClass().getSimpleName() + ": " + error.getMessage());
        } finally {
            stopping.set(true);
            markMeasurementEnded();
            startGate.countDown();
            phase = "SHUTDOWN";
            // Existing writes may finish, but no new frame is generated after stop/deadline.
            // Closing only this run's sockets unblocks connect/write on timeout or interruption.
            if (failure.get() != null || interrupted.get()) closeOwnedSockets();
            waitForWorkers(5);
            closeOwnedSockets();
            interruptWorkers();
            waitForWorkers(2);
            if (activeWorkers.get() > 0) fail("Some virtual workers did not stop within the bounded shutdown interval");
            if (submitted.get() != sent.get() + failedFrames.get()) fail("Generated frame accounting is incomplete; see framesPending");
            if (!scheduleLedger(System.nanoTime()).valid()) fail("Schedule accounting is inconsistent; inspect planned/eligible/submitted/skipped slots");
            closeIdentity();
            sampleHeap();
            String status = interrupted.get() ? "INTERRUPTED" : failure.get() != null ? "FAILED"
                    : failedFrames.get() > 0 ? "COMPLETED_WITH_ERRORS" : "COMPLETED";
            boolean saved = writeReport(status);
            try { Runtime.getRuntime().removeShutdownHook(shutdownHook); }
            catch (IllegalStateException ignored) { /* JVM shutdown hook is already responsible for cleanup. */ }
            phase = status;
            err.println("GridWeaver TCP run " + status + "; sent=" + sent.get() + ", failed=" + failedFrames.get()
                    + ", peakConnections=" + peakConnections.get() + "; report=" + options.report());
            err.flush();
            if (!saved) failure.compareAndSet(null, "Could not write report");
        }
        return interrupted.get() ? 130 : failure.get() != null || failedFrames.get() > 0 ? 1 : 0;
    }

    private void resolveTarget() throws Exception {
        FutureTask<InetAddress> resolution = new FutureTask<>(() -> InetAddress.getByName(options.host()));
        Thread resolver = Thread.ofVirtual().name("gridweaver-dns").start(resolution);
        try {
            long remaining = startupDeadline - System.nanoTime();
            if (remaining <= 0) throw new IOException("startup timeout before host resolution");
            target = new InetSocketAddress(resolution.get(remaining, TimeUnit.NANOSECONDS), options.port());
        } finally {
            resolution.cancel(true);
            resolver.interrupt();
        }
    }

    private final class Worker implements Runnable {
        private final int index;
        private final List<Device> devices = new ArrayList<>();
        private volatile Thread thread;
        private volatile Socket socket;
        private volatile OutputStream output;
        private final AtomicLong writingSince = new AtomicLong();

        Worker(int index) {
            this.index = index;
            for (int deviceIndex = index; deviceIndex < options.devices(); deviceIndex += options.connections()) {
                devices.add(new Device(deviceIndex, devicePrefix + "-d" + deviceIndex,
                        identity.first(deviceIndex), identity.last(deviceIndex)));
            }
        }

        @Override public void run() {
            workersCreated.incrementAndGet();
            int currentWorkers = activeWorkers.incrementAndGet();
            peakWorkers.accumulateAndGet(currentWorkers, Math::max);
            boolean announcedReady = false;
            try {
                if (!Thread.currentThread().isVirtual()) throw new IllegalStateException("connection worker must be virtual");
                long connectAt = runStartedNanos + (long) (index * 1_000_000_000d / options.connectRatePerSecond());
                if (!pauseUntil(connectAt, startupDeadline)) return;
                boolean opened = false;
                for (int attempt = 0; attempt <= options.reconnectAttempts() && !stopping.get(); attempt++) {
                    if (attempt > 0 && !pause(options.retryDelayMs(), startupDeadline)) break;
                    if (openSocket(false)) { opened = true; break; }
                }
                if (!opened) {
                    fail("Could not establish client connection " + index + " within retry/timeout limits");
                    return;
                }
                ready.countDown();
                announcedReady = true;
                startGate.await();
                if (stopping.get()) return;
                long period = pacing.periodNanos();
                long nextTick = measurementStartedNanos;
                while (!stopping.get() && System.nanoTime() < measurementDeadline) {
                    if (!pauseUntil(nextTick, measurementDeadline)) break;
                    long now = System.nanoTime();
                    if (stopping.get() || now >= measurementDeadline) break;
                    long missed = Math.max(0, (now - nextTick) / period);
                    if (missed > 0) {
                        skippedSlots.addAndGet(missed * devices.size());
                        nextTick += missed * period;
                    }
                    for (Device device : devices) {
                        if (stopping.get() || System.nanoTime() >= measurementDeadline) break;
                        if (device.nextSequence > device.reservedThrough) {
                            throw new IllegalStateException("Reserved sequence range exhausted; refusing unreserved emission for " + device.id);
                        }
                        Scenario scenario = scenarioAt(System.nanoTime());
                        DeviceTelemetryEvent event = DeviceTelemetryEvent.generate(eventIds.get(), device.id,
                                device.index, options.deviceType(), device.nextSequence++, clock.instant(), scenario,
                                options.stormFactor());
                        byte[] frame = (event.toJson() + "\n").getBytes(StandardCharsets.UTF_8);
                        submitted.incrementAndGet();
                        boolean frameSent;
                        try { frameSent = sendFrame(frame); }
                        catch (InterruptedException | RuntimeException error) {
                            failedFrames.incrementAndGet();
                            throw error;
                        }
                        if (frameSent) {
                            sent.incrementAndGet();
                            minimumSentSequence.accumulateAndGet(event.sequence(), Math::min);
                            maximumSentSequence.accumulateAndGet(event.sequence(), Math::max);
                            bytesSent.addAndGet(frame.length);
                            if (scenario == Scenario.NORMAL) normalSent.incrementAndGet();
                            else {
                                stormSent.incrementAndGet();
                                long sendTime = System.nanoTime();
                                firstStormSent.accumulateAndGet(sendTime, Math::min);
                                if (!device.stormSent) {
                                    device.stormSent = true;
                                    stormDevices.incrementAndGet();
                                    lastFirstStormSent.accumulateAndGet(sendTime, Math::max);
                                    if (event.deviceType().equals("SOLAR")) {
                                        stormSolarDevices.incrementAndGet();
                                        lastFirstSolarStormSent.accumulateAndGet(sendTime, Math::max);
                                    }
                                }
                            }
                        } else {
                            failedFrames.incrementAndGet();
                            if (!stopping.get() && System.nanoTime() < measurementDeadline) {
                                fail("Frame could not be sent after retry limit on connection " + index);
                            }
                            break;
                        }
                    }
                    nextTick += period;
                }
            } catch (InterruptedException error) {
                if (!stopping.get()) fail("Connection worker " + index + " interrupted unexpectedly");
            } catch (Exception error) {
                fail("Connection worker " + index + ": " + error.getClass().getSimpleName() + ": " + error.getMessage());
            } finally {
                if (!announcedReady) ready.countDown();
                clearSocket();
                activeWorkers.decrementAndGet();
            }
        }

        private boolean openSocket(boolean reconnect) {
            if (stopping.get()) return false;
            long remaining = (measurementStartedNanos == 0 ? startupDeadline : measurementDeadline) - System.nanoTime();
            if (remaining <= 0) return false;
            Socket candidate = new Socket();
            ownedSockets.add(candidate);
            connectAttempts.incrementAndGet();
            try {
                candidate.setTcpNoDelay(true);
                candidate.setKeepAlive(true);
                int timeout = (int) Math.max(1, Math.min(options.connectTimeoutMs(), TimeUnit.NANOSECONDS.toMillis(remaining)));
                candidate.connect(target, timeout);
                if (stopping.get() || candidate.isClosed()) throw new IOException("run stopped during connect");
                output = candidate.getOutputStream();
                socket = candidate;
                successfulConnects.incrementAndGet();
                if (reconnect) reconnects.incrementAndGet();
                int count = activeConnections.incrementAndGet();
                peakConnections.accumulateAndGet(count, Math::max);
                return true;
            } catch (IOException error) {
                connectFailures.incrementAndGet();
                recordError("connect[" + index + "]: " + error.getMessage());
                ownedSockets.remove(candidate);
                close(candidate);
                return false;
            }
        }

        private boolean sendFrame(byte[] frame) throws InterruptedException {
            for (int attempt = 0; attempt <= options.reconnectAttempts(); attempt++) {
                if (stopping.get() || System.nanoTime() >= measurementDeadline) return false;
                if (attempt > 0) {
                    retriedFrames.incrementAndGet();
                    if (!pause(options.retryDelayMs(), measurementDeadline)) return false;
                }
                if (socket == null && !openSocket(true)) continue;
                writingSince.set(System.nanoTime());
                try {
                    output.write(frame);
                    return true;
                } catch (IOException error) {
                    sendErrors.incrementAndGet();
                    recordError("write[" + index + "]: " + error.getMessage());
                    clearSocket();
                } finally {
                    writingSince.set(0);
                }
            }
            return false;
        }

        private void clearSocket() {
            Socket previous = socket;
            socket = null;
            output = null;
            if (previous != null) {
                ownedSockets.remove(previous);
                close(previous);
                int count = activeConnections.decrementAndGet();
                if (measurementActive.get() && System.nanoTime() < measurementDeadline) {
                    minimumConnections.accumulateAndGet(count, Math::min);
                }
            }
        }
    }

    private static final class Device {
        final int index;
        final String id;
        long nextSequence;
        final long reservedThrough;
        boolean stormSent;
        Device(int index, String id, long first, long last) {
            this.index = index; this.id = id; this.nextSequence = first; this.reservedThrough = last;
        }
    }

    private Scenario scenarioAt(long now) {
        if (options.scenario().equals("normal")) return Scenario.NORMAL;
        if (options.scenario().equals("storm")) return Scenario.STORM;
        return now - measurementStartedNanos >= nanos(options.stormAfterSeconds()) ? Scenario.STORM : Scenario.NORMAL;
    }

    private boolean pauseUntil(long targetNanos, long deadline) throws InterruptedException {
        while (!stopping.get()) {
            long now = System.nanoTime();
            if (now >= deadline) return false;
            long remaining = targetNanos - now;
            if (remaining <= 0) return true;
            // A 1 Hz device needs one pacing wakeup per second, not twenty.
            // The stop flag is checked at least once per second, inside the bounded shutdown drain.
            TimeUnit.NANOSECONDS.sleep(Math.min(remaining, TimeUnit.SECONDS.toNanos(1)));
        }
        return false;
    }

    private boolean pause(long milliseconds, long deadline) throws InterruptedException {
        return pauseUntil(System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(milliseconds), deadline);
    }

    private void checkWriteTimeouts() {
        long now = System.nanoTime();
        for (Worker worker : workers) {
            if (worker == null) continue;
            long started = worker.writingSince.get();
            if (started != 0 && now - started > TimeUnit.MILLISECONDS.toNanos(options.writeTimeoutMs())
                    && worker.writingSince.compareAndSet(started, 0)) {
                writeTimeouts.incrementAndGet();
                recordError("write timeout on connection " + worker.index);
                close(worker.socket);
            }
        }
    }

    private void fail(String reason) {
        failure.compareAndSet(null, reason);
        recordError(reason);
    }

    private void recordError(String reason) {
        synchronized (errorSamples) {
            if (errorSamples.size() < 16) errorSamples.add(reason == null ? "unspecified I/O error" : reason);
        }
    }

    private synchronized void markMeasurementEnded() {
        measurementActive.set(false);
        if (measurementStartedNanos != 0 && measurementEndedNanos == 0) measurementEndedNanos = System.nanoTime();
    }

    private long measuredNanos(long now) {
        return measurementStartedNanos == 0 ? 0
                : Math.max(0, (measurementEndedNanos == 0 ? now : measurementEndedNanos) - measurementStartedNanos);
    }

    private PacingSchedule.Ledger scheduleLedger(long now) {
        long generated = submitted.get();
        return pacing.ledger(measuredNanos(now), generated);
    }

    private void sampleHeap() {
        long heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        peakHeap.accumulateAndGet(heap, Math::max);
    }

    private void progress() {
        Map<String, Object> progress = new LinkedHashMap<>();
        progress.put("kind", "gridweaver-simulator-progress"); progress.put("runId", runId);
        progress.put("phase", phase); progress.put("elapsedSeconds", seconds(System.nanoTime() - runStartedNanos));
        progress.put("activeConnections", activeConnections.get()); progress.put("peakConnections", peakConnections.get());
        progress.put("framesSubmitted", submitted.get()); progress.put("framesSent", sent.get());
        progress.put("framesFailed", failedFrames.get()); progress.put("heapUsedBytes", ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed());
        progress.put("plannedScheduleSlots", pacing.plannedSlots());
        err.println(Json.write(progress));
        err.flush();
    }

    private void closeOwnedSockets() { for (Socket socket : ownedSockets) close(socket); }

    private void closeIdentity() {
        SimulatorIdentity current = identity;
        if (current != null) try { current.close(); }
        catch (IOException error) { fail("Could not close persistent identity lock: " + error.getMessage()); }
    }

    private void interruptWorkers() {
        for (Worker worker : workers) if (worker != null && worker.thread != null) worker.thread.interrupt();
    }

    private void waitForWorkers(double seconds) {
        long deadline = System.nanoTime() + nanos(seconds);
        while (activeWorkers.get() > 0 && System.nanoTime() < deadline) {
            try { Thread.sleep(10); }
            catch (InterruptedException error) { interrupted.set(true); break; }
        }
    }

    private synchronized boolean writeReport(String status) {
        if (reportWritten) return true;
        long finished = System.nanoTime();
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("reportSchemaVersion", "1.1"); json.put("kind", "gridweaver-simulator-run");
        json.put("status", status); json.put("runId", runId); json.put("devicePrefix", devicePrefix);
        json.put("identityMode", options.identityMode());
        json.put("stateDirectory", options.identityMode().equals("persistent") ? options.stateDirectory().toString() : null);
        json.put("reservationStrategy", options.identityMode().equals("persistent")
                ? "upfront-fsynced-atomic-checksummed-range-with-marker-and-guard-v1" : "isolated-run-identity-no-persistent-state");
        json.put("identityReservation", identity == null ? null : identity.report());
        json.put("config", options.reportConfig()); json.put("startedAt", startedAt.toString());
        json.put("measurementStartedAt", measurementStartedAt == null ? null : measurementStartedAt.toString());
        json.put("finishedAt", clock.instant().toString());
        json.put("startupElapsedSeconds", seconds((measurementStartedNanos == 0 ? finished : measurementStartedNanos) - runStartedNanos));
        long measured = measuredNanos(finished);
        PacingSchedule.Ledger ledger = pacing.ledger(measured, submitted.get());
        json.put("measurementElapsedSeconds", seconds(measured));
        json.put("measurementWindowSeconds", seconds(Math.min(pacing.durationNanos(), measured)));
        json.put("measurementDeadlineOvershootSeconds", seconds(Math.max(0, measured - pacing.durationNanos())));
        json.put("elapsedSeconds", seconds(finished - runStartedNanos));
        json.put("requestedConnections", options.connections()); json.put("requestedDevices", options.devices());
        json.put("connectedBeforeMeasurement", connectedBeforeMeasurement); json.put("connectAttempts", connectAttempts.get());
        json.put("successfulConnects", successfulConnects.get()); json.put("activeConnectionsAtEnd", activeConnections.get());
        json.put("peakConnections", peakConnections.get());
        json.put("measurementMinConnections", measurementStartedNanos == 0 ? null : minimumConnections.get());
        json.put("connectFailures", connectFailures.get()); json.put("reconnects", reconnects.get());
        json.put("virtualWorkersCreated", workersCreated.get()); json.put("peakVirtualWorkers", peakWorkers.get());
        json.put("workerModel", "one Java 21 virtual thread per TCP connection");
        json.put("framesSubmitted", submitted.get()); json.put("framesSent", sent.get());
        json.put("framesFailed", failedFrames.get()); json.put("framesRetried", retriedFrames.get());
        json.put("framesPending", submitted.get() - sent.get() - failedFrames.get());
        json.put("sendErrors", sendErrors.get()); json.put("writeTimeouts", writeTimeouts.get());
        json.put("bytesSent", bytesSent.get());
        json.put("plannedScheduleSlots", ledger.planned());
        json.put("eligibleScheduleSlots", ledger.eligible());
        json.put("unreachedScheduleSlots", ledger.unreached());
        json.put("skippedScheduleSlots", ledger.skipped());
        json.put("overdueSlotsObservedDuringRun", skippedSlots.get());
        json.put("scheduleAccountingComplete", ledger.valid()
                && submitted.get() == sent.get() + failedFrames.get());
        json.put("sentSequenceMin", sent.get() == 0 ? null : minimumSentSequence.get());
        json.put("sentSequenceMax", sent.get() == 0 ? null : maximumSentSequence.get());
        json.put("normalFramesSent", normalSent.get()); json.put("stormFramesSent", stormSent.get());
        json.put("stormDevicesSent", stormDevices.get()); json.put("stormSolarDevicesSent", stormSolarDevices.get());
        json.put("distinctStormDevicesSent", stormDevices.get());
        json.put("firstStormWriteAt", firstStormSent.get() == Long.MAX_VALUE || measurementStartedAt == null ? null
                : measurementStartedAt.plusNanos(firstStormSent.get() - measurementStartedNanos).toString());
        json.put("allStormDevicesSentAt", stormDevices.get() == options.devices() && lastFirstStormSent.get() != 0
                ? measurementStartedAt.plusNanos(lastFirstStormSent.get() - measurementStartedNanos).toString() : null);
        json.put("firstStormFrameOffsetSeconds", firstStormSent.get() == Long.MAX_VALUE ? null
                : seconds(firstStormSent.get() - measurementStartedNanos));
        json.put("lastSolarFirstStormOffsetSeconds", lastFirstSolarStormSent.get() == 0 ? null
                : seconds(lastFirstSolarStormSent.get() - measurementStartedNanos));
        json.put("failureReason", failure.get());
        synchronized (errorSamples) { json.put("errorSamples", new ArrayList<>(errorSamples)); }
        Map<String, Object> runtime = new LinkedHashMap<>();
        runtime.put("javaVersion", System.getProperty("java.version")); runtime.put("javaVendor", System.getProperty("java.vendor"));
        runtime.put("javaVmName", System.getProperty("java.vm.name")); runtime.put("osName", System.getProperty("os.name"));
        runtime.put("osVersion", System.getProperty("os.version")); runtime.put("osArch", System.getProperty("os.arch"));
        runtime.put("availableProcessors", Runtime.getRuntime().availableProcessors());
        runtime.put("maxHeapBytes", Runtime.getRuntime().maxMemory()); runtime.put("peakSampledHeapUsedBytes", peakHeap.get());
        runtime.put("heapUsedAtEndBytes", ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed());
        long cpuAtEnd = processCpuNanos();
        runtime.put("processCpuNanos", cpuAtStart < 0 || cpuAtEnd < 0 ? null : cpuAtEnd - cpuAtStart);
        runtime.put("processRssBytes", null); // Not exposed by a portable JDK API; do not label heap as RSS.
        json.put("runtime", runtime);
        json.put("measurementNotes", List.of("Measurement begins only after all requested client TCP handshakes complete.",
                "framesSent means a successful client socket write, not a backend acknowledgment or durable application delivery.",
                "Retries keep the same eventId/sequence/time; a failed write can be ambiguous, so the receiver must deduplicate.",
                "Rate is per device, bounded with no event queue; overdue ungenerated slots are counted rather than caught up.",
                "plannedScheduleSlots = eligibleScheduleSlots + unreachedScheduleSlots; eligibleScheduleSlots = framesSubmitted + skippedScheduleSlots.",
                "Final skipped slots include terminal stalls and partial final rounds; workers need not wake again for those slots to be counted.",
                "measurementElapsedSeconds is observed wall-clock duration; only schedule eligibility is capped at the configured measurement window.",
                "activeConnectionsAtEnd is after client cleanup; measurementMinConnections excludes planned shutdown.",
                "No backend state-machine, Kafka or map latency is measured by this client."));
        try {
            Files.createDirectories(options.report().getParent());
            Files.writeString(options.report(), Json.write(json) + "\n", StandardCharsets.UTF_8);
            reportWritten = true;
            return true;
        } catch (IOException error) {
            err.println("Error writing run report: " + error.getMessage()); err.flush();
            return false;
        }
    }

    private static void close(Socket socket) {
        if (socket != null) try { socket.close(); } catch (IOException ignored) { }
    }

    private static long processCpuNanos() {
        var operatingSystem = ManagementFactory.getOperatingSystemMXBean();
        return operatingSystem instanceof com.sun.management.OperatingSystemMXBean platform
                ? platform.getProcessCpuTime() : -1;
    }

    private static long nanos(double seconds) { return (long) (seconds * 1_000_000_000d); }
    private static double seconds(long nanos) { return nanos / 1_000_000_000d; }
}
