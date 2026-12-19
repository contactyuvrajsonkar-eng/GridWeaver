package com.gridweaver.simulator;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Reserves a whole bounded run before any event can be emitted. A restart skips
 * unused reserved sequence values; gaps are valid, reuse is not. All final state
 * files must agree. Incomplete/corrupt state fails closed rather than resetting.
 */
final class SimulatorIdentity implements AutoCloseable {
    private static final int MAGIC = 0x47575331;
    private static final int FORMAT = 1;
    private static final int MAX_DEVICES = 50_000;
    private static final int CHECKSUM_BYTES = 32;
    private final String prefix;
    private final String namespaceId;
    private final Path directory;
    private final long generation;
    private final long rangeSize;
    private final long[] first;
    private final long[] last;
    private final FileChannel lockChannel;
    private final FileLock lock;
    private boolean closed;

    private SimulatorIdentity(String prefix, String namespaceId, Path directory, long generation,
            long rangeSize, long[] first, long[] last, FileChannel channel, FileLock lock) {
        this.prefix = prefix; this.namespaceId = namespaceId; this.directory = directory;
        this.generation = generation; this.rangeSize = rangeSize; this.first = first; this.last = last;
        this.lockChannel = channel; this.lock = lock;
    }

    static SimulatorIdentity reserve(SimulatorOptions options, String runId) throws IOException {
        long[] first = new long[options.devices()];
        long[] last = new long[options.devices()];
        if (options.identityMode().equals("isolated")) {
            Arrays.fill(first, 1);
            Arrays.fill(last, SolarTelemetryEvent.MAX_SEQUENCE);
            return new SimulatorIdentity("r" + runId.replace("-", ""), runId, null, 0, 0,
                    first, last, null, null);
        }
        Path directory = options.stateDirectory();
        Files.createDirectories(directory);
        Path markerPath = directory.resolve(options.devicePrefix() + ".identity");
        Path statePath = directory.resolve(options.devicePrefix() + ".state");
        Path guardPath = directory.resolve(options.devicePrefix() + ".guard");
        Path lockPath = directory.resolve(options.devicePrefix() + ".lock");
        boolean previousLockFile = Files.exists(lockPath);
        FileChannel channel = FileChannel.open(lockPath, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        FileLock lock = null;
        try {
            try { lock = channel.tryLock(); }
            catch (OverlappingFileLockException error) { throw new IOException("Identity namespace is already owned: " + options.devicePrefix(), error); }
            if (lock == null) throw new IOException("Identity namespace is already owned by another process: " + options.devicePrefix());
            boolean markerExists = Files.exists(markerPath);
            boolean stateExists = Files.exists(statePath);
            boolean guardExists = Files.exists(guardPath);
            Snapshot previous;
            if (!markerExists && !stateExists && !guardExists && !previousLockFile) {
                previous = new Snapshot(UUID.randomUUID().toString(), options.devicePrefix(), options.deviceType(), 0, new long[0]);
                byte[] initial = encode(previous);
                // A crash during creation leaves evidence; a later run will refuse partial initialization.
                atomicWrite(statePath, initial);
                atomicWrite(guardPath, initial);
                atomicWrite(markerPath, encode(new Snapshot(previous.namespaceId(), previous.prefix(), previous.type(), 0, new long[0])));
            } else {
                if (!markerExists || !stateExists || !guardExists) {
                    throw new IOException("Incomplete persistent identity state for " + options.devicePrefix()
                            + ": marker, state and guard are required; refusing to reset sequence");
                }
                Snapshot marker = decode(markerPath);
                previous = decode(statePath);
                Snapshot guard = decode(guardPath);
                if (marker.generation() != 0 || marker.highWater().length != 0
                        || !sameNamespace(marker, previous) || !sameNamespace(previous, guard)
                        || previous.generation() != guard.generation()
                        || !Arrays.equals(previous.highWater(), guard.highWater())) {
                    throw new IOException("Persistent identity state/guard/marker mismatch (partial commit or rollback); refusing sequence reset");
                }
            }
            if (!previous.prefix().equals(options.devicePrefix()) || !previous.type().equals(options.deviceType())) {
                throw new IOException("Persistent namespace prefix/device-type does not match its immutable identity marker; use the original configuration or a new prefix");
            }
            long periodNanos = Math.max(1, (long) (1_000_000_000d / options.eventsPerDevicePerSecond()));
            // Use the actual rounded pacing period, with extra safety slots; never allocate per event.
            long rangeSize = Math.addExact((long) Math.ceil(options.durationSeconds() * 1_000_000_000d / periodNanos), 32);
            long[] highWater = Arrays.copyOf(previous.highWater(), Math.max(previous.highWater().length, options.devices()));
            for (int index = 0; index < options.devices(); index++) {
                if (highWater[index] > SolarTelemetryEvent.MAX_SEQUENCE - rangeSize) {
                    throw new IOException("Sequence reservation would exceed the JavaScript-safe limit for device " + index);
                }
                first[index] = highWater[index] + 1;
                highWater[index] += rangeSize;
                last[index] = highWater[index];
            }
            long generation = Math.addExact(previous.generation(), 1);
            byte[] committed = encode(new Snapshot(previous.namespaceId(), previous.prefix(), previous.type(), generation, highWater));
            // Both fsynced atomic replacements finish before this object is returned to event workers.
            // If the process dies between them, the next run fails closed on their mismatch.
            atomicWrite(statePath, committed);
            atomicWrite(guardPath, committed);
            return new SimulatorIdentity(previous.prefix(), previous.namespaceId(), directory, generation, rangeSize,
                    first, last, channel, lock);
        } catch (IOException | RuntimeException error) {
            if (lock != null) try { lock.release(); } catch (IOException ignored) { }
            try { channel.close(); } catch (IOException ignored) { }
            if (error instanceof IOException io) throw io;
            throw new IOException("Unable to reserve persistent sequence range", error);
        }
    }

    String prefix() { return prefix; }
    long first(int device) { return first[device]; }
    long last(int device) { return last[device]; }

    Map<String, Object> report() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("namespaceId", namespaceId); result.put("generation", generation);
        result.put("stateDirectory", directory == null ? null : directory.toString());
        result.put("reservationStrategy", directory == null ? "isolated-run-identity-no-persistent-state"
                : "upfront-fsynced-atomic-checksummed-range-with-marker-and-guard-v1");
        result.put("reservedSlotsPerDevice", rangeSize);
        result.put("firstSequenceMin", Arrays.stream(first).min().orElse(0));
        result.put("firstSequenceMax", Arrays.stream(first).max().orElse(0));
        result.put("reservedThroughMin", directory == null ? null : Arrays.stream(last).min().orElse(0));
        result.put("reservedThroughMax", directory == null ? null : Arrays.stream(last).max().orElse(0));
        return result;
    }

    @Override public synchronized void close() throws IOException {
        if (closed) return;
        closed = true;
        IOException failure = null;
        if (lock != null) try { lock.release(); } catch (IOException error) { failure = error; }
        if (lockChannel != null) try { lockChannel.close(); } catch (IOException error) { if (failure == null) failure = error; }
        if (failure != null) throw failure;
    }

    private record Snapshot(String namespaceId, String prefix, String type, long generation, long[] highWater) { }

    private static boolean sameNamespace(Snapshot first, Snapshot second) {
        return first.namespaceId().equals(second.namespaceId()) && first.prefix().equals(second.prefix()) && first.type().equals(second.type());
    }

    private static byte[] encode(Snapshot snapshot) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream output = new DataOutputStream(bytes)) {
            output.writeInt(MAGIC); output.writeInt(FORMAT);
            output.writeUTF(snapshot.namespaceId()); output.writeUTF(snapshot.prefix()); output.writeUTF(snapshot.type());
            output.writeLong(snapshot.generation()); output.writeInt(snapshot.highWater().length);
            for (long value : snapshot.highWater()) output.writeLong(value);
        }
        byte[] body = bytes.toByteArray();
        bytes.write(checksum(body));
        return bytes.toByteArray();
    }

    private static Snapshot decode(Path path) throws IOException {
        long size = Files.size(path);
        if (size < CHECKSUM_BYTES + 32 || size > MAX_DEVICES * 8L + 1024) throw new IOException("Invalid persistent state length: " + path);
        byte[] bytes = Files.readAllBytes(path);
        byte[] body = Arrays.copyOf(bytes, bytes.length - CHECKSUM_BYTES);
        if (!MessageDigest.isEqual(checksum(body), Arrays.copyOfRange(bytes, body.length, bytes.length))) {
            throw new IOException("Persistent state checksum failed: " + path);
        }
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(body))) {
            if (input.readInt() != MAGIC || input.readInt() != FORMAT) throw new IOException("Unknown persistent state format: " + path);
            String namespaceId = input.readUTF();
            try { UUID.fromString(namespaceId); } catch (IllegalArgumentException error) { throw new IOException("Invalid namespace identity", error); }
            String prefix = input.readUTF();
            String type = input.readUTF();
            if (!prefix.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,39}") || !SetOfTypes.contains(type)) throw new IOException("Invalid identity configuration: " + path);
            long generation = input.readLong();
            int count = input.readInt();
            if (generation < 0 || count < 0 || count > MAX_DEVICES) throw new IOException("Invalid state generation/device count: " + path);
            long[] highWater = new long[count];
            for (int index = 0; index < count; index++) {
                highWater[index] = input.readLong();
                if (highWater[index] < 0 || highWater[index] > SolarTelemetryEvent.MAX_SEQUENCE) throw new IOException("Invalid persisted sequence: " + path);
            }
            if (input.available() != 0) throw new IOException("Trailing data in persistent state: " + path);
            return new Snapshot(namespaceId, prefix, type, generation, highWater);
        }
    }

    private static final java.util.Set<String> SetOfTypes = java.util.Set.of("solar", "battery", "consumer", "mixed");

    private static byte[] checksum(byte[] value) {
        try { return MessageDigest.getInstance("SHA-256").digest(value); }
        catch (NoSuchAlgorithmException error) { throw new IllegalStateException("JDK lacks SHA-256", error); }
    }

    private static void atomicWrite(Path destination, byte[] bytes) throws IOException {
        Path pending = Files.createTempFile(destination.getParent(), destination.getFileName().toString() + ".pending-", ".tmp");
        try {
            try (FileChannel output = FileChannel.open(pending, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) output.write(buffer);
                output.force(true);
            }
            // No non-atomic fallback: a filesystem without this primitive must fail before emission.
            Files.move(pending, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(pending); // Only this method's own temporary file, never committed state.
        }
    }
}
