# State Machine Spike Test

## Test Results

### Successfully Tested

| Test case | Expected result | Actual result | Status |
|---|---|---|---|
| Initial state | IDLE | IDLE | Passed |
| START_CHARGE | CHARGING | CHARGING | Passed |
| STOP from CHARGING | IDLE | IDLE | Passed |
| START_DISCHARGE with SOC 18 | IDLE (blocked by guard) | IDLE | Passed |
| START_DISCHARGE with SOC 25 | DISCHARGING | DISCHARGING | Passed |
| FAULT_DETECTED from DISCHARGING | FAULT | FAULT | Passed |

### Pending

- Test FAULT_DETECTED from IDLE.
- Test FAULT_DETECTED from CHARGING.
- Confirm RESET recovery destination and conditions with the team leader before implementation.

### Result

The Spring Boot application successfully starts the battery state machine. Charging, discharging, STOP, SOC guard, and fault detection from DISCHARGING have been verified.