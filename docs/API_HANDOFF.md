# Backend and frontend handoff - proposed v1.0

Owner: Yuvraj for simulator/fixtures and infrastructure; Harsh for backend API and
state decisions; Varun/Usha for the shared frontend. Harsh has accepted the
decision reply's points 1-9. REST/live payload shapes below remain integration
proposals; agreement does not imply implemented endpoints or completed integration.

## Telemetry transport

The machine-readable defaults are in `contracts/integration-profile.json`.
Local TCP destination: `127.0.0.1:9000`, configurable for another host or port.
Each message is one compact UTF-8 JSON object plus LF. Accept CRLF from Windows
clients. Maximum payload: 65,536 bytes excluding the delimiter. Preserve partial
reads and consume multiple frames from a single read. Reject malformed, oversized
or non-finite-number payloads; do not silently reinterpret types.

The current v1 wire profile has no application acknowledgement. A sender's
successful socket write is not proof of backend processing. Record server-side
counts separately. Retry an event with its original UUID, sequence and timestamp;
deduplicate IDs and prevent stale device sequences overwriting newer state.

Normal TCP streams use a stable configured device prefix with durable per-device
sequence-range reservation. Persist the high-water mark before emitting, skip
unused reserved values after restart, and retain identity/counter on reconnect.
Preserve the local state directory; full deletion/rollback requires a new identity
or backend resynchronization. Only one producer may own each device identity.
The isolated load-test mode uses a unique prefix per run and represents new
simulated devices. The agreed restart/control/audit decisions are in
`HARSH_OPEN_QUESTIONS_REPLY_2026-12-18.md`.

## REST and live update shapes

Proposed API base: `http://127.0.0.1:8080`. Coordinate any changes before coding
consumers. REST endpoint names are the listed integration proposal, not a claim
that Harsh has implemented them.

- `GET /api/health`: Harsh's current source route returning `{"status":"UP"}`,
  used by the read-only checker. A live response still needs verification.
- `GET /api/snapshot`: a consistent current state with a monotonically increasing
  `snapshotVersion`, `generatedAt`, `nodes`, `regions`, `transfers` and `metrics`.
- `GET /api/metrics`: backend ingestion/processing counters and current lag, with
  clear units and whether a value is a total, rate or duration.
- `GET /api/transitions?deviceId=...&regionId=...&after=...&limit=...`: paged audit
  records plus a cursor; absent filters mean all records within retention.
- `/ws/grid`: send an initial snapshot, then deltas with `schemaVersion`,
  `streamVersion`, `type`, `generatedAt` and `payload`. Types: `NODE_UPDATE`,
  `REGION_UPDATE`, `TRANSFER_UPDATE`, `METRICS`, `STATE_TRANSITION`.

Varun and Usha use one shared data client/store. On a version gap or reconnect,
fetch a consistent snapshot before resuming deltas. Do not queue unlimited
updates to a slow browser; batch/coalesce current-state rendering, while keeping
every transition in the durable audit stream.

## Payload field definitions

| Object | Required fields in the proposal |
| --- | --- |
| Node | deviceId, regionId, deviceType, latitude, longitude, connectionStatus, lastSequence, lastObservedAt; latest type-specific telemetry; batteryState only for BATTERY |
| Region | regionId, generationKw, demandKw, batteryPowerKw, ratedImportCapacityKw, netImportKw, gridLoadPct, metricStatus |
| Transfer | transferId, fromRegionId, toRegionId, powerKw, observedAt; powerKw is nonnegative, direction is given by region IDs |
| Transition | transitionId, triggeringEventId, deviceId, regionId, previousState, newState, reason, processedAt |
| Battery state | CHARGING, DISCHARGING, IDLE or FAULT; connection status is separate |
| Metric status | OK, NO_DATA, STALE_INPUT or NO_CAPACITY; unavailable derived values are null with a status, never NaN/Infinity |

Identifiers are case-sensitive; the fixtures use `zone-a`/`zone-b`. Coordinates,
rated capacities, battery kWh/SOC/rate limits and inter-zone line limits belong to
node/region configuration, not to every telemetry message. All times are UTC;
power is kW and energy is kWh.

## Agreed regional percentage

Keep `grid_load` out of device telemetry. Define a backend regional **pre-storage
load stress** using configured import capacity:

```text
gridLoadPct = 100 * max(0, demandKw - generationKw) / ratedImportCapacityKw
netImportKw = demandKw - generationKw - batteryPowerKw
```

The first signal is before battery dispatch so the controller does not
immediately undo its own action as discharge reduces actual net import. Values
may exceed 100%. When capacity is zero, publish `gridLoadPct: null` with
`metricStatus: NO_CAPACITY`; handle stale measurements explicitly. Fault/SOC
guards, line capacity, hysteresis and minimum state residence time still apply.
This is the agreed simulation guard definition. Its backend implementation and
tests remain Harsh's responsibility; agreement does not establish correctness.

## Review checklist

- [x] Harsh confirms the core telemetry fields/framing and configurable local port 9000 (15-16 December messages).
- [x] Harsh accepted restart/retry, invalid-frame and deduplication decisions (points 1-9).
- [x] Harsh accepted regional percentage/threshold semantics and audit-retention defaults.
- [x] Telemetry maximum payload is 65,536 bytes, excluding delimiters.
- [ ] Harsh confirms the snapshot/live fields and endpoint pagination details.
- [ ] Varun/Usha confirm one shared WebSocket client and recovery/version behaviour.
- [ ] Team confirms remaining connection-timeout and live-client recovery settings.
- [ ] Real backend and UI are available; verify the first path with their owners.
- [ ] Compare simulator writes with backend accepted/processed/error counts and
  inspect visible storm/state/transfer updates and complete audit history.

Reference-receiver and Kafka CLI tests verify tooling/infrastructure independently.
They do not replace the missing backend/state-machine/browser integration.
