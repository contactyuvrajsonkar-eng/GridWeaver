# GridWeaver

Java 21 Virtual Thread IoT Microgrid State Engine internship project.

The `YUVRAJ` branch includes the TCP telemetry simulator, shared v1 telemetry
contract, and a twenty-event JSONL sample for Harsh's backend integration.

## Start with the simulator

Use Java 21 and Maven from the repository root:

```bat
java -version
mvn -version
mvn -f simulator\pom.xml verify
```

With Harsh's TCP listener running at `127.0.0.1:9000`:

```bat
java -jar simulator\target\gridweaver-simulator-0.1.0-SNAPSHOT.jar --mode tcp --host 127.0.0.1 --port 9000 --devices 3 --connections 3 --device-type mixed --duration-seconds 15 --identity-mode persistent --device-prefix harsh-integration --state-dir .tools/simulator-state --report simulator/target/reports/harsh-integration.json
```

TCP mode requires `--report`. Keep `.tools/simulator-state` when restarting the
same identities; the simulator persists sequence reservations and allows gaps.
Do not delete or roll back state to reset an existing device to sequence 1.

See the [build and replay quickstart](docs/SIMULATOR_GITHUB_QUICKSTART.md) and
[full simulator guide](simulator/README.md) for configuration and recovery limits.

## Replay twenty sample events

The [JSONL sample](contracts/examples/telemetry-replay-20.jsonl) contains 7 solar,
7 battery and 6 consumer events. With Python 3.10+ and the backend listening:

```bat
python scripts\replay-telemetry.py
```

The helper refreshes timestamps and event UUIDs and uses fresh isolated test
device IDs per run. Ordinary restart testing uses the persistent Java producer.
Neither client receives an application ACK; compare backend acceptance counters.

Optional schema/fixture checks:

```bat
python -m pip install -r requirements-dev.txt
python scripts\validate-contracts.py
```

`batterySocPct` accepts fractional JSON numbers from 0 to 100. Unknown telemetry
fields are rejected. Read the [contract](contracts/README.md),
[agreed decisions](docs/HARSH_OPEN_QUESTIONS_REPLY_2026-12-18.md),
[handoff reply](docs/HARSH_SIMULATOR_HANDOFF.md) and
[API proposal](docs/API_HANDOFF.md).

## Team ownership

| Member | Main area |
| --- | --- |
| Yuvraj Sonkar | Team lead, simulator/load generation, infrastructure and integration coordination |
| Harsh | Backend ingestion, state machine, APIs, Kafka application code and balancing |
| Varun | Shared frontend map, markers, heatmaps and power-flow arrows |
| Usha | Shared frontend metrics, charts, alerts and transition log |

This handoff publishes simulator source, contracts and run instructions. Backend
state processing, the shared map/dashboard and full application integration
remain team work. Build artifacts, runtimes and producer state are ignored.
