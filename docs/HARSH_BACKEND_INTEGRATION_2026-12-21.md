# Simulator integration with Harsh's backend, 21 December 2026

The TCP server logged **20/20 replay events and 12/12 live simulator events**. The three simulated devices each reached a distinct server thread in both live runs. All 32 telemetry events passed the shared schema checks. Backend acceptance and rejection counts remain unavailable.

| Check | Observation |
| --- | --- |
| Spring health | `GET /api/health` returned HTTP 200 with `{"status":"UP"}` on `127.0.0.1:18080`. |
| TCP route | The separate `PlainThreadLineServer` listened on port 9000. The test verified both Java listener PIDs, sent traffic to loopback, and stopped both processes after the run. |
| 20-event fixture | The logger returned all freshly stamped JSON objects in send order, with 7 solar, 7 battery and 6 consumer events. |
| First simulator process | 3 TCP connections, 3 devices, 6/6 events. Server threads 2, 3 and 4 each logged a NORMAL reading at sequence 1 and a STORM reading at sequence 2 for their device. |
| Simulator restart | Same device IDs, 3 TCP connections, 6/6 events. Threads 5, 6 and 7 each logged sequences 35 and 36 in order. The first process had reserved through 34 for each device. Both processes reported zero retries, write errors, or skipped slots. |
| Diagnostic lines | The logger printed the duplicate, stale, unknown-field and malformed lines unchanged. These four extra lines bring the total to 36. |
| State observability | Spring did not start a TCP listener itself. `/api/metrics` and `/api/snapshot` both returned 404. The prototype provides no state transition or application acceptance evidence. |

The isolated DTO check exercised Harsh's compiled `TelemetryEvent` and the Jackson libraries in the Spring Boot JAR. Six of seven battery readings lost their fractional SOC. The parser ignored the unknown field, retained a missing `fault` as `null`, and failed to bind the valid sequence `2147483648`. These results identify contract issues for the next backend integration run.

## Versions and reproduction

The local `YUVRAJ` checkout was at `0da0f42` with simulator changes in the working tree. The tested JAR's SHA-256 was `79141aeb3652b5865d278fff0dacadb3000d18ee51bf2984c492994242aa7df3`. GitHub's `HARSH` branch pointed to `cf9678f`. Its three commits since the built snapshot `6213543` changed only backend notes. [GitHub comparison](https://github.com/contactyuvrajsonkar-eng/GridWeaver/compare/621354358768a017120cd30d8ac977582615d0f1...cf9678fa55fe4f710377237b5883143f15f2feb3)

From the repository root in the prepared Windows checkout, run the following with Java 21, the replay validator dependencies, and the packaged backend and simulator.

```bat
python scripts\test-harsh-integration.py --backend-dir tmp\harsh-integration-6213543\source\backend --backend-ref 621354358768a017120cd30d8ac977582615d0f1
```

The run directory includes the two simulator reports, replay and simulator JSONL captures, TCP server log, isolated parser results and cleanup status. [Machine-readable results](../output/integration/harsh-6213543-20261221T091329Z-08b8ad7c/summary.json)

When Harsh's published Spring service exposes validated ingestion and observable state, the next check is to replay these cases against that service and compare its accepted/rejected counts and device state. The proposed guard for an explicit `FAULT → IDLE` reset can then be verified against its transition audit.
