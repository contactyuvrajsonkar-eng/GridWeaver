# Simulator handoff and follow-up reply

Harsh's latest message accepts points 1-9 in the decision reply. That agreement
is recorded from the message supplied by Yuvraj; it is not a remote code change.
Backend implementation, the State Machine spike and joint integration remain
separate checks.

## Copyable reply

Hi Harsh, thanks for confirming points 1-9.

1. `batterySocPct` is a JSON **number from 0 through 100 inclusive**, not
   restricted to whole numbers. Values such as `55`, `55.5` and `55.75` are valid.
   Please preserve fractional values in the backend; do not parse it as an int.
2. **Reject unknown JSON fields** for telemetry v1, matching
   `additionalProperties: false` in the schema. Reject that event, increment a
   validation-error counter and do not advance its sequence/state. For a complete
   bounded invalid line, keep the connection open for the next line. Oversized
   frames or invalid UTF-8 close that connection as agreed.

The Java simulator's TCP sender is already implemented and tested locally, so
it is ready ahead of the 20 December first-path checkpoint. It supports
configurable `127.0.0.1:9000`, UTF-8 JSONL, all three device types and normal/storm
events. Ordinary device streams retain sequence reservations across restarts.

The repository handoff contains the simulator source under `simulator/`, the
20-event sample under `contracts/examples/telemetry-replay-20.jsonl` and the
replay helper under `scripts/`. Use the
[GitHub build and replay quickstart](SIMULATOR_GITHUB_QUICKSTART.md) on YUVRAJ.

The sample has 7 solar, 7 battery and 6 consumer events, with increasing
per-device sequences and fractional SOC examples. The replay helper refreshes
timestamps/event UUIDs and creates fresh test device IDs for each run, so an old
fixture does not immediately become stale or restart an existing device at 1.

From the repository root, with your backend listening on port 9000:

```bat
python scripts\replay-telemetry.py
```

Or, with Java 21 and Maven, build and run the actual simulator:

```bat
mvn -f simulator\pom.xml verify
java -jar simulator\target\gridweaver-simulator-0.1.0-SNAPSHOT.jar --mode tcp --host 127.0.0.1 --port 9000 --devices 3 --connections 3 --device-type mixed --duration-seconds 15 --identity-mode persistent --device-prefix harsh-integration --state-dir .tools/simulator-state --report simulator/target/reports/harsh-integration.json
```

Preserve `.tools/simulator-state` when restarting that same simulator identity. The
Python replay helper is deliberately isolated test traffic; it is not the
durable producer. Neither sender has an application ACK, so please compare your
backend's accepted/rejected counters and snapshots with the sender output.

Please continue the State Machine compatibility spike, bounded line handling
and moving ingestion into Spring's application lifecycle with virtual threads.

## GitHub handoff scope

Source, contracts/examples, replay/validation helpers and these handoff notes
belong to this simulator handoff. Build outputs, downloaded tools, producer
sequence state, local ZIP/report artifacts and other team application code are
excluded. No message or attachment is sent automatically.
