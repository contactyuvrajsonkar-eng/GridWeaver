# Day 13 – GridWeaver Backend Evidence Pack

## Purpose

This document contains evidence of the GridWeaver backend implementation and testing.

The evidence includes JUnit test results, TCP listener startup, simulator execution, connection testing, REST API responses, and Git commit history.

## 1. JUnit Test Results

### LineProcessorTest

- Tests run: 1
- Failures: 0
- Result: PASSED

**Screenshot:** 
![LineProcessorTest JUnit results.](images/lineprocessor-test.png)

### DeviceStateStoreTest

- Tests run: 6
- Failures: 0
- Result: PASSED

**Screenshot:** 
![DeviceStateStoreTest JUnit results.](images/devicestatestore-test.png)

### TelemetryValidatorTest

- Tests run: 19
- Failures: 0
- Result: PASSED

**Screenshot:** 
![TelemetryValidatorTest JUnit results.](images/telemetryvalidator-test.png)

### JUnit Summary

| Test Class | Passed | Failed |
|---|---:|---:|
| LineProcessorTest | 1 | 0 |
| DeviceStateStoreTest | 6 | 0 |
| TelemetryValidatorTest | 19 | 0 |
| **Total** | **26** | **0** |

## 2. TCP Listener Startup

The GridWeaver backend successfully started its TCP listener.

- Host: `127.0.0.1`
- Port: `9000`
- Status: Listening

**Screenshot:** 
![tcp-listener-startup result](images/tcp-listener-startup.png)

## 3. Simulator Run Evidence

The GridWeaver TCP simulator completed a 15-second run successfully.

| Metric | Result |
|---|---:|
| Status | COMPLETED |
| Devices | 3 |
| Successful connections | 3 |
| Frames submitted | 45 |
| Frames sent | 45 |
| Frames failed | 0 |
| Peak connections | 3 |
| Virtual workers created | 3 |

The simulator successfully wrote all 45 frames to TCP sockets.

**Important:** `framesSent` confirms successful client-side socket writes. It does not independently confirm backend parsing, acknowledgment, or durable storage.

**Evidence files:**
- `virtual-thread-baseline.json`
- Simulator console screenshot

## 4. 1,000-Connection Benchmark

The GridWeaver TCP simulator was tested with 1,000 devices and 1,000 requested connections using Java 21 virtual threads.

| Metric | Result |
|---|---:|
| Status | COMPLETED |
| Requested connections | 1,000 |
| Successful connections | 1,000 |
| Connection attempts | 1,161 |
| Connection failures | 161 |
| Peak connections | 1,000 |
| Virtual workers created | 1,000 |
| Frames submitted | 15,000 |
| Frames sent | 15,000 |
| Frames failed | 0 |
| Elapsed time | 16.22 seconds |

All 1,000 requested connections were established. The simulator reported 161 failed connection attempts before reaching that target.

All 15,000 frames were successfully written to client TCP sockets.

**Important:** Successful socket writes do not independently confirm backend processing or durable storage.

**Evidence file:** `virtual-thread-1000.json`

## 5. Postman – REST Snapshot Evidence

The `GET /api/snapshot` endpoint was tested using Postman.

The response successfully returned HTTP 200 and included:

- Actual node information and device IDs.
- Region information.
- Transfer information.
- `malformedJson` metric.
- `validationFailed` metric.

**Screenshot:** 
![postman-snapshot-metrics](images/postman-snapshot-metrics.png)

## 6. Git Commit History

The following are the five most recent commits from the `HARSH` branch.

```text
e3ce13e docs: add agreed RESET rule from team leader
8655b99 feat: add explicit RESET from FAULT with four guards
6c53b97 test: add BatteryStateMachine tests
e426a91 feat: add BatteryStateMachine with fault priority and thresholds
de90a52 docs: update snapshot example with new metrics fields
```

**Screenshot:**
![git-log-screenshot](images/git-log.png)
