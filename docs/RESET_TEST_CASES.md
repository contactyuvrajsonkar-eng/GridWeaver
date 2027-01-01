# Battery RESET integration tests

On 30 December 2026, Yuvraj tested `POST /api/batteries/reset-test-9607-9573/reset` on backend commit `7ead6f6`.

| Case | Telemetry before RESET | Observed HTTP result | API check |
| --- | --- | --- | --- |
| Rejected RESET | Fresh sequence `2` with `fault=true`. | HTTP 409 with `newState: FAULT` and reason `RESET rejected: fault is still active`. | **PASS** |
| Successful RESET | Fresh sequence `3` with `fault=false`. The snapshot still showed `FAULT` immediately before RESET. | HTTP 200 with `newState: IDLE` and `requestedPowerKw: 0.0`. The next snapshot confirmed `IDLE` for the same battery. | **PASS** |

On 31 December, backend `3cefff8` also rejected a RESET with HTTP 409 while a
full battery reported charging at −5 kW. Fresh telemetry at 100% SOC and 0 kW
left it in `FAULT` until an explicit RESET returned HTTP 200, `IDLE` and a
0.0 kW setpoint. Usha's browser displayed the corresponding recovery.
[Live test evidence](../output/integration/usha-16e0b7a-harsh-3cefff8-browser.json) ·
[MockMvc test result](../output/integration/battery-reset-mockmvc-3cefff8.txt)

## Audit history — Pending

The proposed `GET /api/transitions?deviceId=...` returned HTTP 404 on
`3cefff8`. Usha's Recent Logs rows are created in the browser by comparing
polled snapshots. A backend transition record is still needed for both counts.

- [ ] Verify that the rejected RESET recorded zero `FAULT → IDLE` transitions for this device.
- [ ] Verify that the successful RESET recorded exactly one `FAULT → IDLE` transition for this device.

## Battery state-machine unit test results

On 28 December 2026, Yuvraj ran `BatteryStateMachineTest` locally against Harsh's backend commit `7214abf` using Java 21.

- **Maven result:** BUILD SUCCESS
- **Tests:** 23 passed, 0 failures, 0 errors, 0 skipped
- **Evidence:** [Maven test report](../output/integration/battery-state-machine-7214abf.txt)

On backend commit `3cefff8`, all 30 tests in `BatteryStateMachineTest` passed
with 0 failures, 0 errors and 0 skipped. Maven reported `BUILD SUCCESS`.
[Maven test report for 3cefff8](../output/integration/battery-state-machine-3cefff8.txt)
