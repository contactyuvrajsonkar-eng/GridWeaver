## For Testing Simulator

The problem i faced:
- maven was not installed 
- python was not installed

Solved:
- downloaded apache-maven-3.10.3 
- installed python 3.12.10


## Tested Yuvraj Simulator 👍✅

- Successfully built the simulator using Maven (BUILD SUCCESS).
- Started PlainThreadLineServer on port 9000.
- Executed python scripts\replay-telemetry.py.
- Confirmed that telemetry JSON messages appeared in Eclipse Console.
- TCP communication between the simulator replay script and Java server worked successfully.

## Eclipse Console Output:
```
Client connected from port/127.0.0.1:57884
[Thread-0] received:{"schemaVersion":"1.0","eventId":"148de94a-15b5-48eb-8aed-4e586ef16359","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d0","regionId":"zone-a","deviceType":"SOLAR","sequence":1,"observedAt":"2026-12-20T13:14:40.425Z","fault":false,"scenario":"NORMAL","generationKw":5.0}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"ada79944-0d5c-417d-a2d8-88c2426a5ecf","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d1","regionId":"zone-a","deviceType":"BATTERY","sequence":1,"observedAt":"2026-12-20T13:14:40.680Z","fault":false,"scenario":"NORMAL","batterySocPct":55.5,"batteryPowerKw":-1.5}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"c40b5aba-980b-46a0-99c2-65fde445ce9a","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d2","regionId":"zone-a","deviceType":"CONSUMER","sequence":1,"observedAt":"2026-12-20T13:14:40.931Z","fault":false,"scenario":"NORMAL","demandKw":3.0}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"833bb344-3303-4d13-89c1-756e38e8e87d","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d0","regionId":"zone-a","deviceType":"SOLAR","sequence":2,"observedAt":"2026-12-20T13:14:41.183Z","fault":false,"scenario":"NORMAL","generationKw":5.0}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"fc0994e1-ae52-4711-8340-169ceba3e60c","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d1","regionId":"zone-a","deviceType":"BATTERY","sequence":2,"observedAt":"2026-12-20T13:14:41.434Z","fault":false,"scenario":"NORMAL","batterySocPct":55.75,"batteryPowerKw":-1.5}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"1843f28d-9386-4586-bfa9-3af1a2ce7593","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d2","regionId":"zone-a","deviceType":"CONSUMER","sequence":2,"observedAt":"2026-12-20T13:14:41.685Z","fault":false,"scenario":"NORMAL","demandKw":3.0}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"0b31340a-9d64-45b5-9bf1-8e33a6417b48","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d0","regionId":"zone-a","deviceType":"SOLAR","sequence":3,"observedAt":"2026-12-20T13:14:41.936Z","fault":false,"scenario":"NORMAL","generationKw":5.0}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"99cdafa7-1155-495e-8984-b912e07c4876","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d1","regionId":"zone-a","deviceType":"BATTERY","sequence":3,"observedAt":"2026-12-20T13:14:42.187Z","fault":false,"scenario":"NORMAL","batterySocPct":56.0,"batteryPowerKw":-1.5}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"d770160d-6c0b-4b7f-b850-6a274457bdb3","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d2","regionId":"zone-a","deviceType":"CONSUMER","sequence":3,"observedAt":"2026-12-20T13:14:42.438Z","fault":false,"scenario":"NORMAL","demandKw":3.0}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"edc51249-f745-41bd-80c6-f41351d93663","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d0","regionId":"zone-a","deviceType":"SOLAR","sequence":4,"observedAt":"2026-12-20T13:14:42.688Z","fault":false,"scenario":"STORM","generationKw":0.5}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"5bb3ed73-37f0-45cd-9a8c-da1c17a5a2b5","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d1","regionId":"zone-a","deviceType":"BATTERY","sequence":4,"observedAt":"2026-12-20T13:14:42.939Z","fault":false,"scenario":"STORM","batterySocPct":55.875,"batteryPowerKw":2.0}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"4c94f95a-d86e-43dc-bfb7-90e5dc059c35","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d2","regionId":"zone-a","deviceType":"CONSUMER","sequence":4,"observedAt":"2026-12-20T13:14:43.191Z","fault":false,"scenario":"STORM","demandKw":3.0}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"480bd1a6-5e2d-446f-a16c-2ee42f972830","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d0","regionId":"zone-a","deviceType":"SOLAR","sequence":5,"observedAt":"2026-12-20T13:14:43.442Z","fault":false,"scenario":"STORM","generationKw":0.5}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"592f2135-b1c0-43ff-a1ac-810c5756e02f","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d1","regionId":"zone-a","deviceType":"BATTERY","sequence":5,"observedAt":"2026-12-20T13:14:43.693Z","fault":false,"scenario":"STORM","batterySocPct":55.75,"batteryPowerKw":2.0}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"c22b84d3-bb6d-4c84-9350-418865d2d89b","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d2","regionId":"zone-a","deviceType":"CONSUMER","sequence":5,"observedAt":"2026-12-20T13:14:43.944Z","fault":false,"scenario":"STORM","demandKw":3.0}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"18fc5bb6-0cb3-40f6-b45b-e179e72f2e1f","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d0","regionId":"zone-a","deviceType":"SOLAR","sequence":6,"observedAt":"2026-12-20T13:14:44.195Z","fault":false,"scenario":"STORM","generationKw":0.5}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"5af29510-ae47-4056-9bf3-11c212899412","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d1","regionId":"zone-a","deviceType":"BATTERY","sequence":6,"observedAt":"2026-12-20T13:14:44.446Z","fault":false,"scenario":"STORM","batterySocPct":55.625,"batteryPowerKw":2.0}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"acc5d50b-f1d6-4204-a813-fd44e098fea4","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d2","regionId":"zone-a","deviceType":"CONSUMER","sequence":6,"observedAt":"2026-12-20T13:14:44.699Z","fault":false,"scenario":"STORM","demandKw":3.0}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"255b8313-beb1-40f9-9c17-5b1034e19ef7","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d0","regionId":"zone-a","deviceType":"SOLAR","sequence":7,"observedAt":"2026-12-20T13:14:44.950Z","fault":false,"scenario":"STORM","generationKw":0.5}
[Thread-0] received:{"schemaVersion":"1.0","eventId":"e5ae69a7-d25a-4cee-a436-e23cb6cb8274","deviceId":"replay-9e41eeb5acc34e6bb1f0dbfd5012d49c-d1","regionId":"zone-a","deviceType":"BATTERY","sequence":7,"observedAt":"2026-12-20T13:14:45.201Z","fault":false,"scenario":"STORM","batterySocPct":55.5,"batteryPowerKw":2.0}
[Thread-0] is disconnected
```
## Java TCP Simulator Integration Test

- Built the simulator successfully using Maven.
- Started PlainThreadLineServer on port 9000.
- Ran the Java TCP simulator with 3 devices and 3 connections.
- Test duration: 15 seconds.
- Total frames sent: 45.
- Failed frames: 0.
- Successful connections: 3.
- Java virtual threads created: 3.
- Confirmed telemetry messages appeared in Eclipse Console.
- Simulator report status: COMPLETED.

Note:
Successful socket writes confirm TCP message transmission,
not backend validation or database storage.