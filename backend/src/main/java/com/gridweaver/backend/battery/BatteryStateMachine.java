package com.gridweaver.backend.battery;

public class BatteryStateMachine {
	
public TransitionResult evaluate(BatteryState currentState, BatteryInput input) {
	
	if (input.fault()) {

		return new TransitionResult(BatteryState.FAULT,"Fault reported",null);
	}
	if(currentState==BatteryState.IDLE )
	{
		if (input.soc() <= 85 && input.surplusPct()!=null &&input.surplusPct()>=10) {
           
		return new TransitionResult(BatteryState.CHARGING,"Sufficient battery SOC and surplus power available",null);
		}
		if(input.soc()>=25 && input.gridLoadPct()!=null && input.gridLoadPct()>=80) 
		{
			return new TransitionResult(BatteryState.DISCHARGING,"High grid load and sufficient battery SOC",null);
		}
	}
	if(currentState==BatteryState.DISCHARGING)
	{
		if(input.soc()<=20|| (input.gridLoadPct() != null && input.gridLoadPct() <= 70))
		{
			return new TransitionResult(BatteryState.IDLE,"Discharge stop condition reached",null);
		}
	}
	if(currentState == BatteryState.CHARGING)
	{
		if(input.soc()>=90)
		{
			return new TransitionResult(BatteryState.IDLE,"Charging stopped at maximum SOC threshold",null);
		}
	}

return new TransitionResult(currentState, "No transition condition met", null);
}

}
