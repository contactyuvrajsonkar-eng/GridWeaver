package com.gridweaver.backend.battery;

import static org.junit.jupiter.api.Assertions.*;


import org.junit.jupiter.api.Test;

class BatteryStateMachineTest {

	BatteryStateMachine machine = new BatteryStateMachine();
	@Test
	void shouldStayIdleWhenSocIsBelowDischargeThreshold() {
		BatteryState currentState = BatteryState.IDLE;
		BatteryInput input = new BatteryInput(24.0, false, 85, null, 10, true, true, false, null,null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.IDLE, result.newState());
	}

	@Test
	void shouldDischargeWhenSocIs25AndLoadIs80() {
		BatteryState currentState = BatteryState.DISCHARGING;
		BatteryInput input = new BatteryInput(25.0, false, 80, null, 10, true, true, false, null,null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.DISCHARGING, result.newState());
	}

	@Test
	void shouldStayIdleWhenLoadIs79() {
		BatteryState currentState = BatteryState.IDLE;
		BatteryInput input = new BatteryInput(25.0, false, 79, null, 10, true, true, false, null,null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.IDLE, result.newState());
	}

	@Test
	void shouldStayDischargingWhenSocIs21() {
		BatteryState currentState = BatteryState.DISCHARGING;
		BatteryInput input = new BatteryInput(21.0, false, 80, null, 10, true, true, false, null,null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.DISCHARGING, result.newState());
	}

	@Test
	void shouldStopDischargingWhenSocIs20() {
		BatteryState currentState = BatteryState.DISCHARGING;
		BatteryInput input = new BatteryInput(20.0, false, 80, null, 10, true, true, false, null,null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.IDLE, result.newState());

	}

	@Test
	void shouldStopDischargingWhenLoadIs70() {
		BatteryState currentState = BatteryState.DISCHARGING;
		BatteryInput input = new BatteryInput(25.0, false, 70, null, 10, true, true, false, null,null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.IDLE, result.newState());
	}

	@Test
	void shouldStartChargingWhenSocIs85AndSurplusIs10() {
		BatteryState currentState = BatteryState.IDLE;
		BatteryInput input = new BatteryInput(85.0, false, null, 10, 10, true, true, false, null,null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.CHARGING, result.newState());

	}

	@Test
	void shouldStayIdleWhenSocIs86() {
		BatteryState currentState = BatteryState.IDLE;
		BatteryInput input = new BatteryInput(86.0, false, null, 10, 10, true, true, false, null,null);
		TransitionResult result = machine.evaluate(currentState, input);
		assertEquals(BatteryState.IDLE, result.newState());

	}

		@Test
		void shouldStopChargingWhenSocIs90() {
			BatteryState currentState = BatteryState.CHARGING;
			BatteryInput input = new BatteryInput(90.0, false, null, 10, 10, true, true, false, null,null);
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.IDLE, result.newState());
		}
		
		@Test
		void shouldEnterFaultWhenFaultIsReportedFromIdle()
		{
			BatteryState currentState = BatteryState.IDLE;
			BatteryInput input = new BatteryInput(50.0, true, null, null, 10, true, true, false, FaultCause.REPORTED_FAULT,null);
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.FAULT, result.newState());
			
		}
		
		@Test
		void shouldEnterFaultWhenFaultIsReportedFromCharging() {
			BatteryState currentState = BatteryState.CHARGING;
			BatteryInput input = new BatteryInput(50.0, true, null, null, 10, true, true, false,
					FaultCause.REPORTED_FAULT,null);
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.FAULT, result.newState());

		}
		
		@Test
		void shouldEnterFaultWhenFaultIsReportedFromDischarging(){
			BatteryState currentState = BatteryState.DISCHARGING;
			BatteryInput input = new BatteryInput(50.0, true, null, null, 10, true, true, false,
					FaultCause.REPORTED_FAULT,null);
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.FAULT, result.newState());

		}
		
		@Test
		void shouldStayIdleWhenGridLoadIsNull() {
			BatteryState currentState= BatteryState.IDLE;
			BatteryInput input = new BatteryInput(25.0, false, null, null, 10, true, true, false, null,null);
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.IDLE,result.newState());
		}
		@Test
		void shouldStayInFaultWhenHealthyReadingArrivesWithoutReset() {
		 BatteryState currentState = BatteryState.FAULT;	
         BatteryInput input=new BatteryInput(50.0,false,null,null,10,true,true,false,null,null);
         TransitionResult result = machine.evaluate(currentState, input);
         assertEquals(BatteryState.FAULT, result.newState());
         assertFalse(result.reason().isBlank());
		}
		
		@Test
		void shouldResetFaultToIdleWhenAllFourGuardsPass() {
			BatteryInput input = new BatteryInput(50.0, false, null, null, 10, true, true, true, null,null);
			BatteryState currentState = BatteryState.FAULT;
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.IDLE, result.newState());
			assertEquals(0.0, result.requestedPowerKw());
		}
		@Test
		void shouldStayInFaultWhenResetTelemetryIsStale() {
			BatteryInput input = new BatteryInput(50.0, false, null, null, 10, false, true, true, null,null);
			BatteryState currentState = BatteryState.FAULT;
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.FAULT, result.newState());
			assertTrue(result.reason().contains("stale"));
		}
		@Test
		void shouldStayInFaultWhenResetTelemetryIsInconsistent() {
			BatteryInput input = new BatteryInput(50.0, false, null, null, 10, true, false, true, null,null);
			BatteryState currentState = BatteryState.FAULT;
			TransitionResult result = machine.evaluate(currentState, input);

			assertEquals(BatteryState.FAULT, result.newState());
			assertTrue(result.reason().contains("inconsistent"));
		}
		@Test
		void shouldStayInFaultWhenFaultIsStillActiveDuringReset() {
			BatteryInput input = new BatteryInput(50.0, true, null, null, 10, true, true, true, null,null);
			BatteryState currentState = BatteryState.FAULT;
			TransitionResult result = machine.evaluate(currentState, input);

			assertEquals(BatteryState.FAULT, result.newState());
			assertTrue(result.reason().contains("fault is still active"));
		}
		@Test
		void shouldStayInFaultWhenFaultCauseIsNotCleared() {
			BatteryInput input = new BatteryInput(50.0, false, null, null, 10, true, true, true, FaultCause.REPORTED_FAULT,null);
			TransitionResult result = machine.evaluate(BatteryState.FAULT, input);
			assertEquals(BatteryState.FAULT, result.newState());
			assertTrue(result.reason().contains("fault cause is not cleared"));
		}
		@Test
		void shouldIgnoreResetWhenBatteryIsIdle() {
			BatteryInput input = new BatteryInput(50.0, false, null, null, 10, true, true, true, null,null);
			TransitionResult result = machine.evaluate(BatteryState.IDLE, input);
			assertEquals(BatteryState.IDLE, result.newState());
		}
		@Test
		void shouldIgnoreResetWhenBatteryIsCharging() {
			BatteryInput input = new BatteryInput(50.0, false, null, null, 10, true, true, true, null,null);
			TransitionResult result = machine.evaluate(BatteryState.CHARGING, input);
			assertEquals(BatteryState.CHARGING, result.newState());
		}
		@Test
		void shouldIgnoreResetWhenBatteryIsDischarging() {
			BatteryInput input = new BatteryInput(50.0, false, null, null, 10, true, true, true, null,null);
			TransitionResult result = machine.evaluate(BatteryState.DISCHARGING, input);
			assertEquals(BatteryState.DISCHARGING, result.newState());
		}
		@Test
		void shouldResetToIdleAfterFaultAtFullSoc() {
			BatteryInput faultInput = new BatteryInput(100.0, true, null, null, 10, true, true, false, FaultCause.REPORTED_FAULT,null);
			TransitionResult faultResult = machine.evaluate(BatteryState.CHARGING, faultInput);
			assertEquals(BatteryState.FAULT, faultResult.newState());
			BatteryInput resetInput = new BatteryInput(100.0, false, null, null, 10, true, true, true, null,null);
			TransitionResult resetResult = machine.evaluate(BatteryState.FAULT, resetInput);
			assertEquals(BatteryState.IDLE, resetResult.newState());
		}

		@Test
		void shouldRefuseChargingBeforeMinimumStateDuration() {
			BatteryInput input = new BatteryInput(85.0, false, null, 10, 4, true, true, false, null,null);
			BatteryState currentState = BatteryState.IDLE;
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.IDLE, result.newState());
		}

		@Test
		void shouldAllowChargingAtMinimumStateDuration() {
			BatteryInput input = new BatteryInput(85.0, false, null, 10, 5, true, true, false, null,null);
			BatteryState currentState = BatteryState.IDLE;
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.CHARGING, result.newState());
		}

		@Test
		void shouldAllowFaultImmediatelyAtZeroSeconds() {
			BatteryInput input = new BatteryInput(85.0, true, null, 10, 0, true, true, false, null,null);
			BatteryState currentState = BatteryState.IDLE;
			TransitionResult result = machine.evaluate(currentState, input);
			assertEquals(BatteryState.FAULT, result.newState());
		}
		@Test
		void shouldEnterFaultWhenSocIsFullAndBatteryIsStillCharging() {

		    BatteryInput input = new BatteryInput(
		            100.0, false, null, null, 10,
		            true, true, false, FaultCause.INCONSISTENT_TELEMETRY,-5.0
		    );

		    TransitionResult result = machine.evaluate(BatteryState.CHARGING, input);

		    assertEquals(BatteryState.FAULT, result.newState());
		    assertEquals(0.0, result.requestedPowerKw());
		    assertTrue(result.reason().contains("INCONSISTENT_TELEMETRY"));
		}
		@Test
		void shouldRejectResetWhenBatteryTelemetryIsStillInconsistent() {

		    BatteryInput input = new BatteryInput(
		            100.0, false, null, null, 10,
		            true, false, true,
		            FaultCause.INCONSISTENT_TELEMETRY, -5.0
		    );

		    TransitionResult result = machine.evaluate(BatteryState.FAULT, input);

		    assertEquals(BatteryState.FAULT, result.newState());
		    assertTrue(result.reason().contains("inconsistent"));
		}
		@Test
		void shouldRejectResetWhenBatteryIsStillChargingAtFullSoc() {

		    BatteryInput input = new BatteryInput(
		            100.0, false, null, null, 10,
		            true, true, true,
		            null, -5.0
		    );

		    TransitionResult result = machine.evaluate(BatteryState.FAULT, input);

		    assertEquals(BatteryState.FAULT, result.newState());
		    assertTrue(result.reason().contains("inconsistent"));
		}
		@Test
		void shouldResetAfterInconsistentTelemetryBecomesConsistent() {

		    BatteryInput input = new BatteryInput(
		            100.0,
		            false,
		            null,
		            null,
		            10,
		            true,
		            true,
		            true,
		            null,
		            0.0
		    );

		    BatteryState currentState = BatteryState.FAULT;

		    TransitionResult result = machine.evaluate(currentState, input);

		    assertEquals(BatteryState.IDLE, result.newState());
		    assertEquals(0.0, result.requestedPowerKw());
		    assertTrue(result.reason().contains("RESET accepted"));
		}
}
