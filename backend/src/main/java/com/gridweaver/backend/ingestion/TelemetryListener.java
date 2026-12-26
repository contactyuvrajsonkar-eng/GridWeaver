package com.gridweaver.backend.ingestion;

import java.util.concurrent.atomic.AtomicLong;
import java.io.IOException;
import java.net.Socket;
import java.net.ServerSocket;
import java.net.InetSocketAddress;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;

@Component
public class TelemetryListener implements SmartLifecycle {

	private final LineProcessor processor;
	private final IngestionMetrics metrics;
	private ServerSocket serverSocket;
	@Value("${gridweaver.ingestion.host:127.0.0.1}")
	private String host;

	@Value("${gridweaver.ingestion.port:9000}")
	private int port;
	private volatile boolean running = false;
	private final AtomicLong clientThreadCounter = new AtomicLong();

	public TelemetryListener(LineProcessor processor, IngestionMetrics metrics) {
		this.processor = processor;
		this.metrics = metrics;
	}

	
		private void acceptLoop() {
		    while (running) {
		        try {
		            Socket client = serverSocket.accept();
		            Thread.ofVirtual()
		            .name("vt-client-", clientThreadCounter.getAndIncrement())
		            .start(() -> handleClient(client));

		        } catch (IOException e) {
		            if (!running) {
		                break;
		            }

		            System.err.println("Server accept error: " + e.getMessage());

		            try {
		                Thread.sleep(1000);
		            } catch (InterruptedException ex) {
		                Thread.currentThread().interrupt();
		                break;
		            }
		        }
		    }
		
	}

	private void handleClient(Socket client) {
		try (Socket clientSocket = client) {
			BoundedLineReader reader = new BoundedLineReader(clientSocket.getInputStream());
			String line;
			while ((line = reader.readLine()) != null) {

				processor.process(line);
			}
		} catch (LineTooLongException e) {
			metrics.incrementOversized();
			metrics.incrementRejected();
			System.err.println("Client " + client.getRemoteSocketAddress()
	        + " disconnected: oversized line");
		} catch (InvalidUtf8Exception e) {
			metrics.incrementInvalidUtf8();
			metrics.incrementRejected();
			System.err.println("Client " + client.getRemoteSocketAddress()
	        + " disconnected: invalid UTF-8");
		} catch (IOException e) {

			System.err.println("Client connection error: " + e.getMessage());

		}

	}

	@Override
	public void start() {

		try {
			serverSocket = new ServerSocket();
			serverSocket.bind(new InetSocketAddress(host, port));
			System.out.println("Telemetry listener is listening on " + host + ":" + port);
			running = true;
			Thread.ofVirtual().start(() -> acceptLoop());
		} catch (IOException e) {
			running = false;
			throw new IllegalStateException("Failed to start telemetry listener on "
		            + host + ":" + port, e);
		}
	}

	@Override
	public void stop() {
		running = false;
		try {
			if (serverSocket != null) {
				serverSocket.close();
			}
		} catch (IOException e) {
			System.err.println("Error while closing server socket: " + e.getMessage());
		}

	}

	@Override
	public boolean isRunning() {

		return running;
	}
}
