package com.gridweaver.backend.telemetry;

import org.springframework.stereotype.Component;
import java.util.UUID;

import java.util.ArrayList;
import java.util.List;
@Component
public class TelemetryValidator {

	public List<String> validate(TelemetryEvent event) {
		List<String> problems = new ArrayList<>();
		
		 if(event.fault() == null)
		 {
		   problems.add("Fault is missing"); 
		 }
		 
		 
		try {
			UUID.fromString(event.eventId());	
		}
		catch(IllegalArgumentException e){
			problems.add("Event ID is not a valid UUID");
		}
		if(!event.deviceType().equals("SOLAR")&&!event.deviceType().equals("CONSUMER")&&!event.deviceType().equals("BATTERY")) {
			problems.add("Unknown device type");	
		}
		if(event.deviceType().equals("SOLAR")&& event.demandKw()!=null) {
			problems.add("Solar event should not contain demand");
		}
		if(event.deviceType().equals("SOLAR")&& event.generationKw()==null)
		{
			problems.add("Solar event is missing generation");	
		}
		if(event.deviceType().equals("SOLAR")&& event.generationKw()!=null && event.generationKw()<0)
		{
			problems.add("Solar generation cannot be negative");	
		}
		if(event.deviceType().equals("BATTERY")&& event.batterySocPct()!=null &&event.batterySocPct()>100)
		{
			problems.add("Battery SOC cannot be above 100");	
		}
		if(event.deviceType().equals("BATTERY")&& event.batterySocPct()!=null &&event.batterySocPct()<0)
		{
			problems.add("Battery SOC cannot be below 0");
		}
		if(event.deviceType().equals("BATTERY")&& event.batteryPowerKw()==null)
		{
			problems.add("Battery power is missing");
		}
		if(event.sequence()!=null &&event.sequence()<=0)
		{
			problems.add("Sequence must be greater than 0");
		}
		if(event.deviceType().equals("CONSUMER")&& event.demandKw()==null)
		{
			problems.add("Consumer event is missing demand");
		}
		if(event.deviceType().equals("BATTERY")&& event.generationKw()!=null)
		{
			problems.add("Battery event must not contain generation");
		}
		return problems;
	}
	
}
