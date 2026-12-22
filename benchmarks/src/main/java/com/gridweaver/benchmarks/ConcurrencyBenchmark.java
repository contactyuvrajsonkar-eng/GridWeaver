package com.gridweaver.benchmarks;

import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** Timed-wait workload: an I/O-wait simulation, not a network throughput test. */
public final class ConcurrencyBenchmark {
    private ConcurrencyBenchmark() { }

    public record Config(String mode, int tasks, int platformPool, int blockingMillis, int timeoutSeconds) {
        public Config {
            if (!mode.equals("virtual") && !mode.equals("platform")) throw new IllegalArgumentException("mode must be virtual or platform");
            if (tasks < 1 || tasks > 200_000) throw new IllegalArgumentException("tasks must be 1..200000");
            if (platformPool < 1 || platformPool > 1024) throw new IllegalArgumentException("platform-pool must be 1..1024");
            if (blockingMillis < 1 || blockingMillis > 5000) throw new IllegalArgumentException("blocking-millis must be 1..5000");
            if (timeoutSeconds < 1 || timeoutSeconds > 3600) throw new IllegalArgumentException("timeout-seconds must be 1..3600");
        }
    }

    public record Result(Config config, int completedTasks, int failedTasks, int waitingWorkersAtRelease,
                         int peakLiveVirtualWorkers, int peakLivePlatformWorkers, int queuedTasksAtRelease,
                         double setupSeconds, double elapsedSeconds, double throughputTasksPerSecond,
                         double latencyP50Millis, double latencyP95Millis, double latencyP99Millis,
                         long peakHeapUsedBytes, int peakJvmPlatformThreads, long processCpuMillis) {
        public String json() {
            return String.format(Locale.ROOT,
                    "{\"status\":\"completed\",\"mode\":%s,\"workload\":\"timed-wait I/O simulation; no network\","
                    + "\"requestedTasks\":%d,\"platformPool\":%d,\"blockingMillis\":%d,\"completedTasks\":%d,\"failedTasks\":%d,"
                    + "\"waitingWorkersAtRelease\":%d,\"peakLiveVirtualWorkers\":%d,\"peakLivePlatformWorkers\":%d,\"queuedTasksAtRelease\":%d,"
                    + "\"setupSeconds\":%.6f,\"elapsedSeconds\":%.6f,\"throughputTasksPerSecond\":%.3f,"
                    + "\"latencyP50Millis\":%.6f,\"latencyP95Millis\":%.6f,\"latencyP99Millis\":%.6f,"
                    + "\"peakHeapUsedBytes\":%d,\"peakJvmPlatformThreads\":%d,\"processCpuMillis\":%d,"
                    + "\"javaVersion\":%s,\"os\":%s,\"availableProcessors\":%d}",
                    Json.quote(config.mode()), config.tasks(), config.platformPool(), config.blockingMillis(), completedTasks,
                    failedTasks, waitingWorkersAtRelease, peakLiveVirtualWorkers, peakLivePlatformWorkers, queuedTasksAtRelease,
                    setupSeconds, elapsedSeconds, throughputTasksPerSecond, latencyP50Millis, latencyP95Millis, latencyP99Millis,
                    peakHeapUsedBytes, peakJvmPlatformThreads, processCpuMillis,
                    Json.quote(System.getProperty("java.version")), Json.quote(System.getProperty("os.name")),
                    Runtime.getRuntime().availableProcessors());
        }
    }

    public static Result run(Config config) throws InterruptedException {
        long setupStart = System.nanoTime();
        long cpuStart = cpuNanos();
        ExecutorService executor = config.mode().equals("virtual")
                ? Executors.newVirtualThreadPerTaskExecutor()
                : Executors.newFixedThreadPool(config.platformPool());
        int initialWorkers = config.mode().equals("virtual") ? config.tasks() : Math.min(config.tasks(), config.platformPool());
        CountDownLatch prepared = new CountDownLatch(initialWorkers);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch finished = new CountDownLatch(config.tasks());
        AtomicInteger live = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        AtomicInteger completed = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();
        AtomicLong releasedAt = new AtomicLong();
        long[] latencies = new long[config.tasks()];
        AtomicLong heapPeak = new AtomicLong();
        AtomicInteger threadPeak = new AtomicInteger();
        AtomicBoolean sampling = new AtomicBoolean(true);
        Thread sampler = Thread.ofPlatform().daemon().name("benchmark-metrics").start(() -> {
            while (sampling.get()) {
                heapPeak.accumulateAndGet(ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(), Math::max);
                threadPeak.accumulateAndGet(ManagementFactory.getThreadMXBean().getThreadCount(), Math::max);
                try { Thread.sleep(10); } catch (InterruptedException e) { return; }
            }
        });
        try {
            for (int i = 0; i < config.tasks(); i++) {
                final int index = i;
                executor.submit(() -> {
                    int count = live.incrementAndGet();
                    peak.accumulateAndGet(count, Math::max);
                    prepared.countDown();
                    try {
                        if (!release.await(config.timeoutSeconds(), TimeUnit.SECONDS)) {
                            failed.incrementAndGet();
                            return;
                        }
                        Thread.sleep(config.blockingMillis());
                        latencies[index] = System.nanoTime() - releasedAt.get();
                        completed.incrementAndGet();
                    } catch (InterruptedException e) {
                        failed.incrementAndGet();
                        Thread.currentThread().interrupt();
                    } finally {
                        live.decrementAndGet();
                        finished.countDown();
                    }
                });
            }
            if (!prepared.await(config.timeoutSeconds(), TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out preparing workers before gated release");
            }
            int waiting = live.get();
            int queued = executor instanceof ThreadPoolExecutor pool ? pool.getQueue().size() : 0;
            long start = System.nanoTime();
            releasedAt.set(start);
            release.countDown();
            if (!finished.await(config.timeoutSeconds(), TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out completing benchmark workload");
            }
            long end = System.nanoTime();
            if (failed.get() != 0) throw new IllegalStateException("Worker failures: " + failed.get());
            Arrays.sort(latencies);
            double seconds = (end - start) / 1_000_000_000.0;
            return new Result(config, completed.get(), failed.get(), waiting,
                    config.mode().equals("virtual") ? peak.get() : 0,
                    config.mode().equals("platform") ? peak.get() : 0, queued,
                    (start - setupStart) / 1_000_000_000.0, seconds, completed.get() / seconds,
                    percentile(latencies, 0.50), percentile(latencies, 0.95), percentile(latencies, 0.99),
                    heapPeak.get(), threadPeak.get(), (cpuNanos() - cpuStart) / 1_000_000);
        } finally {
            release.countDown();
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
            sampling.set(false);
            sampler.interrupt();
            sampler.join(1000);
        }
    }

    private static double percentile(long[] sorted, double percentile) {
        return sorted[Math.max(0, (int) Math.ceil(sorted.length * percentile) - 1)] / 1_000_000.0;
    }

    private static long cpuNanos() {
        return ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os
                ? os.getProcessCpuTime() : 0;
    }

    public static void main(String[] args) throws Exception {
        try {
            Map<String, String> options = options(args);
            if (options.containsKey("help")) {
                System.out.println("--mode virtual|platform --tasks 50000 --platform-pool 256 --blocking-millis 100 --timeout-seconds 120 --report path");
                return;
            }
            Config config = new Config(options.getOrDefault("mode", "virtual"),
                    Integer.parseInt(options.getOrDefault("tasks", "50000")),
                    Integer.parseInt(options.getOrDefault("platform-pool", "256")),
                    Integer.parseInt(options.getOrDefault("blocking-millis", "100")),
                    Integer.parseInt(options.getOrDefault("timeout-seconds", "120")));
            String json = run(config).json();
            if (options.containsKey("report")) Json.write(Path.of(options.get("report")), json);
            System.out.println(json);
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.err.println("Benchmark failed: " + e.getMessage());
            System.exit(2);
        }
    }

    static Map<String, String> options(String[] args) {
        Map<String, String> result = new HashMap<>();
        for (int i = 0; i < args.length; i++) {
            String name = args[i];
            if (name.equals("--help")) { result.put("help", "true"); continue; }
            if (!name.startsWith("--") || i + 1 >= args.length) throw new IllegalArgumentException("Expected --option value");
            String key = name.substring(2);
            if (!java.util.Set.of("mode", "tasks", "platform-pool", "blocking-millis", "timeout-seconds", "report").contains(key)) {
                throw new IllegalArgumentException("Unknown option " + name);
            }
            if (result.put(key, args[++i]) != null) throw new IllegalArgumentException("Repeated option " + name);
        }
        return result;
    }
}
