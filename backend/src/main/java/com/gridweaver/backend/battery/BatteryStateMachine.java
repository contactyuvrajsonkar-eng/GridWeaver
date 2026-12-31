package com.gridweaver.backend.battery;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
@Component
public class BatteryStateMachine {
	private final double chargingStartSoc;
	private final double chargingStopSoc;
	private final double dischargingStartSoc;
	private final double dischargingStopSoc;

	private final double chargingSurplusEnter;
	private final double chargingSurplusLeave;
	private final double gridLoadEnter;
	private final double gridLoadLeave;	
	private final long minimumStateDurationSeconds;
	
	public BatteryStateMachine() {
	    this(85, 90, 25, 20, 10, 5, 80, 70,5);
	}
	
	@Autowired
	public BatteryStateMachine(@Value("${gridweaver.battery.charging-start-soc:85}") double chargingStartSoc,
			@Value("${gridweaver.battery.charging-stop-soc:90}") double chargingStopSoc,
			@Value("${gridweaver.battery.discharging-start-soc:25}") double dischargingStartSoc,
			@Value("${gridweaver.battery.discharging-stop-soc:20}") double dischargingStopSoc,
			@Value("${gridweaver.battery.charging-surplus-enter:10}") double chargingSurplusEnter,
			@Value("${gridweaver.battery.charging-surplus-leave:5}") double chargingSurplusLeave,
			@Value("${gridweaver.battery.grid-load-enter:80}") double gridLoadEnter,
			@Value("${gridweaver.battery.grid-load-leave:70}") double gridLoadLeave,
			@Value("${gridweaver.battery.minimum-state-duration-seconds:5}") long minimumStateDurationSeconds)
	{
		this.chargingStartSoc = chargingStartSoc;
		this.chargingStopSoc = chargingStopSoc;
		this.dischargingStartSoc = dischargingStartSoc;
		this.dischargingStopSoc = dischargingStopSoc;

		this.chargingSurplusEnter = chargingSurplusEnter;
		this.chargingSurplusLeave = chargingSurplusLeave;
		this.gridLoadEnter = gridLoadEnter;
		this.gridLoadLeave = gridLoadLeave;
		this.minimumStateDurationSeconds = minimumStateDurationSeconds;

	}
	
public TransitionResult evaluate(BatteryState currentState, BatteryInput input) {
	
	if(currentState==BatteryState.FAULT)
    {
     if(input.resetRequested())	
     {
    	 if(input.telemetryFresh()==false)
    	 {
    		 return new TransitionResult(BatteryState.FAULT,"RESET rejected: telemetry is stale",null);
    	 }
    	 if(input.telemetryConsistent()==false)
    	 {
    		 return new TransitionResult(BatteryState.FAULT,"RESET rejected: telemetry is inconsistent",null);
    	 }
    	 if (input.soc() != null
    		        && input.soc() >= 100.0
    		        && input.batteryPowerKw() != null
    		        && input.batteryPowerKw() < 0) {

    		    return new TransitionResult(
    		        BatteryState.FAULT,
    		        "RESET rejected: inconsistent battery telemetry",
    		        null
    		    );
    		}
    	 if(input.fault()==true)
    	 {
    		 return new TransitionResult(BatteryState.FAULT,"RESET rejected: fault is still active",null);
    	 }
    	 if(input.currentFaultCause() != null)
    	 {
    		 return new TransitionResult(BatteryState.FAULT,"RESET rejected: fault cause is not cleared",null);
    	 }
    	 return new TransitionResult(BatteryState.IDLE,"RESET accepted: all safety checks passed",0.0);
    	
     }
    }
	if (input.soc() != null
	        && input.soc() >= 100.0
	        && input.batteryPowerKw() != null
	        && input.batteryPowerKw() < 0) {

	    return new TransitionResult(
	            BatteryState.FAULT,
	            "INCONSISTENT_TELEMETRY: Battery charging at full SOC",
	            0.0
	    );
	}
	if (input.fault()) {

		return new TransitionResult(BatteryState.FAULT,"Fault reported",null);
	}
	if(currentState==BatteryState.IDLE )
	{
		if (input.soc() <= chargingStartSoc && input.surplusPct()!=null &&input.surplusPct()>=chargingSurplusEnter && input.secondsInState() >= minimumStateDurationSeconds) {
           
		return new TransitionResult(BatteryState.CHARGING,"Sufficient battery SOC and surplus power available",null);
		}
		if(input.soc()>=dischargingStartSoc && input.gridLoadPct()!=null && input.gridLoadPct()>=gridLoadEnter &&input.secondsInState() >= minimumStateDurationSeconds) 
		{
			return new TransitionResult(BatteryState.DISCHARGING,"High grid load and sufficient battery SOC",null);
		}
	}
	if(currentState==BatteryState.DISCHARGING)
	{
		if(input.soc()<=dischargingStopSoc|| (input.gridLoadPct() != null && input.gridLoadPct() <= gridLoadLeave  && input.secondsInState() >= minimumStateDurationSeconds))
		{
			return new TransitionResult(BatteryState.IDLE,"Discharge stop condition reached",null);
		}
	}
	if(currentState == BatteryState.CHARGING)
	{
		if(input.soc()>=chargingStopSoc||(input.surplusPct()!=null &&input.surplusPct()<=chargingSurplusLeave))
		{
			return new TransitionResult(BatteryState.IDLE,"Charging stopped: SOC limit reached or regional surplus too low",null);
		}
	}
	
    
return new TransitionResult(currentState, "No transition condition met", null);
}

}
