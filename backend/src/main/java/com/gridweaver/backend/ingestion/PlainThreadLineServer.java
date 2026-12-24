package com.gridweaver.backend.ingestion;
import java.util.concurrent.atomic.AtomicLong;

import java.net.ServerSocket;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.gridweaver.backend.telemetry.TelemetryEvent;
import java.net.Socket;


import java.io.IOException;



public class PlainThreadLineServer {
	static final ObjectMapper mapper= new ObjectMapper(); 
	static final AtomicLong parsedCount = new AtomicLong(0);
	static final AtomicLong rejectedCount = new AtomicLong(0);
	static final AtomicLong oversizedCount = new AtomicLong(0);
	static final AtomicLong invalidUtf8Count = new AtomicLong(0);
	static final AtomicLong clientThreadCounter=new AtomicLong(0);
	
	public static void main(String[] args) throws IOException 
	{
		try (ServerSocket server = new ServerSocket(9000)) {
			System.out.println("GridWeaver server is listening on port 9000...");
			while (true) {
				final Socket client = server.accept();
				long clientNumber=clientThreadCounter.incrementAndGet();
				String threadName="vt-client-"+clientNumber;
				Thread.ofVirtual().name(threadName).start(() -> {
					System.out.println("["+threadName+"] "+"connected from port " + client.getInetAddress().getHostAddress()+":"+client.getPort()+" ,"+ "virtual = "+Thread.currentThread().isVirtual());
					try (Socket c = client) {
						BoundedLineReader reader = new BoundedLineReader(c.getInputStream());
						String message;
						while ((message = reader.readLine()) != null) {
							 parseAndPrint(message); 
						}
						
						
					} catch (IOException e) 
					{
						e.printStackTrace();
					}
					catch(LineTooLongException e)
					{
						oversizedCount.incrementAndGet();
						System.out.println("[" + Thread.currentThread().getName()
						        + "] rejected: line too long");
					}
					catch(InvalidUtf8Exception e)
					{
						invalidUtf8Count.incrementAndGet();
						System.out.println("[" + Thread.currentThread().getName()
						        + "] rejected: invalid UTF-8");
					}
					finally {
						System.out.println("[" + Thread.currentThread().getName() + "] is disconnected");
						System.out.println("Total parsed: " + parsedCount.get());
						System.out.println("Total rejected: " + rejectedCount.get());
						System.out.println("Total oversized: " + oversizedCount.get());
						System.out.println("Total invalid UTF-8: " + invalidUtf8Count.get());
					}

				});
				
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
