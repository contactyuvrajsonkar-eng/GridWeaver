# Battery RESET integration tests

Proposed request: POST /api/batteries/{deviceId}/reset

| Case | Starting condition | Action | Expected result | Status |
| --- | --- | --- | --- | --- |
| Rejected RESET | Battery is in FAULT and the latest telemetry still reports fault=true. | Send an explicit RESET for that device. | Battery stays in FAULT. The response explains the rejection. No FAULT → IDLE transition is recorded. | Pending |
| Successful RESET | Same battery is still in FAULT. Its latest telemetry is fresh and consistent, fault=false, and currentFaultCause is null. | Confirm the healthy reading alone leaves the battery in FAULT, then send an explicit RESET. | Battery enters IDLE, requested power is 0.0 kW, and exactly one FAULT → IDLE transition is recorded. | Pending |