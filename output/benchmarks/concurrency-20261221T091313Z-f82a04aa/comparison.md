# Concurrency comparison

Measured locally; warmups excluded below. Each run uses a fresh JVM with identical arguments and logical work. A fresh warmup process checks the workload; it does not warm later JVMs.

| Mode | Run | Workers at release | Queued | Throughput tasks/s | p95 completion ms | Peak RSS MiB | CPU ms |
| --- | --- | --- | --- | --- | --- | --- | --- |
| virtual | 1 | 1000 | 0 | 6829.5 | 122.32 | 50.06 | 515.6 |
| platform | 1 | 1000 | 0 | 8593.6 | 115.71 | 112.64 | 1015.6 |
| platform | 2 | 1000 | 0 | 8514.2 | 117.13 | 111.64 | 1031.2 |
| virtual | 2 | 1000 | 0 | 6492.2 | 134.27 | 48.76 | 531.2 |
| virtual | 3 | 1000 | 0 | 7418.6 | 134.16 | 47.96 | 437.5 |
| platform | 3 | 1000 | 0 | 8356.2 | 119.50 | 108.44 | 781.2 |

RSS is process working set, not Java heap. Peak JVM platform thread counts come from ThreadMXBean; virtual-worker counts are instrumented in this workload. Latency includes queue delay after release. Setup and process wall time are also in CSV/raw JSON.

This timed-wait comparison does not prove socket capacity, CPU acceleration, a universal memory improvement, or the 50,000-device storm requirement. Assess both modes from the recorded results; no winner is assumed. OS/process samples and raw worker reports are retained.
