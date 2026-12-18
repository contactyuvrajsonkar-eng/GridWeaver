package com.gridweaver.backend.telemetry;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

public class ParseDemo {

	public static void main(String[] args) {
		ObjectMapper mapper=new ObjectMapper();
		String solarJson = "{\"deviceId\":\"SOLAR-A-001\",\"generationKw\":4.2,\"schemaVersion\":\"1.0\",\"eventId\":\"4498f32a-8856-4916-b148-09bcbeef89ae\",\"regionId\":\"ZONE-A\",\"deviceType\":\"SOLAR\",\"sequence\":1042,\"observedAt\":\"2026-12-16T09:30:00Z\",\"fault\":false}";
		String consumerJson = "{\"deviceId\":\"CONSUMER-B-001\",\"demandKw\":3.9,\"schemaVersion\":\"1.0\",\"eventId\":\"241bfe61-2557-424b-aba7-ac58d753b41f\",\"regionId\":\"ZONE-B\",\"deviceType\":\"CONSUMER\",\"sequence\":1950,\"observedAt\":\"2026-12-16T09:30:00Z\",\"fault\":false}";
		String batteryJson = "{\"deviceId\":\"BATTERY-A-001\",\"batterySocPct\":55,\"batteryPowerKw\":-2.5,\"schemaVersion\":\"1.0\",\"eventId\":\"579aeac1-130a-4a56-ae22-ff4b9349a305\",\"regionId\":\"ZONE-A\",\"deviceType\":\"BATTERY\",\"sequence\":1989,\"observedAt\":\"2026-12-16T09:30:00Z\",\"fault\":false}";
		String brokensolarJson = "{\"deviceId\":\"SOLAR-A-001\",\"generationKw\":4.2,\"schemaVersion\":\"1.0\",\"eventId\":\"4498f32a-8856-4916-b148-09bcbeef89ae\",\"regionId\":\"ZONE-A\",\"deviceType\":\"SOLAR\",\"sequence\":1042,\"observedAt\":\"2026-12-16T09:30:00Z\",\"fault\":false";
		
		
		//parseAndPrint 
	
		parseAndPrint(mapper,"SOLAR",solarJson);
		parseAndPrint(mapper,"CONSUMER",consumerJson);
		parseAndPrint(mapper,"BATTERY",batteryJson);
		
		//parse brokensolarJson
		parseAndPrint(mapper,"BROKENSOLAR",brokensolarJson);
	}
		public static void parseAndPrint(ObjectMapper mapper,String Label,String json)
		{
			try
			{
			TelemetryEvent event= mapper.readValue(json,TelemetryEvent.class);
			System.out.println(Label+":"+event);
			}
		
         catch(JacksonException e)
		{
         System.out.println(Label+"-Bad line: " + e.getMessage());	 
		}
	}
}

