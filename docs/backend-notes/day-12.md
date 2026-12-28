# Day 12 – GridWeaver Backend Progress

## Overview

Today, I worked on improving the GridWeaver backend telemetry ingestion and monitoring functionality. The focus was on storing device data, tracking ingestion results, and exposing the system status through the REST API.


## 1. Device State Storage

Implemented `DeviceStateStore` to maintain the latest accepted telemetry event for each device.

- Uses `ConcurrentHashMap` to store device information safely when multiple threads are processing events.
- Uses `deviceId` to identify each device.
- Uses sequence numbers to accept newer events and prevent older or duplicate events from overwriting the stored device state.

## 2. Ingestion Metrics

Implemented `IngestionMetrics` to track the results of telemetry processing.

The metrics include:

- `parsed` – number of successfully processed events.
- `rejected` – total number of rejected events.
- `malformedJson` – events rejected because the JSON format is invalid.
- `validationFailed` – events rejected because they fail validation.
- `oversized` – events exceeding the maximum allowed line size.
- `invalidUtf8` – events containing invalid UTF-8 data.
- `stale` – events rejected because they contain older data.

These counters help identify how telemetry events are processed and why some events are rejected.

**Correction:** These metrics are counters exposed by the backend. We should not describe them as a live monitoring dashboard or claim continuous live updates without evidence.

## 3. REST API – System Snapshot

The backend exposes a REST API endpoint:

`GET /api/snapshot`

This endpoint provides a snapshot of the current system information, including:

- Node information
- Region information
- Transfer information
- Ingestion metrics

The endpoint was tested using Postman and returned a successful HTTP 200 response.

The API allows us to inspect the backend's current data without directly accessing its internal Java classes.

## 4. Simulator Testing

Tested the GridWeaver backend using the telemetry simulator.

The simulator completed successfully with the following results:

- Status: `COMPLETED`
- Events sent: `45`
- Events parsed: `45`
- Events rejected: `0`
- Oversized events: `0`

This confirms that all 45 events in this simulator run were successfully parsed by the backend, with no rejected or oversized events.

## 5. Testing and Verification

The backend functionality was verified through:

- JUnit tests to check the application logic.
- TCP listener startup confirmation through the console.
- Simulator testing to verify telemetry ingestion.
- Postman testing to verify the REST snapshot API.

These checks help verify that the backend components work together as expected.

## 6. Summary

During Day 12, I worked on telemetry storage, ingestion metrics, and REST API verification in the GridWeaver backend.

The simulator successfully processed 45 events, and the REST snapshot endpoint was verified using Postman.

The backend exposes ingestion counters for tracking processing results. These counters should not be described as a live monitoring dashboard.