package com.gridweaver.backend.ingestion;
import java.util.concurrent.atomic.AtomicLong;
import java.net.ServerSocket;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.gridweaver.backend.telemetry.TelemetryEvent;
import java.net.Socket;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;


public class PlainThreadLineServer {
	static final ObjectMapper mapper= new ObjectMapper(); 
	static final AtomicLong parsedCount = new AtomicLong(0);
	static final AtomicLong rejectedCount = new AtomicLong(0);
	
	public static void main(String[] args) throws IOException 
	{
		try (ServerSocket server = new ServerSocket(9000)) {
			System.out.println("GridWeaver server is listening on port 9000...");
			while (true) {
				final Socket client = server.accept();
				System.out.println("Client connected from port" + client.getRemoteSocketAddress());
				Thread t = new Thread(() -> {
					try (Socket c = client) {
						BufferedReader reader = new BufferedReader(
								new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
						String message;
						while ((message = reader.readLine()) != null) {
							 parseAndPrint(message); 
						}
						System.out.println("[" + Thread.currentThread().getName() + "] is disconnected");
						System.out.println("Total parsed: " + parsedCount.get());
						System.out.println("Total rejected: " + rejectedCount.get());
					} catch (IOException e) {
						e.printStackTrace();
					}

				});
				t.start();
			}
		}

		}
		private static void parseAndPrint(String json)
		{
			
			try 
			{
			TelemetryEvent event=mapper.readValue(json, TelemetryEvent.class);
			parsedCount.incrementAndGet();
			System.out.println("[" + Thread.currentThread().getName()+ "] device: " + event.deviceId() + " received: " + event);
			}
			catch(JacksonException e)
			{
				rejectedCount.incrementAndGet();
				System.out.println("["+Thread.currentThread().getName()+"] rejected: invalid JSON");
			}
			
		}

}
