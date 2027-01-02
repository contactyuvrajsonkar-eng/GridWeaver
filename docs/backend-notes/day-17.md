# Day 17 – Snapshot Node Information Enhancement

## 1. Today's Objective

Today's task was to complete the pending Week 1 requirement for device information in the GridWeaver backend.

The main objective was to include the latest telemetry information of each device in the `/api/snapshot` response.

## 2. What We Implemented

### A. Updated NodeView

Updated `NodeView.java` to include additional information about each device.

New fields added:

- `lastSequence` – Stores the last accepted telemetry sequence number.
- `lastObservedAt` – Stores when the latest telemetry event was observed.
- `generationKw` – Latest power generation reading.
- `demandKw` – Latest power demand reading.
- `batterySocPct` – Latest battery charge percentage.
- `batteryPowerKw` – Latest battery power reading.
- `fault` – Fault information from the latest telemetry event.

Existing fields such as device ID, device type, region ID, coordinates, connection status and battery state were retained.

The existing `@JsonInclude(JsonInclude.Include.NON_NULL)` annotation ensures that fields with null values are omitted from the JSON response.

### B. Updated SnapshotService

Updated the node mapping inside `SnapshotService.java`.

Previously, the snapshot contained basic device information only.

Now, it retrieves:

- Device information from the latest telemetry event.
- Last accepted sequence from `DeviceState`.
- Latest observation time and readings from `TelemetryEvent`.

This allows the snapshot API to provide more complete device information.

### C. Updated LineProcessor

Updated the `NodeView` constructor inside `LineProcessor.java`.

This ensures that live `NODE_UPDATE` WebSocket messages also contain the newly added fields.

Both the initial snapshot and live device updates now use the same node information structure.

## 3. Testing and Verification

### A. Maven Test

Ran Maven tests after updating the code.

**Result: BUILD SUCCESS**

### B. Snapshot API Testing

Initially, the snapshot API returned empty node and region arrays because no telemetry data had been processed.

To test with actual data, we ran the existing telemetry replay script:

`python scripts/replay-telemetry.py`

The script successfully sent 20 telemetry events to the backend.

After replaying the events, we tested:

`GET http://localhost:8080/api/snapshot`

The API returned:

- 3 devices.
- Snapshot version 20.
- Latest sequence numbers.
- Latest observation timestamps.
- Available generation and demand readings.
- Battery SOC and battery power readings.
- Fault information.
- Regional metrics.

**Result: Snapshot response successfully verified with replayed telemetry.**

## 4. Important Concept Learned

### Difference Between Fault and Battery State

During testing, one battery device returned:

- `fault: false`
- `batteryState: "FAULT"`

These values are not necessarily contradictory.

`fault` represents the fault value reported by the latest telemetry event.

`batteryState` represents the current state maintained by the battery state machine.

Therefore, the two fields can have different values.

## 5. Pending Work – Device Coordinates

Yuvraj clarified the coordinate requirement:

- Latitude and longitude must be loaded from backend configuration.
- Configuration must be keyed by `deviceId`.
- Configured coordinates must appear in `/api/snapshot`.
- Unconfigured devices must return null coordinates.
- One fixed demo device ID and its coordinates must be shared with Varun for frontend marker verification.

A message has been sent to Yuvraj requesting the fixed demo device ID, latitude and longitude.

**Status:** Waiting for Yuvraj's response. Coordinate configuration and implementation are not completed yet.

## 6. Files Modified

1. `NodeView.java`
2. `SnapshotService.java`
3. `LineProcessor.java`

## 7. Today's Outcome

Successfully enhanced the snapshot node information and made the live `NODE_UPDATE` message consistent with the updated structure.

The changes passed Maven tests and were verified using replayed telemetry data.

The remaining task is to implement device-coordinate configuration after receiving the agreed demo device details from Yuvraj.