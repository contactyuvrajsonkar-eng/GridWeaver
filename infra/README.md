# Local Kafka and integration tooling

Owner: Yuvraj. Harsh owns the application's Kafka producer/consumer, state
machine and backend API. This folder supplies reproducible development
infrastructure and independent infrastructure checks.

## Start from CMD

Docker Desktop's Linux engine must be running, with PowerShell 7 (`pwsh.exe`)
available through the project's `use-pwsh.cmd` selector. A fresh clone needs
PowerShell 7 installed/on PATH; this checkout can also resolve its verified local
runtime receipt without changing global PATH. From the repository root:

```bat
scripts\kafka-up.cmd
scripts\kafka-status.cmd
scripts\kafka-smoke.cmd -Count 100
scripts\kafka-restart-burst.cmd -BeforeCount 50 -AfterCount 150 -RestartBroker
```

The PowerShell 7 alternatives are the matching `.ps1` files, for example
`pwsh.exe -NoProfile -File scripts/kafka-up.ps1`. The wrappers deliberately use
PowerShell 7; this machine's Windows PowerShell 5.1 blocks script loading. They do
not bypass execution policy or change it. Scripts locate the
checkout from their own location, so they can also be called by absolute path.
They manage the explicit Compose project **gridweaver-local** on the selected
local Docker pipe/socket context. They do not stop other projects or select a
remote Docker context.

## Broker configuration

`compose.yaml` pins the official JVM image **apache/kafka:4.1.2** in single-node
KRaft mode. ZooKeeper and the experimental native image are not used. The broker
has a 384 MiB maximum Java heap, 768 MiB container memory limit and 2 CPU limit.

| Client | Bootstrap address |
| --- | --- |
| Java applications on this Windows host | `127.0.0.1:19092` |
| Containers in this Compose network | `kafka:19092` |
| Broker controller | `kafka:9093`, internal only |

Host port **19092** deliberately avoids the existing ShadowBase broker on
9092/9093. The broker's host listener is container port 9092; its advertised
address matches the published host port. Copy `.env.example` to `infra/.env` to
override `GRIDWEAVER_KAFKA_HOST_PORT`, then restart only this Compose service.
The default is 19092 even when no `.env` exists. The override file is ignored by Git.

Data persists in the named volume **gridweaver-local-kafka-data**. Stop the broker
without deleting data using:

```bat
scripts\kafka-stop.cmd
```

The supplied scripts contain no volume deletion or broad Docker cleanup command.
The local single-broker replication factor is 1; this is a development topology,
not a claim of production high availability.

## Topics and proposed application policy

`kafka-up` calls `kafka-topics` idempotently. It creates missing topics and
describes the effective configuration; it does not silently alter existing ones.

| Topic | Partitions | Retention | Byte limit per partition |
| --- | ---: | --- | ---: |
| `gridweaver.telemetry.v1` | 6 | 24 hours | 64 MiB |
| `gridweaver.telemetry.dlq.v1` | 3 | 7 days | 16 MiB |

Both use delete retention, 16 MiB segments, replication factor/minimum ISR 1 and
a 128 KiB Kafka message limit. Telemetry values follow the shared v1 schema; use
**deviceId as the Kafka record key** so one device's events keep partition order.

These are proposed local-development choices for agreement with Harsh:

- Producers use idempotence and `acks=all`; bound blocking/delivery time rather
  than allowing an unlimited application queue. The CLI verification uses a
  10-second block/request limit and a 30-second delivery limit.
- Process each device in order. Commit only after successful handling of all
  earlier records in that partition; guard against stale sequences and duplicate
  event IDs after replay.
- A proposed transient-processing retry policy is at most 3 attempts with
  bounded delays (100 ms, 500 ms, 1 second). After exhaustion, write the failed
  record and error context to the separate DLQ, then commit only if that handoff
  succeeds. If DLQ delivery fails, stop/alert instead of dropping the record.
- The DLQ envelope, application retry implementation, audit persistence and
  restart/state recovery belong to Harsh's backend work. This infrastructure does
  not implement or certify those application behaviours.

Inspect a real application's consumer lag with its actual group name:

```bat
scripts\kafka-lag.cmd -ConsumerGroup gridweaver-state-engine
```

The group name is illustrative until the backend config is agreed.

## What the verification scripts prove

`kafka-smoke` creates a unique, short-retention, one-partition test topic,
produces keyed telemetry values based on the normal fixture, reads them through
Kafka CLI, and verifies count, identity, uniqueness and sequence order. It saves
an actual pass/fail JSON report, including the topic/run identity and elapsed
time, in `benchmarks/results/kafka/smoke-latest.json`.

`kafka-restart-burst` consumes and commits an initial batch, exits that consumer,
produces a burst while its group has no member, verifies the exact lag, restarts a
consumer with the same group and checks the final committed offset/zero lag.
`-RestartBroker` additionally restarts only this project's broker before the
burst, exercising the retained data and offsets. Reports go to
`benchmarks/results/kafka/restart-burst-latest.json`. Test records use one-hour
retention; cleanup is asynchronous and topic metadata remains until a separate
explicit topic deletion. These scripts do not delete topics or user data.

These are **broker/CLI infrastructure checks**, not evidence of the complete
simulator -> Harsh ingestion -> state engine -> browser pipeline. The scripts
report failures and timeouts; they do not convert them into successful results.

## Team dependency check

```bat
pwsh.exe -NoProfile -File scripts\check-team-integration.ps1
```

This probes Harsh's `/api/health` route, the configured `/api/snapshot`
endpoint, a frontend document and TCP port 9000. It writes
`benchmarks/results/integration-latest.json`, preserving
missing services as **pending**. Even when reachability passes, actual state
transitions, browser rendering, audit correctness and sub-second rerouting still
need the real team components and separate end-to-end evidence. URL/path/port
parameters are configurable. `-RequireReady` makes missing dependencies exit
nonzero for a deliberate readiness gate.

## CI

`.github/workflows/yuvraj-ci.yml` builds/tests the Java 21 modules and validates
contracts on Windows and Linux. It parses PowerShell scripts, saves JUnit
reports, and provides an optional manually requested Kafka smoke job. Dependency
installation uses the tracked development requirements file, not a global
machine setup command. Creating this workflow locally does not execute GitHub
Actions or push anything; no workflow has been claimed to pass remotely.

The actions are pinned to verified official commit IDs with readable version
comments. A separate workflow-lint job downloads actionlint **1.7.12** from its
official release, verifies the pinned SHA-256 before extracting the executable,
and checks workflow syntax, expressions and action inputs. Optional ShellCheck
and Pyflakes integrations are disabled in this job; Java tests, contract checks
and PowerShell parsing are separate steps. The same actionlint version was run
locally on Windows, and the exact Linux download/checksum/extraction bootstrap
was checked locally without attempting to execute a Linux binary on Windows.

`build-local.cmd` and `test-all.cmd` locate the root POM/contracts from their own
paths and preserve failing tool exit codes. They require Maven and Python on
PATH; missing tools produce explicit setup errors. `use-pwsh.cmd` also checks
that the selected executable actually starts as PowerShell 7 or newer. None of
these selectors installs software or changes global PATH or execution policy.

## Verified implementation references

- [Apache Kafka 4.1 Docker guide](https://kafka.apache.org/41/getting-started/docker/) documents the official `apache/kafka:4.1.2` image.
- [Apache Kafka 4.1.2 single-node example](https://github.com/apache/kafka/blob/4.1.2/docker/examples/docker-compose-files/single-node/plaintext/docker-compose.yml) grounds KRaft and dual-listener settings.
- [Apache Kafka 4.1.2 image Dockerfile](https://github.com/apache/kafka/blob/4.1.2/docker/jvm/Dockerfile) supplies the writable `/var/lib/kafka/data` volume and CLI locations.
- [Kafka quickstart](https://kafka.apache.org/41/getting-started/quickstart/) documents producer/consumer/topic CLI behaviour.
- CI action tags and their commit IDs were rechecked against the official repositories: [checkout v7.0.1](https://github.com/actions/checkout/tree/v7.0.1), [setup-java v6.3.0](https://github.com/actions/setup-java/tree/v6.3.0), [setup-python v7.1.0](https://github.com/actions/setup-python/tree/v7.1.0), [upload-artifact v7.0.2](https://github.com/actions/upload-artifact/tree/v7.0.2).
- [actionlint 1.7.12 official release](https://github.com/rhysd/actionlint/releases/tag/v1.7.12) supplies the published Windows and Linux archive checksums used for the local check and CI bootstrap.
