# Battery Reset and Snapshot Notes

## 1. Battery Reset API

**Endpoint:** `POST /api/batteries/{deviceId}/reset`

The reset endpoint allows a battery in FAULT state to return to IDLE when all safety checks pass.

### HTTP Responses

- `200 OK` – Reset accepted.
- `400 BAD REQUEST` – Device is not a battery.
- `404 NOT FOUND` – Battery does not exist.
- `409 CONFLICT` – Battery is not in FAULT state or a reset safety check fails.

### Response Body

The endpoint returns a `TransitionResult` containing:

- `newState`
- `reason`
- `requestedPowerKw`

## 2. Reset Safety Checks

The BatteryStateMachine evaluates reset requests in the following order:

1. Telemetry must be fresh.
2. Telemetry must be consistent with the accepted device state.
3. The fault flag must be false.
4. The current fault cause must be cleared (`null`).

If all checks pass:
- Battery state changes from `FAULT` to `IDLE`.
- Requested power is set to `0.0`.

If any check fails:
- Battery remains in `FAULT`.
- The endpoint returns `409 CONFLICT`.
- The response contains the rejection reason.

### Atomic Reset

The reset checks and state update are performed inside one `ConcurrentHashMap.compute()` operation for the device.

This prevents another update to the same device entry from occurring between the reset checks and the reset state update.

## 3. Snapshot Version

The `/api/snapshot` endpoint includes a `snapshotVersion` field.

- The version starts at `0`.
- It increments whenever a new device event is accepted.
- It does not increment for duplicate or older sequence numbers.
- The version is maintained using `AtomicLong` in `DeviceStateStore`.
- `SnapshotController` reads the current version from the store.

This helps clients identify whether accepted telemetry updates have changed the device snapshot.

## 4. Telemetry Freshness Configuration

The battery telemetry freshness threshold is configured in `application.properties`.

```properties
gridweaver.battery.freshness-seconds=5