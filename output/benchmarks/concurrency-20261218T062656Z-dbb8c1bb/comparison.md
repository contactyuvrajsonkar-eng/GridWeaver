# Concurrency comparison

Measured locally; warmups excluded below. Each run uses a fresh JVM with identical arguments and logical work. A fresh warmup process checks the workload; it does not warm later JVMs.

| Mode | Run | Workers at release | Queued | Throughput tasks/s | p95 completion ms | Peak RSS MiB | CPU ms |
| --- | --- | --- | --- | --- | --- | --- | --- |
| virtual | 1 | 50000 | 0 | 5122.8 | 9186.97 | 192.98 | 14640.6 |
| platform | 1 | 256 | 49744 | 2369.4 | 20057.06 | 73.55 | 1796.9 |
| platform | 2 | 256 | 49744 | 2393.4 | 19855.88 | 74.72 | 1656.2 |
| virtual | 2 | 50000 | 0 | 53772.0 | 926.29 | 261.17 | 4812.5 |
| virtual | 3 | 50000 | 0 | 95953.4 | 516.52 | 270.39 | 4187.5 |
| platform | 3 | 256 | 49744 | 2405.2 | 19843.79 | 84.79 | 1984.4 |

RSS is process working set, not Java heap. Peak JVM platform thread counts come from ThreadMXBean; virtual-worker counts are instrumented in this workload. Latency includes queue delay after release. Setup and process wall time are also in CSV/raw JSON.

This timed-wait comparison does not prove socket capacity, CPU acceleration, a universal memory improvement, or the 50,000-device storm requirement. Assess both modes from the recorded results; no winner is assumed. OS/process samples and raw worker reports are retained.
