# IoT simulator

Owner: Yuvraj.

This Java 21 module generates telemetry matching the shared
[v1 schema](../contracts/telemetry-v1.schema.json). It has no runtime library
dependencies. The default mode prints two local solar samples; explicit TCP mode
opens paced, long-lived client sockets and sends configurable SOLAR, BATTERY and
CONSUMER loads. It does not implement Harsh's backend state machine or ingestion
server. No capacity result is implied by a supported command-line limit.

## 1. Check your branch and Java in CMD

From the GridWeaver repository root:

```bat
git branch --show-current
call scripts\use-java21.cmd
java -version
mvn -version
```

For Yuvraj the branch must be `YUVRAJ`. Java and Maven must both use Java 21.
The Git command ends with `--show-current`, with no trailing period.
The `.cmd` helper selects Java in the current CMD process. A `.ps1` helper must
instead be dot-sourced inside PowerShell; see the
[GitHub build and replay quickstart](../docs/SIMULATOR_GITHUB_QUICKSTART.md).

## 2. Print both events

```bat
scripts\run-simulator.cmd
```

The launcher automatically selects the local Java 21 JDK, compiles all main Java
sources through an argument file and runs the program. Sample mode writes exactly one UTF-8 JSON
object per line to stdout, with no explanatory banner mixed into the data.

| Event | Device / region | Sequence | Generation | Fault |
| --- | --- | --- | --- | --- |
| NORMAL | solar-0001 / zone-a | 1 | 5.0 kW | false |
| STORM | solar-0001 / zone-a | 2 | 0.5 kW | false |

The storm is a 90% generation drop on the same solar node; it is not a hardware
fault. The optional `scenario` field is a simulator annotation. Backend decisions
must use measurements and state guards, not the annotation alone.

Each run creates fresh UUID event IDs and current UTC timestamps. Sequences 1/2
are the two sample steps and reset on each invocation; these are independent
local samples, not a persistent device stream. For a device stream sent to a
backend, use ordinary persistent TCP mode instead of repeatedly ingesting these
independent console samples as the same device.

## 3. Run individual scenarios or save JSONL

```bat
scripts\run-simulator.cmd --scenario normal
scripts\run-simulator.cmd --scenario storm
scripts\run-simulator.cmd --scenario both
scripts\run-simulator.cmd --device-type mixed
scripts\run-simulator.cmd --help
scripts\run-simulator.cmd > simulator\target\sample-events.jsonl
```

Scenario values are case-insensitive. Unsupported/incomplete arguments return
exit code 2, print usage to stderr and emit no telemetry. `--help` prints help
instead of JSON. The launcher creates `target` before a normal run; when saving
output on a fresh checkout, run the launcher once before using that redirection.

## 4. Run the tests and optionally build a JAR

```bat
scripts\test-simulator.cmd
mvn -f simulator\pom.xml package
java -jar simulator\target\gridweaver-simulator-0.1.0-SNAPSHOT.jar --scenario both
```

The test wrapper selects Java 21 and runs Maven/JUnit tests. JUnit is test-only;
the simulator itself requires only the JDK. The first Maven build on another
machine may download build plugins and test dependencies.

## 5. Files to read

- [SolarTelemetryEvent.java](src/main/java/com/gridweaver/simulator/SolarTelemetryEvent.java): typed solar event, validation and a fixed-format JSON writer.
- [SimulatorMain.java](src/main/java/com/gridweaver/simulator/SimulatorMain.java): scenario selection, fresh event identity/time and JSONL output.
- [Contract documentation](../contracts/README.md): shared fields, units and agreed transport rules; latest replay/handoff notes.
- [Normal example](../contracts/examples/normal.json) and [storm example](../contracts/examples/storm.json): readable static examples; IDs/times differ from live CLI output.

## 6. Send TCP telemetry to a running receiver

Start a compatible TCP ingestion receiver first, then run from CMD:

```bat
scripts\run-simulator.cmd --mode tcp --host 127.0.0.1 --port 9000 --devices 12 --connections 3 --device-type mixed --events-per-device-per-second 2 --duration-seconds 10 --scenario both --storm-after-seconds 5 --storm-factor 0.1 --report simulator\target\reports\small-mixed.json
```

The client default `127.0.0.1:9000` is configurable. It does not establish that a
particular backend already listens there. The proposed transport is plain UTF-8
JSON Lines: **one complete JSON object followed by one LF byte per frame**, with
no outer array and no multiline pretty printing. Agree framing and endpoint
configuration with Harsh before connecting to his application.

TCP mode writes progress and the final status to **stderr** and leaves **stdout
empty**. `--report` is required so the run leaves machine-readable evidence.
Parent directories are created; an existing file at that exact report path is
replaced. Use a distinct path for each run you want to retain. Help is available
without connecting; malformed/duplicate options return exit code 2 before a run.

| Option | Default / limits |
| --- | --- |
| `--mode` | `sample`; opt into `tcp` explicitly. |
| `--host`, `--port` | `127.0.0.1`, `9000`; TCP port 1-65535. |
| `--devices` | 100; 1-50000 devices. |
| `--connections` | min(devices, 100); 1-10000 sockets, never more than devices. |
| `--device-type` | TCP: `mixed`; sample: `solar`. Also `solar`, `battery`, `consumer`. |
| `--events-per-device-per-second` | 1; finite 0.01-1000. Per-device upper pacing target, not total throughput. |
| `--duration-seconds` | 10; finite 0.05-86400. Measurement begins after the connection barrier. |
| `--scenario` | `both`; also `normal` or `storm`. Values are case-insensitive. |
| `--storm-after-seconds` | Half the measurement duration; 0 through duration. Used only with `both`. |
| `--storm-factor` | 0.1; 0-1 multiplier of normal solar generation. |
| `--connect-rate-per-second` | 1000; finite 0.1-50000, pacing initial connection starts. |
| `--connect-timeout-ms` | 3000; 1-60000 for each connect attempt. |
| `--startup-timeout-seconds` | 120; 0.05-3600, including DNS, connection ramp and initial retries. |
| `--write-timeout-ms` | 5000; 1-60000. The controller closes this run's stuck socket to unblock its writer. |
| `--reconnect-attempts` | 2; 0-20 retry attempts after the initial attempt. |
| `--retry-delay-ms` | 100; 0-60000 between retries. |
| `--report` | Required in TCP mode; output JSON report path. |
| `--identity-mode` | TCP default `persistent`: stable device IDs and durable sequences. Explicit `isolated` uses new IDs for each benchmark run. |
| `--device-prefix` | `sim`; 1-40 ASCII letters/digits/`_`/`-`, starting with a letter/digit. Persistent IDs are `<prefix>-d<index>`. |
| `--state-dir` | `<project>/.tools/simulator-state`; persistent identity state, excluded from Git. |

Ensure startup timeout exceeds the planned ramp `(connections-1)/connect-rate`
plus realistic connection/retry time. A startup failure produces a FAILED report
without pretending that a smaller connection count passed the target.

## 7. Device identity, sequencing and storm semantics

Ordinary TCP mode uses **stable physical device IDs and durable per-device
sequences**. With defaults, devices are `sim-d0`, `sim-d1`, and so on. Restart
with the same prefix, device-type configuration and state directory: the next
sequence is above the previous run's entire reserved range, including any values
left unused by a normal stop or process crash. A sequence jump is intentional;
consumers must accept increasing values with gaps instead of requiring `last+1`.

Only explicit `--identity-mode isolated` creates a fresh UUID-derived device
prefix each run. Use it for repeatable benchmarks and temporary independent
loads, not to simulate restarting the same physical device.

Devices have exactly one connection worker owner and strictly increasing per-device sequences. More
devices than sockets are multiplexed on those sockets. For example, 50000 devices
over 1000 connections means 50 devices per worker, **not 50000 concurrent sockets**.
One Java 21 virtual thread owns each connection; this does not claim 50000 live
virtual threads when only 1000 connection workers are configured.

Every new event gets a fresh UUID and current UTC observation time. A retry sends
the same bytes, preserving event ID, sequence and timestamp; reconnecting does
not restart device sequences or normal/storm history. Retrying an ambiguous TCP
write can duplicate an event, so receivers must deduplicate by event ID. Separate
CLI invocations in isolated mode use separate device identities. Persistent mode retains the
identity and advances its durable high water. Event UUIDs remain fresh in both modes.

### Durable reservation and state safety

Before opening sockets or emitting events, the producer acquires an exclusive
file lock for its prefix and reserves a sequence range for every requested
device. The range covers the bounded run at its actual rounded pacing period,
plus 32 safety slots. Both the high-water snapshot and its guard are written to
same-directory temporary files, forced to storage (`FileChannel.force(true)`),
then atomically replaced. No event-level fsync or disk update occurs in the hot
path. A per-device guard prevents emission outside the reserved range.

The namespace has four files: `<prefix>.identity` (immutable namespace UUID and
device-type mapping), `<prefix>.state` (checksummed high water), `<prefix>.guard`
(matching high-water copy) and `<prefix>.lock` (producer ownership). The lock is
held throughout active generation and worker cleanup. A concurrent process using
the same namespace is rejected. Reconnects retain each device's sequence and retry
the same event bytes. The state directory may contain several independent prefixes.

Missing, corrupt, unsupported, mismatched or overflowing existing state fails
closed before telemetry is sent. A process crash **between** the two atomic
snapshot replacements leaves a mismatch; the next invocation deliberately
refuses it rather than repairing/resetting automatically. A crash after both
reservations commit skips the unused range on restart, even if the process never
closed its lock normally. Atomic-move support is required. File fsync and atomic
replacement cover process-crash safety; storage/controller behavior during a
power loss is an additional platform guarantee, not one this client can promise.

**Never delete, edit or roll back identity files, including the lock file, to
reset a producer.** Do not change the state directory for an existing physical
identity. A surviving marker/guard detects a missing or rolled-back individual
snapshot, but a coordinated deletion or rollback of **all** local identity
metadata is indistinguishable from first creation without an external monotonic
anchor. This tool has no such external service and does not claim full-store
rollback protection. Preserve the directory and backups in sequence order. If
state is damaged or lost, keep the evidence and coordinate a genuinely new
device prefix or recovery with the backend owner; there is no automatic reset flag.

A genuinely new namespace/device starts at 1. Growing the device count adds new
devices while preserving existing high water; temporarily reducing the count
does not erase the other devices. Changing the namespace's device-type mapping
is refused because it would redefine the same physical IDs. Connection count,
rate, duration and scenarios can change without resetting identity.

The CMD launcher supplies `-Dgridweaver.root=<repository>` so the default state
directory remains stable when launched from another working directory. For a
direct JAR invocation, run from the repository root, pass that JVM property, or
give an absolute `--state-dir`. An explicitly relative `--state-dir` follows the
caller's working directory. The two-event sample mode remains independent and
does not touch persistent state.

SOLAR sends nonnegative `generationKw`: 5.0 normally and 5.0 multiplied by the
storm factor during a storm. CONSUMER sends nonnegative `demandKw` of 3.0. BATTERY
sends `batterySocPct` 60.0 and mock measured `batteryPowerKw` -1.0 (charging) during
normal and +2.0 (discharging) during storm. These are deterministic mock readings,
not a battery controller or physical energy simulation. Each type emits only its
own power fields. `fault` remains false: storm does not itself mean hardware fault.

`--scenario normal` never switches; `storm` starts storm immediately; `both`
switches using monotonic elapsed measurement time. All device types retain their
sequences across that switch. The `scenario` field remains a simulation label;
backend operational decisions should use telemetry and the agreed state rules.

## 8. Connection barrier, pacing and cleanup

The run establishes and holds **all requested client TCP connections before
releasing the measurement barrier**. Connection setup time is separately
reported. The requested measurement duration then starts, so a 600-second run
does not spend part of those 600 seconds merely opening sockets. This is a client
TCP handshake barrier, not a backend application acknowledgment.

Workers generate their owned devices once per paced tick and write serially to
their connection. There is no unbounded event queue and no catch-up burst when a
worker falls behind. Overdue ticks that never generated an event are counted as
`skippedScheduleSlots`; every generated event is accounted as sent, failed or
pending. A rate setting is a maximum pacing target, not a guarantee. Backpressure
reduces observed throughput rather than allocating an unlimited backlog.

The final schedule ledger is derived from the monotonic measurement window,
not just from occasions when a worker wakes up again. It therefore includes
missed slots during a stall that extends past the deadline and unattempted
devices in a partial final round. No catch-up queue is created. The pacing
period is the integer nanosecond period used by the worker; tick zero is due at
measurement start and only ticks strictly before the window end are eligible.
Idle waits check for cancellation at least once per second, avoiding a 50 ms
timer wakeup on every idle connection while retaining bounded shutdown.

Connection attempts have finite timeouts/retries; writes have a controller
watchdog. The measurement deadline prevents new events, allows at most a bounded
five-second drain, then closes only this run's sockets and interrupts its virtual
workers. Ctrl-C requests the same owned-resource cleanup and an INTERRUPTED
report through a JVM shutdown hook. A forced process kill or power loss cannot
guarantee a report or graceful cleanup.

## 9. Read the run report correctly

The report records `status`, `runId`, `devicePrefix`, complete `config`, UTC
timestamps, `startupElapsedSeconds`, `measurementElapsedSeconds` and total
`elapsedSeconds`. Important counts include:

- `requestedConnections`, `connectedBeforeMeasurement`, `peakConnections`,
  `measurementMinConnections`, `successfulConnects`, `connectAttempts`,
  `connectFailures`, `reconnects`, `virtualWorkersCreated` and `peakVirtualWorkers`.
- `framesSubmitted`, `framesSent`, `framesFailed`, `framesRetried`, `framesPending`,
  `sendErrors`, `writeTimeouts`, `bytesSent` and `skippedScheduleSlots`.
- Report schema **1.1** adds `plannedScheduleSlots`, `eligibleScheduleSlots`,
  `unreachedScheduleSlots` and `scheduleAccountingComplete`. Their final identities
  are `planned = eligible + unreached`, `eligible = submitted + skipped`, and
  `submitted = sent + failed + pending`. A completed measurement has no unreached
  future slots; an early abort separates those future slots from eligible slots
  that were skipped. `overdueSlotsObservedDuringRun` is only a diagnostic subset
  observed by resumed workers, not the final skipped total.
- `normalFramesSent`, `stormFramesSent`, `distinctStormDevicesSent`,
  `stormSolarDevicesSent`, `firstStormWriteAt` and `allStormDevicesSentAt`.
- `identityMode`, `devicePrefix`, `stateDirectory`, `reservationStrategy` and
  `identityReservation` describe the namespace, reservation generation and
  first/reserved-through bounds. `sentSequenceMin`/`sentSequenceMax` are observed
  successful-write sequence extrema, useful for a single-device restart proof.
- `runtime` contains the actual Java/vendor/VM/OS/CPU count, maximum heap, sampled
  peak heap and process CPU nanoseconds where the JDK exposes them. RSS is null
  because a portable JDK API does not expose it; heap is not mislabeled as RSS.

`framesSent` means the client's socket write returned successfully, **not** that
Kafka, a state machine, database or browser processed the event. Compare with an
independent receiver's actual counts before claiming end-to-end delivery.
`activeConnectionsAtEnd` is after cleanup and is normally zero. The minimum
connection metric excludes planned cleanup at the measurement boundary.
`distinctStormDevicesSent` counts each device once after its first successful
storm write. Client write timestamps/spread do not prove sub-second map latency.

`measurementElapsedSeconds` retains the actual observed elapsed duration, even
when host suspension or scheduling delay makes the controller resume after its
deadline. `measurementWindowSeconds` caps only the schedule eligibility window;
`measurementDeadlineOvershootSeconds` exposes that delay instead of hiding it.
For example, 10000 devices at a one-second period for 600 seconds have 6000000
planned slots. If 5256254 frames were submitted and all were sent, the complete
ledger has 743746 skipped slots, even if no worker resumes to count the terminal
misses. Older report schema 1.0 counted only misses observed during worker
resumption and can undercount terminal stalls; retain those raw historical
reports and do not use their skipped counter as a complete ledger.

`scheduleAccountingComplete` means the recorded ledger balances and has no
pending generated frames. It does not prove the requested rate was achieved or
that a run completed successfully. Compare skipped/failed frames, actual runtime
and independent receiver counts as well as the overall status.

Normal success is `COMPLETED` with exit code 0. Startup/runtime failures return 1
and `FAILED`; an otherwise finished run with unsent generated frames is
`COMPLETED_WITH_ERRORS`/1. Interruptions use `INTERRUPTED`/130 where the process
can return normally. Error samples are capped at 16 to keep diagnostics bounded.

## 10. Reproducible load profiles (targets, not recorded results)

These require an independently running compatible receiver with capacity for the
requested sockets and traffic. Start small and check receiver counts before a
large run. Use different report names for repeated measurements.

```bat
rem Ten thousand concurrent connections held for a full 600-second measurement.
scripts\run-simulator.cmd --mode tcp --identity-mode isolated --devices 10000 --connections 10000 --device-type solar --events-per-device-per-second 1 --duration-seconds 600 --scenario normal --connect-rate-per-second 200 --startup-timeout-seconds 120 --report simulator\target\reports\10k-connections-600s.json

rem Fifty thousand distinct solar nodes over one thousand sockets, then a storm.
scripts\run-simulator.cmd --mode tcp --identity-mode isolated --devices 50000 --connections 1000 --device-type solar --events-per-device-per-second 1 --duration-seconds 30 --scenario both --storm-after-seconds 10 --storm-factor 0.1 --report simulator\target\reports\50k-solar-storm.json
```

The launcher defaults to `-Xms64m -Xmx512m`; override explicitly in the current CMD
process if necessary using `set "GRIDWEAVER_JAVA_OPTS=-Xms64m -Xmx768m"`. Tests use
a bounded 512 MiB fork. Record overrides with benchmark evidence. Observe OS
client-port, descriptor/handle, CPU and memory limits, and separate generator and
receiver where possible. A smaller successful run does not prove the larger one.

## 11. Prove an ordinary restart

Against a running compatible local receiver, execute two separate invocations
with the same namespace. On an existing namespace the first value may already
be above 1; do not delete state to force a particular starting value.

```bat
scripts\run-simulator.cmd --mode tcp --device-prefix restart-demo --devices 1 --connections 1 --device-type solar --scenario normal --duration-seconds 1 --events-per-device-per-second 2 --report simulator\target\reports\restart-first.json
scripts\run-simulator.cmd --mode tcp --device-prefix restart-demo --devices 1 --connections 1 --device-type solar --scenario normal --duration-seconds 1 --events-per-device-per-second 2 --report simulator\target\reports\restart-second.json
```

Both reports must have `identityMode=persistent`, the same `devicePrefix`, and
successful sent frames. The second `sentSequenceMin` must exceed both the first
`sentSequenceMax` and its `identityReservation.reservedThroughMax`. The actual
wire device ID remains `restart-demo-d0`; only the process/run/event UUIDs change.

## 12. Verification scope

The original nine sample/model tests remain. Additional JUnit tests run a tiny
in-process loopback collector to check JSONL framing, mixed device fields,
per-device ownership/sequences, storm switching, reconnect continuity, independent
run identities, refused-connection failure reports and argument rejection. These
small tests prove behavior, not the advertised load targets. Durability tests
also launch a child JVM that reserves a range then calls `Runtime.halt`, verify
restart skips it, reject concurrent-process ownership, and fail closed on
missing/corrupt/rolled-back or partially committed snapshots and sequence overflow.
Schedule tests cover exact deadline boundaries, early aborts, long counters and
the historical terminal-stall accounting gap. A loopback test deliberately stalls
generation beyond the deadline and verifies that no late catch-up frame reaches
the wire while all planned slots remain accounted for. The typed event writer
uses validated identifiers/UUIDs/timestamps and avoids a per-event map; it does
not bypass model validation. These source changes make no claim about lower RSS
or achieved throughput. Large-scale and receiver-side evidence must be produced
by actual benchmark runs.
