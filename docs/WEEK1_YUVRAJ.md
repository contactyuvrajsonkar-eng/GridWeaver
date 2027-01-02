# Yuvraj - Week 1 status

Branch: `YUVRAJ`. Updated 31 December 2026. The simulator, contracts and replay
instructions were first published in `da93c17`. The Week 1 checklist, test
reports, load-test tools and integration-test scripts have also been pushed.

## Development and telemetry

- [x] Existing repository, YUVRAJ tracking, ownership, ignores and Windows helpers.
- [x] Verified that the internship portal's **Second-Month Project Progress** tab shows the correct GitHub repository: `contactyuvrajsonkar-eng/GridWeaver`.
- [x] Project-local Java 21.0.13.1 and Maven 3.9.16 verified together.
- [x] Strict shared JSON Schema and examples for SOLAR, BATTERY and CONSUMER.
- [x] Normal/storm sample output plus configurable virtual-thread TCP simulator.
- [x] Durable per-device sequence reservations for restart/reconnect safety.
- [x] Reply to all nine questions in Harsh's open-questions.md.
- [x] Harsh confirmed corrected examples, configurable localhost port 9000 and stale rule.
- [x] Harsh accepted the restart, regional formula, threshold and audit decisions (points 1-9).
- [x] Twenty-event JSONL fixture and isolated replay helper prepared for the first path.
- [x] Actual Harsh prototype transport test: 20/20 replay events and two 6/6 Java
  simulator runs received; persistent restart observed on the wire.

## Transport measurements

- [x] Independent loopback receiver, ramping, ready barrier and bounded cleanup.
- [x] 10,000 simultaneous sockets: sender minimum and receiver peak 10,000 over
  600.012 measured seconds; 5,954,643 sent/received, zero transport errors.
- [x] Record actual counts, rate shortfall, CPU, heap and OS RSS with raw reports.
- [x] 50,000-device storm over 1,000 sockets: 1,500,000 sent/received, zero errors
  or skipped slots; all 50,000 distinct solar devices emitted storm telemetry.
- [x] Verified on 23 December 2026 that Harsh's backend (`3cbbb26`) returned
  **HTTP 200** and a demo JSON snapshot from `http://127.0.0.1:18080/api/snapshot`.
- [ ] **Pending — Latest readings in the live snapshot.** All 3 replay device IDs
  matched. The offline comparison could verify the latest readings for 0/3 devices
  against backend `3cefff8` because every node lacked `lastSequence` and `lastObservedAt`. The solar node
  also lacked `generationKw`, the battery node lacked `batterySocPct` and
  `batteryPowerKw`, and the consumer node lacked `demandKw`.
  The `166383b` retest matched all 3 device IDs from the 20-event replay.
  **Latest readings verified: 0/3.** The same sequence, timestamp and per-device
  reading fields were missing. [Saved snapshot](../output/integration/zone-a-snapshot-166383b-9045-25044.json).
  Repeat the replay
  and compare a fresh snapshot once the backend exposes these fields.
- [x] Exact battery replay on backend `7214abf`: resending the same event ID and
  sequence `7` increased the `stale` counter by 1.
- **Earlier event-ID test on `7214abf` — FAIL.** For the same
  battery, sequence `2` reused the event ID already accepted at sequence `1`.
  The backend accepted the second update (`parsed +1`, `rejected +0`, `stale +0`).
- **Event-ID retest on `3cefff8` — FAIL.** The same battery
  reused the event ID from sequence `1` at sequence `2` with a fresh timestamp.
  At that point, `parsed` stayed at 1 and `rejected` rose from 0 to 1,
  but `snapshotVersion` rose from 1 to 2 with no other traffic.
  The next event for the same battery used sequence `2` with a fresh event ID
  and timestamp. The backend rejected it as stale (`parsed +0`, `rejected +1`,
  `stale +1`, `snapshotVersion +0`). The rejected duplicate had advanced the
  stored sequence from `1` to `2`, blocking this valid event.
- [x] **PASS — Event-ID deduplication retest on `54a9d58`.** The backend accepted
  battery sequence `1`. Sending sequence `2` for the same battery with the same
  event ID and a fresh timestamp increased `rejected` from `0` to `1`.
  `parsed` stayed at `1`, `stale` at `0`, and `snapshotVersion` at `1`.
  Sending sequence `2` again with a fresh event ID and timestamp increased
  `parsed` and `snapshotVersion` from `1` to `2`. `rejected` stayed at `1`
  and `stale` at `0`. This confirms the rejected duplicate left sequence `2`
  available for the valid event.
  - [Sequence 1 accepted (baseline)](../output/integration/dedup-54a9d58/before-seq2.json)
  - [Sequence 2 with reused event ID rejected (snapshot version stayed at 1)](../output/integration/dedup-54a9d58/after-reused-id-seq2.json)
  - [Sequence 2 with fresh event ID accepted (snapshot version advanced to 2)](../output/integration/dedup-54a9d58/after-fresh-id-seq2.json)
- [x] Verified lower-sequence rejection on Harsh's backend (`7214abf`).
  After battery sequence `7`, two events for the same device used sequence `6`,
  distinct fresh event IDs and current UTC timestamps. The `stale` counter rose
  from 1 to 3, `rejected` increased by 2, and `parsed` stayed unchanged.
- [x] **PASS — Live snapshot in Usha's dashboard.** With dashboard `4438cc2`
  connected to backend `7214abf` on port `18081`, the browser received HTTP 200
  from `/api/snapshot`. The response showed `metrics.parsed = 20` and all three
  replay device IDs, with no extras. The dashboard showed 3 connected devices.
- [x] **PASS — Live battery CHARGING check.** On backend `166383b`, `zone-a` reached
  10% surplus with 13 kW generation and 3 kW demand. After battery sequence `8`,
  both `GET /api/snapshot` and Usha's Battery Status card showed `CHARGING` for
  `replay-15125a1acfbf4c2e87b953272bb255b6-d1`.
  [Screenshot of Usha's Battery Status card showing CHARGING](../output/integration/usha-dashboard-battery-charging-166383b.png)
- [x] **PASS — Live fault and recovery in Usha's updated dashboard.** On
  frontend `16e0b7a` and backend `3cefff8`, the same replay battery showed
  `IDLE → FAULT → IDLE` in the card and both transitions appeared in Recent Logs.
  The dashboard also displayed its fault alert and recovered after snapshot
  polling was interrupted. [Browser and API observations](../output/integration/usha-16e0b7a-harsh-3cefff8-browser.json).
- [x] **PASS — Live snapshot in Varun's Live Map.** The browser received HTTP 200
  from `/api/snapshot` through port `5174` on frontend `18b682a` and backend
  `7214abf`. The response showed `metrics.parsed = 20` and matched all three
  device IDs from the replay.
- [x] **PASS — Missing coordinates on Varun's Live Map (`dfd43ba`).** Yuvraj
  observed “Location unavailable” and 0 of 3 replay devices plotted in the browser.
- [ ] **Pending — Map marker positions.** All three replay devices lacked coordinates.
  The map showed `Devices plotted: 0 / 3` and `Devices without coordinates: 3`.
  When the snapshot includes `latitude` and `longitude`, check each marker
  against the coordinates returned for its `deviceId`.

The HTTP 200 response contained three demo nodes, including `battery-demo` in
`CHARGING` state. In commit `3cbbb26`, the controller returns fixed node values,
`snapshotVersion: 1` and `metrics.parsed: 45`. The live replay check requires
readings and counters produced by the test run itself.

For the Week 1 browser check, select one replay device. Save the real backend
snapshot and check that the device ID, last sequence and latest reading match
the replay. Open the shared team UI on that same backend and capture the
matching device and value. In the earlier frontend version `0179b88`, the
[dashboard](https://github.com/contactyuvrajsonkar-eng/GridWeaver/blob/0179b8812a88d4533368dd5dd94c28ad6cb275f3/src/pages/Dashboard.tsx#L17-L56)
displays fixed values, and the
[map page](https://github.com/contactyuvrajsonkar-eng/GridWeaver/blob/0179b8812a88d4533368dd5dd94c28ad6cb275f3/src/App.tsx#L66-L75)
is a placeholder.

The 20-event fixture ends with these readings. Use the new device IDs and UTC
timestamps printed by the replay command when looking up the records.

| Device | Last sequence | Expected latest reading |
| --- | ---: | --- |
| SOLAR | 7 | 0.5 kW generation |
| BATTERY | 7 | 55.5% SOC, 2.0 kW battery power |
| CONSUMER | 6 | 3.0 kW demand |

To repeat the live replay check against backend `7214abf`, run the following
from the project root in **CMD**. These commands assume TCP port `9000` and
HTTP port `18081`. Use a fresh output directory for each run. After the replay,
wait for backend processing to finish before saving the snapshot.

```bat
mkdir tmp\week1-live-check
python scripts\replay-telemetry.py --port 9000 > tmp\week1-live-check\replay.jsonl
curl.exe -fsS http://127.0.0.1:18081/api/snapshot -o tmp\week1-live-check\snapshot.json
python scripts\compare-replay-snapshot.py tmp\week1-live-check\replay.jsonl tmp\week1-live-check\snapshot.json
```

The comparison expects `nodes` with the proposed metadata and reading fields.
If readings sit inside a node object such as `latestTelemetry`, pass
`--telemetry-key latestTelemetry`. A match checks the latest reading for each
device. The team browser and backend acceptance counters are checked separately.

The 10k run achieved an average of 9,924.20 events/second against the requested
10,000 events/second. The sender accounted for all 45,357 skipped slots.
The first-path target was 20 December. The earlier integration report for
`6213543` covers the original raw-line logger. In `675c8d3`, Harsh's TCP
listener mapped each line to a telemetry object and reported parser counts.
The [transport rerun](../output/integration/harsh-675c8d3-20261221T153514Z-ee9de709/summary.json)
passed. The listener counted 36 parsed lines and one parser rejection across
the replay, live and diagnostic inputs.

## Further owned work already available locally

- [x] 50,000 live virtual-worker comparison against a bounded platform pool.
- [x] Equal-concurrency comparison with 1,000 live workers in both modes.
- [x] Isolated Kafka Compose, lag, roundtrip and actual broker-restart checks.
- [x] Local all-module verification and future CI configuration.
- [x] Architecture, runbook, technical report and final-review content outline.
- [ ] Joint backend/UI/Kafka application integration and complete storm latency.
- [ ] Combined team PPT, mentor review and portal submission with all owners.

Current validation: 30 simulator + 7 benchmark Java tests passed; 24 fixture events
and 19 negative checks passed. See `YUVRAJ_TECHNICAL_REPORT.md` for raw
report locations, workload settings, measured limits and remaining dependencies.
