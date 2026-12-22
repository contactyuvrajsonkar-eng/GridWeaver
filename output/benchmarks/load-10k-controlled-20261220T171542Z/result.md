# Local socket load result

Status: completed. Profile: 10k. Receiver is a local framing test harness, not Harsh's backend.

Requested: 10000 sockets; 10000 logical devices; 600 measured seconds after all connections are ready; 1 events/device/second. Identity mode: isolated (new device IDs for this load run).

Simulator framesSent: 5954643. Receiver receivedFrames: 5954643. Exact raw count match: True.
Peak receiver sockets: 10000. Simulator measurementMinConnections: 10000.

Requested aggregate frames/second: 10000. Achieved: 9924.20355851617. Missing from nominal frame budget: 45357.
Completed status verifies transport/counts/connections/duration. It does not certify uniform pacing or the requested message rate.

Process resources (working-set RSS measured by the OS, not Java heap):

| Process | Peak RSS MiB | CPU ms | Samples |
| --- | --- | --- | --- |
| simulator | 196.33 | 687656.2 | 4164 |
| receiver | 179.51 | 771187.5 | 4167 |

No server acknowledgments, full JSON Schema validation, state engine, UI latency, or production performance are claimed by this harness. Raw reports retain failures and retry counters. Generator and receiver share the same host.
