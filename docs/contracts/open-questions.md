# GridWeaver: Open Contract Questions (Backend)

Author:  Harsh (Java backend)

Date: 16 December 2026

Contract version under discussion: telemetry v1.0

This file lists items that are **not yet agreed**. Where I have made an assumption, it is marked as an assumption and not as an agreed rule.

## Already agreed (from Yuvraj's review, 18 Dec)

- `deviceType` is exactly `SOLAR`, `BATTERY` or `CONSUMER`.
- TCP framing is UTF-8 JSON Lines: one JSON object per line ending in `\n`. The receiver also accepts `\r\n`.
- `fault` is a required boolean on every event.
- `sequence` is a positive integer per device, starting at 1, with gaps allowed. The first event a receiver sees need not be 1.
- `batteryPowerKw` is required for BATTERY. Positive means discharge, negative means charging, zero means no transfer.
- Measurement fields of other device types are omitted, not sent as null.
- `grid_load` is not part of device telemetry.

## 1. Sequence after restart and reconnect

Use **option (a)** for normal device streams: stable `deviceId`, with the
simulator persisting a per-device sequence high-water mark locally. A new device
starts at 1; restarting an existing device must continue above its previous
reserved range. Reconnecting during a run keeps the same identity and counter.

The simulator reserves and durably saves a sequence range **before sending**.
After a crash, it skips unused reserved numbers. Gaps are allowed; reusing an
already emitted sequence is not. Retries within a run retain the original
`eventId`, `sequence` and `observedAt`.

Your stale rule can stay: a valid event with `sequence <= lastAcceptedSequence`
must not overwrite newer state. Keep duplicate/stale metrics separate. Only one
producer may own a device identity. The producer's state directory must be kept;
deleting or restoring old state requires a new identity or explicit backend
resynchronization, never an automatic reset to 1 for an existing identity.

Isolated load tests use a new device prefix per run; those represent newly
created simulated devices and are separate from ordinary device restarts.

## 2. Regional load percentage

Do not add `grid_load` to device telemetry. Use a derived regional pre-storage
stress metric:

```text
netDemandBeforeBatteryKw = demandKw - generationKw
gridLoadPct = 100 * max(0, netDemandBeforeBatteryKw) / ratedImportCapacityKw
surplusPct = 100 * max(0, generationKw - demandKw) / ratedImportCapacityKw
netImportKw = demandKw - generationKw - batteryPowerKw
```

`ratedImportCapacityKw` comes from region configuration. Positive measured
`batteryPowerKw` means discharge and reduces actual net import. Do not include
battery dispatch in the guard metric's denominator/numerator and then let its
own action immediately cancel the trigger. Percentages may exceed 100%.

Example: demand 100 kW, solar 20 kW, import capacity 100 kW gives 80% pre-storage
stress. If batteries discharge 10 kW, measured net import becomes 70 kW; the
pre-storage stress remains 80% until demand/generation changes.

Zero/missing capacity produces `gridLoadPct: null` and `NO_CAPACITY`; missing or
stale inputs produce null with `NO_DATA`/`STALE_INPUT`. Inhibit load-based actions
while those conditions apply; do not treat unavailable data as zero load.
Default freshness timeout is 5 seconds for 1 Hz telemetry; configure at least
three expected update intervals for slower device rates.

## 3. Host and port

Confirmed: **127.0.0.1:9000 for local TCP tests**, with host and port configurable.
Use UTF-8 JSONL with LF; accept CRLF. Proposed maximum payload is 65,536 bytes
excluding the delimiter. The REST port is separate from the telemetry port.

## 4. Backend folder

Keep your application in the **top-level `backend/` folder**, as it is on your
branch. It is a sibling of `simulator/`, `contracts/`, `infra/` and `benchmarks/`.
Keep its own `backend/pom.xml`; add the module to the root aggregator when we
integrate it. Keep the existing **GET /api/health -> {"status":"UP"}** route.

## 5. Battery thresholds and limits

| Setting | Initial configurable value |
| --- | --- |
| SOC lower/upper operating reserve | 20% / 90% |
| Start discharging / stop discharging | SOC >= 25% / SOC <= 20% |
| Start charging / stop charging | SOC <= 85% / SOC >= 90% |
| Discharge load hysteresis | enter at gridLoadPct >= 80%; leave at <= 70% |
| Charge surplus hysteresis | enter at surplusPct >= 10%; leave at <= 5% |
| Per-battery maximum charge/discharge | 5 kW each initially, overridden by device configuration |
| Normal minimum state residence | 5 seconds; fault/SOC protection overrides immediately |

Fault/SOC/freshness guards take priority. Charge only from available surplus.
Allocate regional power between eligible batteries, respecting each battery's
SOC, energy capacity and power rating. A 5 kW limit is a cap; the actual setpoint
depends on regional need, so battery commands must not collectively exceed the
available surplus or requested discharge budget.

## 6. Meaning of batteryPowerKw

It is a **reported measurement**, not the requested command or the sole state
input. Keep measured power and the backend's `requestedBatteryPowerKw`/desired
state separately. The backend decides the desired state using load/surplus,
SOC, limits and fault guards; measured power confirms behaviour or exposes a
discrepancy. Do not overwrite measurements with desired values.

For SOC 100% while charging, flag `INCONSISTENT_TELEMETRY`, request zero charging
power, and enter FAULT until a fresh consistent reading and an explicit reset.
Likewise, reported `fault:true` immediately overrides charge/discharge. Clearing
the flag alone must not silently resume the previous command.

## 7. Invalid TCP line

For a complete bounded line containing invalid JSON/schema data: reject it,
increment a reason-specific error metric/log, and keep the connection open for
the next line. Do not advance its device sequence or state. Duplicate and stale
events get their own counters.

For an oversized frame or invalid UTF-8: count the reason and close that
connection to keep framing/memory bounded. No per-event ACK/error response is
defined in v1. Use metrics/logs for visibility; we must agree a versioned reply
protocol before adding responses. Successful client writes are not proof of
backend acceptance.

## 8. Duplicate event IDs

Use a bounded hot cache: **maximum age 10 minutes and maximum 100,000 IDs**,
whichever evicts first. This is not a guaranteed ten-minute window at high
throughput. The durable per-device sequence check remains authoritative after
an ID is evicted. Preserve the UUID on a retry; flag reuse of a cached UUID with
different event contents rather than silently treating it as the same event.

## 9. Durable audit and recovery

Use **MySQL 8.4 LTS / InnoDB** as the proposed durable store. Keep transition
audit records for **45 days** so the one-month project and review buffer fit.
Keep the latest device state and sequence checkpoint beyond audit-history
pruning, until explicit device retirement; do not reuse retired device IDs with
sequence 1.

Persist the latest state, accepted sequence and any resulting transition audit
consistently in one database transaction. Batching is fine when the same atomic
unit is preserved. Reload checkpoints before consuming after restart. Commit
Kafka offsets only after successful persistence; replay after a crash still
requires deduplication. This does not imply an atomic Kafka-MySQL exactly-once
transaction.

Please include a migration/setup note, a durable local volume, crash-recovery
tests and retention cleanup. If any checkpoint is asynchronous, document the
recovery window instead of claiming zero-loss recovery.

## Open questions


| # | Question | Status | My assumption (not agreed) | Needed by |
|---|----------|--------|----------------------------|-----------|
|1|Should regionId be treated as case-sensitive exactly as sent, or should the backend normalise it (for example, to lowercase) before grouping?|?|Treat region IDs as case-sensitive, as your note on identifiers says, and use lowercase everywhere in fixtures and the simulator. The backend rejects any regionId that isn't in the configured region list, so a typo shows up as a rejection instead of a silent new region.|Needed by: before regional aggregation (Week 2, around 24 December).|


## Technical risks to check

- **Spring Boot 4.2.0 and Spring State Machine compatibility.** My project uses Spring Boot 4.2.0. I have not yet tested whether Spring State Machine works with it. This will be tested in Week 1, and I will report the result. If it fails, the Boot version may need to change.
- **Virtual-thread and socket targets** (10,000 sockets, 50,000+ virtual threads) are targets to measure, not results.

## How to update this file

When an answer is agreed, move it into "Already agreed" with the date and who agreed it, and update the contract examples if needed.


