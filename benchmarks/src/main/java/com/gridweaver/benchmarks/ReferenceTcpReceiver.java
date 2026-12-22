package com.gridweaver.benchmarks;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Files;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Local framing/load-test harness only. This is not the GridWeaver backend. */
public final class ReferenceTcpReceiver implements AutoCloseable {
    private static final Pattern DEVICE_TYPE = Pattern.compile("\"deviceType\"\\s*:\\s*\"(SOLAR|BATTERY|CONSUMER)\"");
    private static final Pattern SCENARIO = Pattern.compile("\"scenario\"\\s*:\\s*\"(NORMAL|STORM)\"");

    public record Config(String host, int port, int maxFrameBytes, int maxConnections, Path report, Path readyFile, Path stopFile) {
        public Config {
            if (port < 0 || port > 65535) throw new IllegalArgumentException("port must be 0..65535");
            if (maxFrameBytes < 64 || maxFrameBytes > 1_048_576) throw new IllegalArgumentException("max-frame-bytes must be 64..1048576");
            if (maxConnections < 1 || maxConnections > 100_000) throw new IllegalArgumentException("max-connections must be 1..100000");
        }
    }

    public record Snapshot(String status, int port, long elapsedMillis, long acceptedConnections, int activeConnections,
                           int peakConnections, long rejectedConnections, long receivedFrames, long framingErrors,
                           long bytesReceived, long solarFrames, long batteryFrames, long consumerFrames, long unclassifiedFrames,
                           long normalFrames, long stormFrames) {
        public String json() {
            return String.format(Locale.ROOT,
                    "{\"status\":%s,\"harnessOnly\":true,\"port\":%d,\"elapsedSeconds\":%.3f,"
                    + "\"acceptedConnections\":%d,\"activeConnections\":%d,\"peakConnections\":%d,\"rejectedConnections\":%d,"
                    + "\"receivedFrames\":%d,\"framingErrors\":%d,\"bytesReceived\":%d,"
                    + "\"solarFrames\":%d,\"batteryFrames\":%d,\"consumerFrames\":%d,\"unclassifiedFrames\":%d,"
                    + "\"normalFrames\":%d,\"stormFrames\":%d,"
                    + "\"validation\":\"UTF-8, bounded newline framing, object envelope, deviceType classification; not full JSON/schema validation\"}",
                    Json.quote(status), port, elapsedMillis / 1000.0, acceptedConnections, activeConnections, peakConnections,
                    rejectedConnections, receivedFrames, framingErrors, bytesReceived, solarFrames, batteryFrames, consumerFrames, unclassifiedFrames,
                    normalFrames, stormFrames);
        }
    }

    private final Config config;
    private final Set<Socket> sockets = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean running = new AtomicBoolean();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicLong accepted = new AtomicLong();
    private final AtomicInteger active = new AtomicInteger();
    private final AtomicInteger peak = new AtomicInteger();
    private final AtomicLong rejected = new AtomicLong();
    private final AtomicLong received = new AtomicLong();
    private final AtomicLong errors = new AtomicLong();
    private final AtomicLong bytes = new AtomicLong();
    private final AtomicLong solar = new AtomicLong();
    private final AtomicLong battery = new AtomicLong();
    private final AtomicLong consumer = new AtomicLong();
    private final AtomicLong unclassified = new AtomicLong();
    private final AtomicLong normal = new AtomicLong();
    private final AtomicLong storm = new AtomicLong();
    private final CountDownLatch terminated = new CountDownLatch(1);
    private final ExecutorService connections = Executors.newVirtualThreadPerTaskExecutor();
    private final ScheduledExecutorService reporter = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("reference-receiver-report").factory());
    private ServerSocket server;
    private Thread acceptThread;
    private long startedNanos;

    public ReferenceTcpReceiver(Config config) { this.config = config; }

    public synchronized void start() throws IOException {
        if (running.get() || closed.get()) throw new IllegalStateException("Receiver cannot be restarted");
        InetAddress address = InetAddress.getByName(config.host());
        if (!address.isLoopbackAddress()) throw new IllegalArgumentException("Reference receiver binds loopback only");
        server = new ServerSocket();
        try {
            server.setReuseAddress(true);
            server.bind(new InetSocketAddress(address, config.port()), 2048);
            startedNanos = System.nanoTime();
            running.set(true);
            writeReport();
            if (config.readyFile() != null) {
                Json.write(config.readyFile(), "{\"port\":" + server.getLocalPort() + ",\"readyAt\":" + Json.quote(Instant.now().toString()) + "}");
            }
            acceptThread = Thread.ofPlatform().name("reference-receiver-accept").start(this::acceptLoop);
            reporter.scheduleAtFixedRate(() -> {
                if (config.stopFile() != null && Files.exists(config.stopFile())) close();
                else writeReport();
            }, 1, 1, TimeUnit.SECONDS);
        } catch (IOException | RuntimeException e) {
            close();
            throw e;
        }
    }

    public int port() { return server.getLocalPort(); }

    private void acceptLoop() {
        while (running.get()) {
            try {
                Socket socket = server.accept();
                if (!running.get() || active.get() >= config.maxConnections()) {
                    rejected.incrementAndGet();
                    socket.close();
                    continue;
                }
                socket.setTcpNoDelay(true);
                sockets.add(socket);
                int current = active.incrementAndGet();
                peak.accumulateAndGet(current, Math::max);
                accepted.incrementAndGet();
                try {
                    connections.submit(() -> readConnection(socket));
                } catch (RuntimeException e) {
                    sockets.remove(socket);
                    active.decrementAndGet();
                    socket.close();
                    if (running.get()) throw e;
                }
            } catch (IOException | RuntimeException e) {
                if (running.get()) {
                    System.err.println("Reference receiver accept failed: " + e.getMessage());
                    close();
                }
            }
        }
    }

    private void readConnection(Socket socket) {
        ByteArrayOutputStream frame = new ByteArrayOutputStream(256);
        byte[] buffer = new byte[1024];
        boolean oversized = false;
        try (socket; InputStream input = socket.getInputStream()) {
            int count;
            while (running.get() && (count = input.read(buffer)) != -1) {
                bytes.addAndGet(count);
                for (int i = 0; i < count; i++) {
                    int value = buffer[i] & 0xff;
                    if (value == '\n') {
                        if (!oversized) consumeFrame(frame.toByteArray());
                        frame.reset();
                        oversized = false;
                    } else if (!oversized) {
                        if (frame.size() == config.maxFrameBytes()) {
                            errors.incrementAndGet();
                            frame.reset();
                            oversized = true;
                        } else {
                            frame.write(value);
                        }
                    }
                }
            }
            if (frame.size() > 0) errors.incrementAndGet(); // Incomplete frame at EOF/shutdown.
        } catch (IOException e) {
            if (running.get()) errors.incrementAndGet();
        } finally {
            sockets.remove(socket);
            active.decrementAndGet();
        }
    }

    private void consumeFrame(byte[] raw) {
        int size = raw.length;
        if (size > 0 && raw[size - 1] == '\r') size--;
        try {
            String text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(raw, 0, size)).toString().trim();
            if (text.isEmpty() || !text.startsWith("{") || !text.endsWith("}")) {
                errors.incrementAndGet();
                return;
            }
            Matcher matcher = DEVICE_TYPE.matcher(text);
            if (matcher.find()) {
                switch (matcher.group(1)) {
                    case "SOLAR" -> solar.incrementAndGet();
                    case "BATTERY" -> battery.incrementAndGet();
                    case "CONSUMER" -> consumer.incrementAndGet();
                    default -> throw new IllegalStateException();
                }
            } else unclassified.incrementAndGet();
            Matcher scenarioMatcher = SCENARIO.matcher(text);
            if (scenarioMatcher.find()) {
                if (scenarioMatcher.group(1).equals("STORM")) storm.incrementAndGet();
                else normal.incrementAndGet();
            }
            received.incrementAndGet();
        } catch (CharacterCodingException e) {
            errors.incrementAndGet();
        }
    }

    public Snapshot snapshot() {
        return new Snapshot(running.get() ? "running" : "stopped", server == null ? config.port() : server.getLocalPort(),
                startedNanos == 0 ? 0 : TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos),
                accepted.get(), active.get(), peak.get(), rejected.get(), received.get(), errors.get(), bytes.get(),
                solar.get(), battery.get(), consumer.get(), unclassified.get(), normal.get(), storm.get());
    }

    private synchronized void writeReport() {
        if (config.report() == null) return;
        try { Json.write(config.report(), snapshot().json()); }
        catch (IOException e) { System.err.println("Could not write receiver report: " + e.getMessage()); }
    }

    @Override public void close() {
        if (!closed.compareAndSet(false, true)) return;
        running.set(false);
        reporter.shutdown();
        if (server != null) try { server.close(); } catch (IOException ignored) { }
        for (Socket socket : sockets) try { socket.close(); } catch (IOException ignored) { }
        connections.shutdownNow();
        try { connections.awaitTermination(5, TimeUnit.SECONDS); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        writeReport();
        terminated.countDown();
    }

    public static void main(String[] args) throws Exception {
        Map<String, String> options = new HashMap<>();
        try {
            for (int i = 0; i < args.length; i++) {
                if (args[i].equals("--help")) {
                    System.out.println("LOCAL TEST HARNESS ONLY. --host 127.0.0.1 --port 9000 --report path --ready-file path --stop-file path --duration-seconds 0 --max-frame-bytes 65536 --max-connections 20000");
                    return;
                }
                if (!args[i].startsWith("--") || i + 1 >= args.length) throw new IllegalArgumentException("Expected --option value");
                String key = args[i].substring(2);
                if (!Set.of("host", "port", "report", "ready-file", "stop-file", "duration-seconds", "max-frame-bytes", "max-connections").contains(key)) {
                    throw new IllegalArgumentException("Unknown option --" + key);
                }
                if (options.put(key, args[++i]) != null) throw new IllegalArgumentException("Repeated option --" + key);
            }
            int duration = Integer.parseInt(options.getOrDefault("duration-seconds", "0"));
            if (duration < 0 || duration > 86400) throw new IllegalArgumentException("duration-seconds must be 0..86400");
            Config config = new Config(options.getOrDefault("host", "127.0.0.1"), Integer.parseInt(options.getOrDefault("port", "9000")),
                    Integer.parseInt(options.getOrDefault("max-frame-bytes", "65536")),
                    Integer.parseInt(options.getOrDefault("max-connections", "20000")),
                    options.containsKey("report") ? Path.of(options.get("report")) : null,
                    options.containsKey("ready-file") ? Path.of(options.get("ready-file")) : null,
                    options.containsKey("stop-file") ? Path.of(options.get("stop-file")) : null);
            try (ReferenceTcpReceiver receiver = new ReferenceTcpReceiver(config)) {
                Runtime.getRuntime().addShutdownHook(Thread.ofPlatform().unstarted(receiver::close));
                receiver.start();
                System.err.println("LOCAL framing test harness listening on " + config.host() + ":" + receiver.port());
                if (duration > 0) receiver.terminated.await(duration, TimeUnit.SECONDS);
                else receiver.terminated.await();
                receiver.close();
                System.out.println(receiver.snapshot().json());
            }
        } catch (IllegalArgumentException e) {
            System.err.println("Receiver failed: " + e.getMessage());
            System.exit(2);
        }
    }
}
