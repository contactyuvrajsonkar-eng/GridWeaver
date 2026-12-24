## Questions i solved

## I. What is the difference between a platform thread and a virtual thread?

| Feature | Platform Thread | Virtual Thread |
|---------|-----------------|----------------|
|Managed by| OS|JVM|
|OS thread Mapping|one to one|one to many|
|Resource Cost|Relatively Higher|Relatively Lower|
|Suitable for|General Workloads| High-concurrency I/O Workloads|
|Blocking|Occupies its OS Thread|Often Releases Carrier Thread|



## II. What happens to a virtual thread when it waits for socket data?
When a virtual thread waits for socket data, Java can unmount it from its carrier thread, allowing the carrier thread to execute another virtual thread.


## III. Why won't virtual threads help with a heavy calculation?
Virtual threads improves how application manage concurrency.They don't increase our CPU processing power.For CPU intensive work the number of available CPU core is the limiting factor. 

## IV. In the restaurant analogy, what are the waiters, and what is a carrier thread?
Imagine a restaurant:
Virtual threads:
- 10 waiters.
- Many customer orders are managed.
- When one order is waiting for food preparation, the waiter can move on to another order.
-carrier thread is a platform where virtual threads get executed

## 5.Why doesn't "50,000 virtual threads" prove "50,000 sockets"?
1. Virtual threads represent concurrent tasks, not necessarily socket connections.
2. A virtual thread may perform multiple operations or no socket operations at all.
3. A single socket connection can be handled by different tasks over time.
4. Socket connections also depend on OS limits, network resources, and application design.
5. Therefore, 50,000 virtual threads do not automatically mean 50,000 sockets.




---
# Day 10 – Virtual Threads: Prove It and Measure

## 1. Objective

Test the GridWeaver TCP backend using Java 21 virtual threads with increasing numbers of client connections.

The goal was to observe successful connections, telemetry processing, errors and approximate Java memory usage.

## 2. Test Environment

- Processor: 13th Gen Intel(R) Core(TM) i7-13620H
- Installed RAM: 16 GB
- Java version: 21.0.13.0.3 LTS
- Backend: GridWeaver TCP server
- Simulator: GridWeaver TCP simulator
- Host: 127.0.0.1
- Port: 9000
- Test duration: 15 seconds per run

## 3. Test Results

| Test | Connections | Frames Sent | Frames Parsed | Rejected |
|---|---:|---:|---:|---:|
| Baseline | 3 | 45 | 45 | 0 |
| Scale 1 | 100 | 1,500 | 1,500 | 0 |
| Scale 2 | 500 | 7,500 | 7,500 | 0 |
| Scale 3 | 1,000 | 15,000 | 22,500* | 0 |

*The backend was kept running between the 500- and 1,000-connection tests. The parsed count of 22,500 was cumulative; the increase from the previous 7,500 checkpoint was 15,000.*

## 4. Memory Observations

Memory was observed manually through Windows Task Manager.

| Test | Before Test | During Test |
|---|---:|---:|
| 500 connections | 48.3 MB | 121.2 MB |
| 1,000 connections | 121.1 MB | 172.3 MB |

Note: These are approximate observations, not formal benchmarks or exact peak-memory measurements.

## 5. Errors and Rejections

- No rejected frames were observed.
- No oversized frames were observed.
- No simulator errors were reported in the recorded results.
- All requested test runs completed.

## 6. Key Observations

1. The server successfully handled tests with 3, 100, 500 and 1,000 client connections.
2. The virtual-thread implementation continued processing telemetry as the number of connections increased.
3. The 1,000-connection test processed an additional 15,000 frames according to the backend counter difference.
4. Java memory usage increased during the higher-connection tests.
5. These tests demonstrate the observed results on this machine, not the maximum connection capacity of the server.

## 7. Conclusion

The GridWeaver TCP backend successfully completed the tested workloads up to 1,000 client connections using Java virtual threads.

No rejected or oversized frames were observed in the recorded tests.

The results provide practical evidence that the virtual-thread implementation handled the tested workload successfully. Further testing would be required to determine the system's actual capacity and performance limits.