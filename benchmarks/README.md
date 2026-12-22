# Local benchmark and framing tools

Owner: Yuvraj. These tools are independent of Harsh's backend and state engine.
They require Java 21 and use only JDK APIs at runtime. Build/test with:

```cmd
call scripts\use-java21.cmd
mvn.cmd -f benchmarks\pom.xml package
```

The PowerShell runners require **PowerShell 7 (`pwsh.exe`)**. The CMD wrapper
uses `scripts/use-pwsh.cmd` to locate an existing installation. The installed
PowerShell 7 can run local scripts under its existing policy; Windows PowerShell
5.1 (`powershell.exe`) may refuse them under its existing Restricted policy.
The runners do not change execution policies, environment variables, OS port
ranges, firewall settings or other processes. Do not add policy-bypass flags.

## Three separate targets

- **10,000 sockets:** simultaneously established TCP connections, measured at
  both ends for the declared measurement duration and event rate.
- **50,000 live virtual workers:** concurrently existing Java virtual threads,
  proved by the benchmark's gate before release. This is not a socket test.
- **50,000 changed solar devices:** distinct logical devices affected by a
  simulated storm. Devices can be multiplexed over fewer TCP sockets; this
  does not prove 50,000 sockets or browser/state-engine latency.

The existence of tools is not evidence that a target passed. Run the commands
and inspect raw reports before reporting measured results.

## Gated concurrency comparison

```cmd
scripts\run-concurrency-benchmark.cmd -Tasks 50000 -PlatformPool 256 -BlockingMillis 100 -Warmups 1 -Repeats 3
```

The module main is `com.gridweaver.benchmarks.ConcurrencyBenchmark` in
`benchmarks/target/gridweaver-benchmarks-1.0-SNAPSHOT.jar`. One mode runs in each
fresh Java process. The workload performs a fixed timed wait to simulate
blocking I/O; it does not use sockets and does not perform CPU-heavy work.
Both modes have the same task count and wait duration. Virtual workers all
reach a shared gate before release. A platform pool has at most the configured
number of native workers; the rest of its tasks remain queued. It never tries
to allocate 50,000 native threads.

Results report the actual live workers at release, peak live worker counts,
queued tasks, setup duration, throughput, and p50/p95/p99 completion latency
from shared release (including platform queue waiting). A bounded timeout
fails incomplete workloads. JVM heap and platform thread counts are separate
metrics, not RSS. `ThreadMXBean` platform thread counts exclude virtual threads;
virtual workers are counted by workload instrumentation.

The default runner uses `-Xms64m -Xmx768m`, one fresh-process warmup per mode,
and three fresh-process measured repeats, alternating order. A discarded warmup
process checks the workload; it does not warm the JIT of subsequent fresh JVMs.
OS working-set RSS, native process thread counts and CPU time are sampled through `System.Diagnostics.Process`;
the observed OS peak working set is also retained. Raw worker JSON, 50 ms process
samples, environment/JDK/settings, CSV and `comparison.md` are written to a
unique directory under `output/benchmarks`. Inspect those measurements rather
than assuming virtual threads always win or that heap equals process RAM.

## Loopback reference receiver

```cmd
scripts\run-reference-receiver.cmd --host 127.0.0.1 --port 9000 --report output\receiver.json --duration-seconds 30
```

`com.gridweaver.benchmarks.ReferenceTcpReceiver` is a **local framing/load-test
harness**, not a replacement for Harsh's backend. It implements no REST API,
battery decisions, regional balancing, database, Kafka or application state.
Loopback is enforced; the default port is 9000. It handles accepted connections
using virtual threads and reports actual active/peak sockets, accepted/rejected
connections, received bytes, complete framed messages and framing errors.

Frames are UTF-8 objects on separate newline-terminated lines; Windows CRLF is
accepted. Partial TCP reads and multiple frames per read are handled. The
default maximum raw frame length is 65,536 bytes before LF (including a possible
CR), configurable with `--max-frame-bytes`. Buffers start small and grow only
up to this cap; overlong frames are discarded until the next LF. Incomplete EOF
frames, malformed UTF-8 and empty/non-object envelopes count as framing errors.
Device-type counters use lightweight text classification. **This is not full
JSON parsing or JSON Schema validation.** Full contract validation belongs in
separate checks/backend integration; malformed object interiors may pass this
limited harness. Raw retries can produce duplicate received-frame counts.

Reports are refreshed each second. Optional `--ready-file path` signals a bound
listener; `--stop-file path` requests graceful shutdown when that file exists.
`--duration-seconds` and Ctrl+C also close owned sockets and workers. A default
20,000 active-connection cap and bounded frame buffers prevent unbounded growth.

## End-to-end local socket runs

Build the simulator JAR as well, then use a normally permitted PowerShell 7:

```powershell
pwsh.exe -NoProfile -File scripts/run-load-test.ps1 -Profile small -DurationSeconds 5
pwsh.exe -NoProfile -File scripts/run-load-test.ps1 -Profile 10k -DurationSeconds 600 -EventsPerDevicePerSecond 1
pwsh.exe -NoProfile -File scripts/run-load-test.ps1 -Profile storm
```

Defaults: `small` = 100 devices/100 sockets/15 seconds; `10k` = 10,000 devices/
10,000 sockets/600 seconds; `storm` = 50,000 devices/10,000 sockets/60 seconds.
All load profiles explicitly pass `--identity-mode isolated`: each run uses
new device IDs and its own sequence history. The environment report records
this mode, so these samples are not mistaken for a continuing device stream.

Normal simulator TCP operation uses stable device IDs and persists reserved
sequence high-water marks across reconnects and process restarts. A restart
resumes above the durable reservation; unused sequence numbers may be skipped,
but existing devices do not restart from 1. Use that persistent mode for ongoing
backend integration. Isolated load profiles test capacity with fresh devices;
they do not prove persistent restart recovery or the backend's stale-event guard.

Duration starts after the simulator's full-connection barrier. The storm is
triggered halfway through. `-Connections`, `-Devices`, `-DurationSeconds`,
`-EventsPerDevicePerSecond`, `-DeviceType`, `-Scenario`, `-StormFactor`, `-Port`
and `-OutputDirectory` are configurable. Receiver and simulator each default to
`-Xms64m -Xmx512m` and share the same host, so resource competition is disclosed.
High socket counts may encounter client ephemeral-port or OS/resource limits;
the script records failures and does not change OS settings to hide them.

The load runner defaults to 200 connection starts/second. The 20 December
10k run at 1,000 starts/second stopped before measurement. At 200/second all
10,000 clients were ready in 50 seconds. Override with `-ConnectRatePerSecond`
when comparing ramps, and retain startup failures alongside measured runs.

The runner starts only its own child processes, awaits receiver readiness,
samples actual working-set RSS/CPU every 100 ms, lets reads drain after the
simulator finishes, and uses a stop file for graceful receiver shutdown. It
never enumerates or kills unrelated Java/Docker processes. Child-only forced
cleanup is a bounded fallback and is reported as failure when necessary.

Reports include hardware/JDK/load settings, receiver and simulator JSON,
per-process samples, receiver counter samples, sent/received comparison and
`result.md`. Future summaries also report the nominal frame budget, achieved
message rate and missing nominal frames. Completed transport status does not
certify uniform pacing or the requested rate. A clean run requires the requested concurrent sockets throughout
measurement, the declared duration, matching raw frame counts and zero reported
send/retry/framing/rejection errors. `framesSent` proves a completed socket
write, not an acknowledgment. The harness cannot verify battery state, regional
power conservation, Kafka delivery, browser rendering or subsecond UI latency.

## Week 2 benchmark results

| Run | Virtual threads | Platform threads |
| --- | ---: | ---: |
| 50,000 tasks, median peak RAM | 261.17 MiB (50,000 live workers) | 74.72 MiB (256 live workers) |
| 1,000 tasks, median peak RAM | 48.76 MiB (1,000 live workers) | 111.64 MiB (1,000 live workers) |

In the first run, the platform pool queued 49,744 tasks. In the second run,
both modes had 1,000 live workers and no queued tasks. Virtual threads used
less RAM in that equal-worker comparison.

[50,000-task report](../output/benchmarks/concurrency-20261218T062656Z-dbb8c1bb/comparison.md)
· [1,000-worker report](../output/benchmarks/concurrency-20261221T091313Z-f82a04aa/comparison.md)