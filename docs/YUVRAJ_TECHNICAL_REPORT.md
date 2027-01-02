# GridWeaver - Yuvraj's local implementation and measurements

**Review date: 21 December 2026. Branch: YUVRAJ.** The published simulator and
20-event fixture first shipped in `da93c17`. The working tree at `0da0f42`
contains the local simulator revisions, benchmarks and integration evidence
described here. The current review has not been pushed.

## Delivered locally

Yuvraj's owned code includes Java 21 simulator/load generation, strict telemetry
schema and examples, persistent sequence reservations, a loopback test receiver,
virtual/platform concurrency comparison, OS resource sampling, isolated Kafka
Compose infrastructure, lag/restart tooling, local verification scripts, a future
CI workflow and integration/review documentation. The simulator covers SOLAR,
BATTERY and CONSUMER with configurable normal/storm TCP traffic.

The test receiver implements bounded framing and counts, without the team's
state engine, Kafka application processing, database or frontend. The intended
team path and local verification path are in [ARCHITECTURE.md](ARCHITECTURE.md).

## Host and measurement method

Host: Intel Core i5-12450H, 12 logical processors, 8,212,975,616 bytes physical
RAM (7.65 GiB), Windows NT 10.0.26300. Java: Microsoft OpenJDK 21.0.13.1+2.
The source is compiled with Java release 21; Maven 3.9.16 is used locally.
Hardware sidecar: `output/benchmarks/hardware-2026-12-18.json`.

Generator, test receiver and other desktop services share this host. Kafka checks
overlapped part of the 18 December socket run; the broker was then stopped. These are
local measurements rather than isolated production capacity estimates.

Process working-set RSS and CPU are measured through the OS. Heap usage is
reported separately. Process samples target 100 ms for TCP and 50 ms for the
concurrency comparison; those are sampling intentions, not guaranteed cadence.
Hardware-name/RAM lookup is null in the concurrency runner's environment JSON;
the separate fresh hardware sidecar records the host values above.

## 10,000 simultaneous sockets

Command:

```bat
scripts\run-load-test.cmd -Profile 10k -DurationSeconds 600 -Connections 10000 -Devices 10000 -EventsPerDevicePerSecond 1
```

Controlled 20 December run: `output/benchmarks/load-10k-controlled-20261220T171542Z/`.
The runner started 200 connections per second and reached the full ready barrier
in 50.014 seconds. An earlier attempt at 1,000 starts/second stopped before
measurement with 1,111 connection failures and zero payloads. Both results are
retained. The faster attempt is in `output/benchmarks/load-10k-final-20261220T171314Z/`.

| Measurement | Observed |
| --- | ---: |
| Devices / requested sockets | 10,000 / 10,000 |
| Ready before measurement / sender minimum / receiver peak | 10,000 / 10,000 / 10,000 |
| Measurement elapsed | 600.012 seconds |
| Sent / independently received frames | 5,954,643 / 5,954,643 |
| Normal / storm frames | 2,958,843 / 2,995,800 |
| Connect failures / reconnects / retries / send errors | 0 / 0 / 0 / 0 |
| Framing errors / rejected connections | 0 / 0 |
| Planned / skipped / unreached slots | 6,000,000 / 45,357 / 0 |
| Average frames per measurement second | 9,924.20 |
| Simulator / receiver peak RSS | 196.33 / 179.51 MiB |

The simulator sent 99.24% of the nominal frame budget. All 45,357 missing
frames were skipped scheduling slots. Every submitted frame reached the test
receiver. At 10,000 open sockets the requested rate was **not fully sustained**.

Historical comparison: the 18 December run sent 5,256,254 of 6,000,000 frames.
Its old counter reported 183,746 skips and omitted 560,000 terminal slots,
for a total shortfall of 743,746. Its original measurements remain in
`output/benchmarks/load-10k-20261218T064404Z/`. Report format 1.1 accounts for
every planned slot, including when a worker misses the end of measurement.

## 50,000-device storm

```bat
scripts\run-load-test.cmd -Profile storm -DurationSeconds 30 -Connections 1000 -Devices 50000 -DeviceType solar
```

21 December run using port 19091: `output/benchmarks/load-storm-20261221T091401Z-f70aab91/`.

| Measurement | Observed |
| --- | ---: |
| Distinct solar devices with a first storm write | 50,000 |
| Sender minimum / receiver peak sockets | 1,000 / 1,000 |
| Measurement elapsed | 30.01591 seconds |
| Sent / received frames | 1,500,000 / 1,500,000 |
| Normal / storm frames | 750,000 / 750,000 |
| Skipped slots / send, retry, connect or framing errors | 0 / 0 |
| Average frames per second | 49,973.49 |
| Simulator / receiver peak RSS | 151.00 / 118.34 MiB |

Solar generation falls from 5.0 to 0.5 kW at the 15-second trigger. All 50,000
first storm writes completed 311.576 ms after the planned trigger; first-to-last
write spread was 309.286 ms. This is **sender-side write timing**, not backend
acceptance, battery convergence or browser rerouting latency. Several devices
share a socket; the run does not represent 50,000 simultaneous sockets.

## 50,000 live virtual workers and platform comparison

```bat
scripts\run-concurrency-benchmark.cmd -Tasks 50000 -PlatformPool 256 -BlockingMillis 100 -Warmups 1 -Repeats 3
```

Raw evidence: `output/benchmarks/concurrency-20261218T062656Z-dbb8c1bb/`.
Each task performs a 100 ms timed blocking wait. Both modes perform the same
50,000 logical tasks in fresh JVMs, with identical heap arguments. One discarded
warmup process per mode checks the workload; it does not warm later JVMs.

Every measured virtual run reached a gate with 50,000 live workers. Every
platform run used 256 workers with 49,744 tasks queued. All six measured runs
completed 50,000 tasks with zero failures.

| Median of three measured runs | Virtual | Platform pool |
| --- | ---: | ---: |
| Throughput, tasks/second | 53,772 | 2,393 |
| Per-run p95 completion latency, ms | 926 | 19,856 |
| Peak process RSS, MiB | 261.17 | 74.72 |
| Process CPU, ms | 4,812.5 | 1,796.9 |

Latency includes waiting in the platform queue. These are medians of per-run
statistics, not pooled per-task percentiles. Virtual elapsed times varied:
9.760, 0.930 and 0.521 seconds; the slow first run remains in the raw table and
median calculation. Virtual workers used **more RSS** than the bounded 256-thread
pool. The brief's lower-memory target is therefore not established by this
comparison. Timed-wait throughput does not imply actual socket/backend speed.

## Same number of live workers

On 21 December both modes held 1,000 workers at release, with zero tasks queued.
Each used the same 100 ms wait, JVM options and three measured runs. Both
completed every task. The virtual mode used less memory at this concurrency;
the platform mode finished more tasks per measurement second.

| Median of three measured runs | Virtual | Platform |
| --- | ---: | ---: |
| Peak process RSS, MiB | 48.76 | 111.64 |
| Throughput, tasks/second | 6,829.5 | 8,514.2 |
| Per-run p95 completion latency, ms | 134.16 | 117.13 |

Results and command settings: `output/benchmarks/concurrency-20261221T091313Z-f82a04aa/`.
This comparison answers the equal-concurrency memory question at 1,000 workers.
The 50,000-worker experiment used a bounded 256-thread platform pool.

## Durable producer restart

Normal TCP mode defaults to persistent identities and per-device sequence range
reservations. Ranges are saved, fsynced and atomically replaced before any event
uses them. A lock prevents concurrent namespace ownership. Retries preserve
event UUID, sequence and timestamp. Damaged/inconsistent state fails closed.

Two actual CLI JVM processes used `physical-proof-d0` and the same namespace:
first sent sequences 1-2, reserving through 34; second sent 35-36. Gaps are
intentional. Archived evidence: `benchmarks/results/persistent-restart-2026-12-18/`.
The unit suite also tests a real subprocess halt and cross-process lock rejection.

Preserve the state directory. Coordinated deletion/rollback of the whole store
cannot be detected without an external anchor. There is no producer reset or
backend resynchronization command. Use a new identity or a separately reviewed
recovery procedure; do not delete state to restart an existing device at 1.

## Kafka infrastructure

Isolated Compose project: `gridweaver-local`, image `apache/kafka:4.1.2`, host
binding `127.0.0.1:19092`, persistent named data volume. Existing ShadowBase
containers were not changed. Telemetry/DLQ topics, lag, smoke and restart scripts
are included. Harsh's consumer/state integration is a separate dependency.

Actual smoke: 100/100 messages, 100 unique IDs, correct order, producer/consumer
exit 0 (37.534 s). Actual broker restart plus consumer recovery: offset 50/lag 0
before restart; 150 messages queued while the consumer was down; final offset
200/lag 0, all 200 verified (53.389 s). Reports:
`benchmarks/results/kafka/smoke-latest.json` and `restart-burst-latest.json`.
Only the GridWeaver broker was stopped afterward; its data volume was retained.
These CLI checks do not establish duplicate-free application audit recovery.

## Verification and handoff

`scripts\test-all.cmd` passed on 21 December: **30 simulator + 7 benchmark tests**, zero failures,
errors or skips, and Maven verify success. Latest contract validation passed
24 fixture events (four standalone examples plus the 20-event JSONL sample) and
19 negative checks. The actual replay proof sent and received all 20 events,
including fractional SOC, fresh timestamps, unique UUIDs and ordered per-device
sequences: `output/handoff/replay-proof/proof.json`. All PowerShell scripts parsed without
syntax errors. The CI workflow is configured locally; no GitHub workflow run
was triggered or certified. Local CI/helper checks, including actionlint, are
recorded in `benchmarks/results/ci-tooling-2026-12-20.json`.

The copyable [nine-question reply](HARSH_OPEN_QUESTIONS_REPLY_2026-12-18.md)
chooses persistent restart option (a), top-level `backend/`, `/api/health`, a
derived regional stress metric, configurable battery hysteresis, invalid-line
handling, bounded dedup cache and durable MySQL audit defaults. Harsh's latest
supplied message accepts all nine points. Harsh's notes report six State Machine
spike cases. The published backend tree does not include enough source to
reproduce those cases independently.

On 21 December Harsh's Spring health endpoint returned 200, and his separate
TCP listener logged all 20 replay events and 12 live events. Three devices
used three threads in each run. Per-device sequences continued from 1-2 to
35-36 after restart. The four duplicate, stale, unknown-field and malformed
diagnostics were logged. The prototype exposes no acceptance counters, and
metrics and snapshot returned 404. The isolated DTO probe reproduced loss of
fractional battery SOC and a sequence-value overflow. The tested backend code
matches HARSH head `cf9678f`. See [the integration report](HARSH_BACKEND_INTEGRATION_2026-12-21.md).

At the earlier frontend review Usha's branch used mock data and Varun's map branch
was unpublished. This backend test did not certify the current frontend. Team
backend/UI code has not been silently merged or implemented in this checkout.

In later browser tests against backend `7214abf`, Usha's dashboard (`4438cc2`)
and Varun's Live Map (`18b682a`) each received HTTP 200 from `/api/snapshot`.
In each test, `metrics.parsed` was 20 and all three device IDs matched that
test's replay. The dashboard battery card showed `UNKNOWN`. The map plotted
0 of 3 devices because all three lacked coordinates. Live `CHARGING` and
marker positions remain pending. See the [Week 1 checklist](WEEK1_YUVRAJ.md).

## Week 2 integration review on 31 December 2026

Usha's dashboard at `16e0b7a` built successfully. A Chrome test against
Harsh's backend at `3cefff8` replayed 20 events over TCP and matched all three
device IDs in the snapshot. Two further readings exercised the battery card,
alerts, analytics and Recent Logs.

| Check | Observed result |
| --- | --- |
| Battery recovery | At 100% SOC and −5 kW the battery entered FAULT, the card displayed FAULT, and Alerts identified the device. RESET returned 409. A fresh 0 kW reading left it in FAULT until RESET returned 200 and the card displayed IDLE. |
| Recent Logs and Analytics | The browser showed IDLE → FAULT and FAULT → IDLE for that battery. Analytics and the snapshot both counted 22 parsed telemetry events and 0 ingestion rejections. |
| Snapshot polling recovery | Blocking snapshot requests in the browser produced “Backend Disconnected”. Allowing them again restored “Backend Connected” on the open page. WebSocket delta recovery remains pending. |
| Charge exit at low surplus | With defaults, 55% SOC, fresh consistent telemetry and six seconds in CHARGING, the state machine returned CHARGING at 4%, 5% and 6% surplus. The agreed exit rule requires IDLE at 4% and 5%. Retest both after the backend fix. |
| Charge exit at low surplus — retest on `54a9d58` | **PASS (3/3).** Each JShell case started in `CHARGING` at 55% SOC with six seconds in that state, satisfying the five-second minimum. At 4% and 5% surplus, the battery transitioned to `IDLE`. At 6%, it stayed in `CHARGING`. [JShell test output](../output/integration/battery-surplus-retest-54a9d58.txt) |
| Regional and node readings | A second 20-event replay again matched the three device IDs. The offline comparison matched 0/3 latest readings. The snapshot supplied no device coordinates or regions. For zone-a the replay implies 0.5 kW generation, 3.0 kW demand, 2.0 kW battery discharge and 0.5 kW net import. Grid-load percentage still requires the region's configured import capacity. |

[Run results and snapshot comparison](../output/integration/usha-16e0b7a-harsh-3cefff8-browser.json) ·
[Recent Transitions screenshot](../output/integration/usha-16e0b7a-harsh-3cefff8-transitions.png) ·
[RESET and audit checks](RESET_TEST_CASES.md)

**Usha's dashboard generation and demand — PASS (2/2) on backend `166383b`.**
The Solar Generation card showed 13 kW and the Energy Demand card showed 3 kW.
Both matched the `zone-a` entry in `GET /api/metrics` (`generationKw = 13.0`, `demandKw = 3.0`).
[Dashboard screenshot](../output/integration/usha-dashboard-battery-charging-166383b.png) · [Saved metrics JSON](../output/integration/usha-dashboard-metrics-166383b-11224-8448.json)

**Connected Devices browser check — PASS on Usha's frontend `72db1f6`.**
The test fixture served at `/api/snapshot` contained three nodes: the solar and
battery devices were `ONLINE`, and the consumer was `OFFLINE`. The Connected
Devices card displayed **2 Devices**, matching the two online nodes.

## Remaining joint work

Integrate Harsh's virtual-thread ingestion/state/Kafka/database/API path and the
shared Varun/Usha UI. Verify stale/duplicate/replay handling, faults, SOC guards,
power conservation, audit history and browser reconnect. Measure complete
storm-to-browser latency and full convergence. Then assemble everyone's verified
sections/screenshots into the final combined PPT and portal submission. Those
joint tasks cannot be marked complete from local sender/receiver evidence.

The latest [simulator handoff](HARSH_SIMULATOR_HANDOFF.md) provides a validated
20-event JSONL sample, an isolated fresh-timestamp replay helper and a local ZIP
with the runnable JAR and source. Fractional SOC is allowed; unknown telemetry
properties must be rejected. The simulator handoff is now published; additional
local tools and the integration diagnostics have not been pushed.

Use [RUNBOOK.md](RUNBOOK.md), [API_HANDOFF.md](API_HANDOFF.md) and
[FINAL_REVIEW_OUTLINE.md](FINAL_REVIEW_OUTLINE.md) for reproduction and the demo.
