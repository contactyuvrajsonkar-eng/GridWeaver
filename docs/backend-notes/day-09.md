## What is a snapshot and why does it have a version?
A snapshot is a saved picture of the current system state at a particular moment.
Because the system state has changed, and GridWeaver has created a newer snapshot.

The version helps us identify:
1. Which snapshot is older.
2. Which snapshot is newer.
3. Whether the system state has been updated.
4. Whether someone is looking at outdated information.

## Why a DTO instead of returning TelemetryEvent?
A DTO exposes only the data the frontend needs, while TelemetryEvent represents the complete internal telemetry data

## Why is the snapshot fixed today?
The snapshot is fixed today because we are using dummy data to test the API before connecting it to real-time backend data.


