package com.gridweaver.backend.battery;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BatteryStateMachineTest {

	BatteryStateMachine machine = new BatteryStateMachine();
	@Test
	void shouldStayIdleWhenSocIsBelowDischargeThreshold() {
		BatteryState currentState = BatteryState.IDLE;
		BatteryInput input = new BatteryInput(24, false, 85, null, 10, true, true, false, null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.IDLE, result.newState());
	}

	@Test
	void shouldDischargeWhenSocIs25AndLoadIs80() {
		BatteryState currentState = BatteryState.DISCHARGING;
		BatteryInput input = new BatteryInput(25, false, 80, null, 10, true, true, false, null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.DISCHARGING, result.newState());
	}

	@Test
	void shouldStayIdleWhenLoadIs79() {
		BatteryState currentState = BatteryState.IDLE;
		BatteryInput input = new BatteryInput(25, false, 79, null, 10, true, true, false, null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.IDLE, result.newState());
	}

	@Test
	void shouldStayDischargingWhenSocIs21() {
		BatteryState currentState = BatteryState.DISCHARGING;
		BatteryInput input = new BatteryInput(21, false, 80, null, 10, true, true, false, null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.DISCHARGING, result.newState());
	}

	@Test
	void shouldStopDischargingWhenSocIs20() {
		BatteryState currentState = BatteryState.DISCHARGING;
		BatteryInput input = new BatteryInput(20, false, 80, null, 10, true, true, false, null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.IDLE, result.newState());

	}

	@Test
	void shouldStopDischargingWhenLoadIs70() {
		BatteryState currentState = BatteryState.DISCHARGING;
		BatteryInput input = new BatteryInput(25, false, 70, null, 10, true, true, false, null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.IDLE, result.newState());
	}

	@Test
	void shouldStartChargingWhenSocIs85AndSurplusIs10() {
		BatteryState currentState = BatteryState.IDLE;
		BatteryInput input = new BatteryInput(85, false, null, 10, 10, true, true, false, null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.CHARGING, result.newState());

	}

	@Test
	void shouldStayIdleWhenSocIs86() {
		BatteryState currentState = BatteryState.IDLE;
		BatteryInput input = new BatteryInput(86, false, null, 10, 10, true, true, false, null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.IDLE, result.newState());

	}

		@Test
		void shouldStopChargingWhenSocIs90() {
			BatteryState currentState = BatteryState.CHARGING;
			BatteryInput input = new BatteryInput(90, false, null, 10, 10, true, true, false, null);
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.IDLE, result.newState());
		}
		
		@Test
		void shouldEnterFaultWhenFaultIsReportedFromIdle()
		{
			BatteryState currentState = BatteryState.IDLE;
			BatteryInput input = new BatteryInput(50, true, null, null, 10, true, true, false, FaultCause.REPORTED_FAULT);
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.FAULT, result.newState());
			
		}
		
		@Test
		void shouldEnterFaultWhenFaultIsReportedFromCharging() {
			BatteryState currentState = BatteryState.CHARGING;
			BatteryInput input = new BatteryInput(50, true, null, null, 10, true, true, false,
					FaultCause.REPORTED_FAULT);
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.FAULT, result.newState());

		}
		
		@Test
		void shouldEnterFaultWhenFaultIsReportedFromDischarging(){
			BatteryState currentState = BatteryState.DISCHARGING;
			BatteryInput input = new BatteryInput(50, true, null, null, 10, true, true, false,
					FaultCause.REPORTED_FAULT);
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.FAULT, result.newState());

		}
		
		@Test
		void shouldStayIdleWhenGridLoadIsNull() {
			BatteryState currentState= BatteryState.IDLE;
			BatteryInput input = new BatteryInput(25, false, null, null, 10, true, true, false, null);
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.IDLE,result.newState());
		}
}
