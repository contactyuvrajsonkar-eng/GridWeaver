# Local socket load result

Status: completed. Profile: storm. Receiver is a local framing test harness, not Harsh's backend.

Requested: 1000 sockets; 50000 logical devices; 30 measured seconds after all connections are ready; 1 events/device/second. Identity mode: isolated (new device IDs for this load run).

Simulator framesSent: 1500000. Receiver receivedFrames: 1500000. Exact raw count match: True.
Peak receiver sockets: 1000. Simulator measurementMinConnections: 1000.

Requested aggregate frames/second: 50000. Achieved: 49973.4902294814. Missing from nominal frame budget: 0.
Completed status verifies transport/counts/connections/duration. It does not certify uniform pacing or the requested message rate.

Process resources (working-set RSS measured by the OS, not Java heap):

| Process | Peak RSS MiB | CPU ms | Samples |
| --- | --- | --- | --- |
| simulator | 151.00 | 47718.8 | 304 |
| receiver | 118.34 | 36593.8 | 312 |

No server acknowledgments, full JSON Schema validation, state engine, UI latency, or production performance are claimed by this harness. Raw reports retain failures and retry counters. Generator and receiver share the same host.
