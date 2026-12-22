# Yuvraj - Week 1 status

Branch: `YUVRAJ`. Updated 21 December 2026. Simulator, contracts and replay
instructions are published as `da93c17`; other local deliverables remain unpushed.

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
- [ ] Verify accepted/rejected events with Harsh's real ingestion/state backend.
- [ ] Verify simulator -> backend snapshot/live delta -> shared browser UI.

For the Week 1 browser check, select one replay device. Save the real backend
snapshot and check that the device ID, last sequence and latest reading match
the replay. Open the shared team UI on that same backend and capture the
matching device/value. A plain TCP log or a mock dashboard cannot supply this
evidence. The published [dashboard](https://github.com/contactyuvrajsonkar-eng/GridWeaver/blob/0179b8812a88d4533368dd5dd94c28ad6cb275f3/src/pages/Dashboard.tsx#L17-L56)
still displays fixed values, and its [map page](https://github.com/contactyuvrajsonkar-eng/GridWeaver/blob/0179b8812a88d4533368dd5dd94c28ad6cb275f3/src/App.tsx#L66-L75)
is a placeholder in this version.

The 20-event fixture ends with these readings. Use the new device IDs and UTC
timestamps printed by the replay command when looking up the records.

| Device | Last sequence | Expected latest reading |
| --- | ---: | --- |
| SOLAR | 7 | 0.5 kW generation |
| BATTERY | 7 | 55.5% SOC, 2.0 kW battery power |
| CONSUMER | 6 | 3.0 kW demand |

When the real backend serves a snapshot, capture the following in **CMD** from
the project root. Use a fresh output directory for each run. These commands
assume the team application is listening on TCP 9000 and HTTP 8080. Save the
snapshot after all replay events have been processed.

```bat
mkdir tmp\week1-live-check
python scripts\replay-telemetry.py --port 9000 > tmp\week1-live-check\replay.jsonl
curl.exe -fsS http://127.0.0.1:8080/api/snapshot -o tmp\week1-live-check\snapshot.json
python scripts\compare-replay-snapshot.py tmp\week1-live-check\replay.jsonl tmp\week1-live-check\snapshot.json
```

The comparison expects `nodes` with the proposed metadata and reading fields.
If readings sit inside a node object such as `latestTelemetry`, pass
`--telemetry-key latestTelemetry`. A match checks the latest reading for each
device. The team browser and backend acceptance counters are checked separately.

The 10k run did not fully sustain its requested 10,000 events/second: achieved
average 9,924.20/second. The sender accounted for all 45,357 skipped slots.
The first-path target was 20 December. The earlier integration report for
`6213543` covers the original raw-line logger. HARSH `675c8d3` now maps each
line to a telemetry object and reports parser counts. The published Spring
controller still exposes health only. The [transport rerun](../output/integration/harsh-675c8d3-20261221T153514Z-ee9de709/summary.json)
passed; the listener counted 36 parsed lines and one parser rejection across
the replay, live and diagnostic inputs. The open Week 1 check is a real snapshot
and browser reading for the same device.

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