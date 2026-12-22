package com.gridweaver.benchmarks;

import static org.junit.jupiter.api.Assertions.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;

class ReferenceTcpReceiverTest {
    private ReferenceTcpReceiver receiver(int limit) throws Exception {
        var receiver = new ReferenceTcpReceiver(new ReferenceTcpReceiver.Config("127.0.0.1", 0, limit, 8, null, null, null));
        receiver.start();
        return receiver;
    }

    private static void await(BooleanSupplier condition) throws Exception {
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            while (!condition.getAsBoolean()) Thread.sleep(5);
        });
    }

    @Test void countsLiveSocketsSplitFramesAndCrLf() throws Exception {
        try (var receiver = receiver(1024); var first = new Socket("127.0.0.1", receiver.port());
             var second = new Socket("127.0.0.1", receiver.port())) {
            await(() -> receiver.snapshot().activeConnections() == 2);
            first.getOutputStream().write("{\"deviceType\":".getBytes(StandardCharsets.UTF_8));
            first.getOutputStream().write("\"SOLAR\"}\r\n{\"deviceType\":\"BATTERY\"}\n".getBytes(StandardCharsets.UTF_8));
            second.getOutputStream().write("{\"deviceType\":\"CONSUMER\"}\n".getBytes(StandardCharsets.UTF_8));
            await(() -> receiver.snapshot().receivedFrames() == 3);
            var snapshot = receiver.snapshot();
            assertAll(() -> assertEquals(2, snapshot.peakConnections()), () -> assertEquals(0, snapshot.framingErrors()),
                    () -> assertEquals(1, snapshot.solarFrames()), () -> assertEquals(1, snapshot.batteryFrames()),
                    () -> assertEquals(1, snapshot.consumerFrames()), () -> assertTrue(snapshot.bytesReceived() > 0));
        }
    }

    @Test void rejectsOverlongFrameAndRecoversAtNextNewline() throws Exception {
        try (var receiver = receiver(64); var socket = new Socket("127.0.0.1", receiver.port())) {
            socket.getOutputStream().write(("x".repeat(65) + "\n{\"deviceType\":\"SOLAR\"}\n").getBytes(StandardCharsets.UTF_8));
            await(() -> receiver.snapshot().receivedFrames() == 1);
            assertEquals(1, receiver.snapshot().framingErrors());
        }
    }

    @Test void rejectsInvalidUtf8AndUnterminatedFrame() throws Exception {
        try (var receiver = receiver(1024)) {
            try (var socket = new Socket("127.0.0.1", receiver.port())) {
                socket.getOutputStream().write(new byte[] {'{', (byte) 0xc3, (byte) 0x28, '}', '\n'});
                socket.getOutputStream().write("{\"deviceType\":\"SOLAR\"}".getBytes(StandardCharsets.UTF_8));
            }
            await(() -> receiver.snapshot().framingErrors() >= 2);
            assertEquals(0, receiver.snapshot().receivedFrames());
        }
    }

    @Test void refusesNonLoopbackBinding() {
        try (var receiver = new ReferenceTcpReceiver(new ReferenceTcpReceiver.Config("0.0.0.0", 0, 64, 8, null, null, null))) {
            assertThrows(IllegalArgumentException.class, receiver::start);
        }
    }
}
