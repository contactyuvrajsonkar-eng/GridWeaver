# Battery RESET integration tests

Proposed request: POST /api/batteries/{deviceId}/reset

| Case | Starting condition | Action | Expected result | Status |
| --- | --- | --- | --- | --- |
| Rejected RESET | Battery is in FAULT and the latest telemetry still reports fault=true. | Send an explicit RESET for that device. | Battery stays in FAULT. The response explains the rejection. No FAULT → IDLE transition is recorded. | Pending |
| Successful RESET | Same battery is still in FAULT. Its latest telemetry is fresh and consistent, fault=false, and currentFaultCause is null. | Confirm the healthy reading alone leaves the battery in FAULT, then send an explicit RESET. | Battery enters IDLE, requested power is 0.0 kW, and exactly one FAULT → IDLE transition is recorded. | Pending |

## Battery state-machine unit test result

On 28 December 2026, Yuvraj ran `BatteryStateMachineTest` locally against Harsh's backend commit `7214abf` using Java 21.

- **Maven result:** BUILD SUCCESS
- **Tests:** 23 passed, 0 failures, 0 errors, 0 skipped
- **Evidence:** [Maven test report](../output/integration/battery-state-machine-7214abf.txt)

This run verified the battery state rules at the unit-test level. The successful and rejected RESET API cases remain **Pending** until each request is sent to the running endpoint and its response, battery state and audit history are checked.