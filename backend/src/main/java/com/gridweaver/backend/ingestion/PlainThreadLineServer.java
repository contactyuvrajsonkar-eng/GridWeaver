package com.gridweaver.backend.ingestion;

import java.net.ServerSocket;
import java.net.Socket;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class PlainThreadLineServer {

	public static void main(String[] args) throws IOException {
		try (ServerSocket server = new ServerSocket(9000)) {
			while (true) {
				final Socket client = server.accept();
				System.out.println("Client connected from port" + client.getRemoteSocketAddress());
				Thread t = new Thread(() -> {
					try (Socket c = client) {
						BufferedReader reader = new BufferedReader(
								new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
						String message;
						while ((message = reader.readLine()) != null) {
							System.out.println("[" + Thread.currentThread().getName() + "] received:" + message);
						}
						System.out.println("[" + Thread.currentThread().getName() + "] is disconnected");
					} catch (IOException e) {
						e.printStackTrace();
					}

				});
				t.start();
			}

		}

	}
}
