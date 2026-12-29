package com.gridweaver.backend.telemetry;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class TelemetryValidatorTest {

	@Test
	void shouldAcceptValidSolarEvent() {
		TelemetryValidator validator = new TelemetryValidator();
		TelemetryEvent event = validSolarEvent();
		List<String> problems = validator.validate(event);
		assertTrue(problems.isEmpty());
	}
	
	@Test
	void shouldAcceptValidConsumerEvent() {
		TelemetryValidator validator=new TelemetryValidator();
		TelemetryEvent consumer=validConsumerEvent();
		List<String> problems = validator.validate(consumer);
		assertTrue(problems.isEmpty());	
	}
	
	@Test
	void shouldAcceptValidBatteryEvent() {
		TelemetryValidator validator=new TelemetryValidator();
		TelemetryEvent battery=validBatteryEvent();
		List<String> problems = validator.validate(battery);
		assertTrue(problems.isEmpty());
	}

	@Test
	void shouldRejectEventWhenFaultIsMissing() {
	 TelemetryValidator validator = new TelemetryValidator();
	 TelemetryEvent event=new TelemetryEvent("solar-01","550e8400-e29b-41d4-a716-446655440000","2026-12-24T10:00:00Z","SOLAR","1.0","zone-a",1,null,20.0,null,null,null);
	 List<String> problems = validator.validate(event);
	 assertFalse(problems.isEmpty());
	}
	
	@Test
	void shouldRejectEventWhenIdIsInvalid() {
	TelemetryValidator validator=new TelemetryValidator();
	TelemetryEvent event=new TelemetryEvent("solar-01","hello-123","2026-12-24T10:00:00Z","SOLAR","1.0","zone-a",1,false,20.0,null,null,null);
	List<String> problems=validator.validate(event);
	assertFalse(problems.isEmpty());
	}
	
	@Test
	void shouldRejectUnknownDeviceType() {
	TelemetryValidator validator=new TelemetryValidator();
	TelemetryEvent event=new TelemetryEvent("solar-01","550e8400-e29b-41d4-a716-446655440000","2026-12-24T10:00:00Z","UNKNOWN","1.0","zone-a",1,false,20.0,null,null,null);
	List<String> problems=validator.validate(event);
	assertFalse(problems.isEmpty());
	}
	
	@Test
	void shouldRejectSolarEventWithDemand() 
	{
		TelemetryValidator validator=new TelemetryValidator();
		TelemetryEvent event=new TelemetryEvent("solar-01","550e8400-e29b-41d4-a716-446655440000","2026-12-24T10:00:00Z","SOLAR","1.0","zone-a",1,false,20.0,15.0,null,null);
		List<String> problems=validator.validate(event);
		assertFalse(problems.isEmpty());
		
	}
	@Test
	void shouldRejectSolarEventWithoutGeneration()
	{
	TelemetryValidator validator=new TelemetryValidator();
	TelemetryEvent event=new TelemetryEvent("solar-01","550e8400-e29b-41d4-a716-446655440000","2026-12-24T10:00:00Z","SOLAR","1.0","zone-a",1,false,null,null,null,null);
	List<String> problems=validator.validate(event);
	assertFalse(problems.isEmpty());
	}
	
	@Test
	void shouldRejectNegativeGeneration()
	{
		TelemetryValidator validator=new TelemetryValidator();
		TelemetryEvent event=new TelemetryEvent("solar-01","550e8400-e29b-41d4-a716-446655440000","2026-12-24T10:00:00Z","SOLAR","1.0","zone-a",1,false,-5.0,null,null,null);
		List<String> problems=validator.validate(event);
		assertFalse(problems.isEmpty());	
	}
	
	@Test
	void shouldRejectBatterySocAbove100() {
		TelemetryValidator validator=new TelemetryValidator();
		TelemetryEvent event=new TelemetryEvent("battery-01","550e8400-e29b-41d4-a716-446655440000","2026-12-24T10:00:00Z","BATTERY","1.0","zone-a",1,false,null,null,101.0,-5.0);
		List<String> problems = validator.validate(event);
		assertFalse(problems.isEmpty());
	}
	
	@Test
	void shouldRejectBatterySocBelowZero() {
		TelemetryValidator validator=new TelemetryValidator();
		TelemetryEvent event=new TelemetryEvent("battery-01","550e8400-e29b-41d4-a716-446655440000","2026-12-24T10:00:00Z","BATTERY","1.0","zone-a",1,false,null,null,-1.0,-5.0);
		List<String> problems = validator.validate(event);
		assertFalse(problems.isEmpty());
	}
	
	@Test
	void shouldRejectBatteryWhenPowerIsMissing() {
		TelemetryValidator validator=new TelemetryValidator();
		TelemetryEvent event=new TelemetryEvent("battery-01","550e8400-e29b-41d4-a716-446655440000","2026-12-24T10:00:00Z","BATTERY","1.0","zone-a",1,false,null,null,75.0,null);
		List<String> problems = validator.validate(event);
		assertFalse(problems.isEmpty());
	}
	
	@Test
	void shouldRejectSequenceWhenZero() {
		TelemetryValidator validator=new TelemetryValidator();
		TelemetryEvent event=new TelemetryEvent("battery-01","550e8400-e29b-41d4-a716-446655440000","2026-12-24T10:00:00Z","BATTERY","1.0","zone-a",0,false,null,null,75.0,-5.0);
		List<String> problems = validator.validate(event);
		assertFalse(problems.isEmpty());
	}
	
	@Test
	void shouldRejectSequenceWhenNegative() {
		TelemetryValidator validator=new TelemetryValidator();
		TelemetryEvent event = new TelemetryEvent("battery-01", "550e8400-e29b-41d4-a716-446655440000", "2026-12-24T10:00:00Z", "BATTERY", "1.0", "zone-a", -1, false, null, null, 75.0, -5.0);
		List<String> problems = validator.validate(event);
		assertFalse(problems.isEmpty());
	}
	@Test
	void shouldRejectConsumerWhenDemandIsMissing() {
		TelemetryValidator validator=new TelemetryValidator();
		TelemetryEvent event = new TelemetryEvent("consumer-01", "550e8400-e29b-41d4-a716-446655440000", "2026-12-24T10:00:00Z", "CONSUMER", "1.0", "zone-a", 1, false, null, null, null, null);
		List<String> problems = validator.validate(event);
		assertFalse(problems.isEmpty());
	}
	@Test
	void shouldRejectBatteryEventWithGeneration() {
		TelemetryValidator validator=new TelemetryValidator();
		TelemetryEvent event = new TelemetryEvent("battery-01", "550e8400-e29b-41d4-a716-446655440000", "2026-12-24T10:00:00Z", "BATTERY", "1.0", "zone-a", 1, false, 20.0, null, 75.0, -5.0);
		List<String> problems = validator.validate(event);
		assertFalse(problems.isEmpty());
	}
	
	@Test
	void shouldAcceptBatterySocAtZero() {
		TelemetryValidator validator=new TelemetryValidator();
		TelemetryEvent event = new TelemetryEvent("battery-01", "550e8400-e29b-41d4-a716-446655440000", "2026-12-24T10:00:00Z", "BATTERY", "1.0", "zone-a", 1, false, null, null, 0.0, -5.0);
		List<String> problems = validator.validate(event);
		assertTrue(problems.isEmpty());
	}
	
	@Test
	void shouldAcceptBatterySocExactly100() {
		TelemetryValidator validator=new TelemetryValidator();
		TelemetryEvent event = new TelemetryEvent("battery-01", "550e8400-e29b-41d4-a716-446655440000", "2026-12-24T10:00:00Z", "BATTERY", "1.0", "zone-a", 1, false, null, null, 100.0, -5.0);
		List<String> problems = validator.validate(event);
		assertTrue(problems.isEmpty());
	}
	
	@Test
	void shouldReturnMultipleProblemsForInvalidEvent() {
		TelemetryValidator validator=new TelemetryValidator();
		TelemetryEvent event = new TelemetryEvent("solar-01", "hello-123", "2026-12-24T10:00:00Z", "SOLAR", "1.0", "zone-a", 1, null, -5.0, null, null, null);
		List<String> problems = validator.validate(event);
		assertTrue(problems.size() >= 3);	
	}
	
	
	private TelemetryEvent validSolarEvent() {
		return new TelemetryEvent("solar-01", "550e8400-e29b-41d4-a716-446655440000", "2026-12-24T10:00:00Z", "SOLAR",
				"1.0", "zone-a", 1, false, 20.0, null, null, null);
	}

	private TelemetryEvent validConsumerEvent() {
		return new TelemetryEvent("consumer-01", "550e8400-e29b-41d4-a716-446655440000", "2026-12-24T10:00:00Z",
				"CONSUMER", "1.0", "zone-a", 1, false, null, 15.0, null, null);
	}
	
	private TelemetryEvent validBatteryEvent() {
		return new TelemetryEvent("battery-01", "550e8400-e29b-41d4-a716-446655440000", "2026-12-24T10:00:00Z",
				"BATTERY", "1.0", "zone-a", 1, false, null, null, 75.0, -5.0);
	}
	
}
