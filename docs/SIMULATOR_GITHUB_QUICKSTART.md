# Simulator and twenty-event replay on YUVRAJ

This branch contains Yuvraj's Java simulator, the shared telemetry contract and
the 20-event JSONL sample. Harsh can use these directly with his TCP listener.
Backend state processing and UI integration are separate team work.

## Build with Java 21

Open a terminal in this repository. Java and Maven must both use JDK 21:

```bat
java -version
mvn -version
mvn -f simulator\pom.xml verify
```

This standalone Maven module has no runtime library dependencies. The first
build may download Maven plugins and JUnit test dependencies. The generated JAR
is `simulator/target/gridweaver-simulator-0.1.0-SNAPSHOT.jar`; build output and
downloaded JDK files are excluded from Git.

If using the project-local JDK layout from Yuvraj's existing setup, activate it
in CMD with `call scripts\use-java21.cmd`. In PowerShell, dot-source
`. .\scripts\use-java21.ps1`. Those helpers select an existing JDK under
`.tools/jdk-21/`; they do not install one or change machine-wide settings.

## Send normal/storm TCP telemetry

Start the backend listener on `127.0.0.1:9000`, then run:

```bat
java -jar simulator\target\gridweaver-simulator-0.1.0-SNAPSHOT.jar --mode tcp --host 127.0.0.1 --port 9000 --devices 3 --connections 3 --device-type mixed --duration-seconds 15 --identity-mode persistent --device-prefix harsh-integration --state-dir .tools/simulator-state --report simulator/target/reports/harsh-integration.json
```

The sender uses UTF-8 JSONL and supports SOLAR, BATTERY and CONSUMER. Use `--help`
for rate, duration, storm and connection settings. TCP mode requires `--report`;
its parent directories are created automatically. No-argument/sample mode prints
illustrative events instead of connecting to a receiver.

For the same device identity, preserve `.tools/simulator-state` across runs.
Sequence ranges are reserved before transmission, so restarting skips unused
numbers rather than returning an existing device to sequence 1. Only one process
may own an identity namespace. Do not delete/roll back state to force a reset.
Read the [simulator guide](../simulator/README.md) for recovery limits.

## Replay the twenty-event sample

The [JSONL sample](../contracts/examples/telemetry-replay-20.jsonl) contains
7 solar, 7 battery and 6 consumer events, increasing per-device sequences,
normal/storm measurements and fractional battery SOC.

With Python 3.10+ and the backend listening, run from the repository root:

```bat
python scripts\replay-telemetry.py
```

The helper uses only Python's standard library. It refreshes event UUIDs and
UTC timestamps, and creates fresh isolated test device IDs on every invocation.
This avoids ingesting fixed historical timestamps or restarting the same test
device at sequence 1. It prints the actual transmitted JSONL and a write count.
Use the Java persistent mode to test ordinary device restarts.

Optional contract/fixture validation:

```bat
python -m pip install -r requirements-dev.txt
python scripts\validate-contracts.py
```

## Contract answers

- `batterySocPct` is a JSON number from 0 through 100 inclusive; whole and
  fractional values such as 55, 55.5 and 55.75 are valid.
- Unknown fields are rejected by `additionalProperties: false`. Reject that
  event without advancing device state/sequence. A bounded complete invalid
  JSON/schema line keeps the connection open; oversized frames or invalid UTF-8
  close the connection.
- TCP v1 has no application ACK. A completed write is not proof of acceptance;
  compare the backend's accepted/rejected counters, snapshots and logs.

The [contract](../contracts/README.md),
[nine agreed decisions](HARSH_OPEN_QUESTIONS_REPLY_2026-12-18.md) and
[API handoff](API_HANDOFF.md) describe the shared rules. REST/live payload shapes
remain integration proposals until verified with the actual backend/UI.
