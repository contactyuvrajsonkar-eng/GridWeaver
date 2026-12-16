# GridWeaver: Open Contract Questions (Backend)

Author:  Harsh (Java backend)

Date: 16 December 2026

Contract version under discussion: telemetry v1.0

This file lists items that are **not yet agreed**. Where I have made an assumption, it is marked as an assumption and not as an agreed rule.

## Already agreed (from Yuvraj's review, 15 Dec)

- `deviceType` is exactly `SOLAR`, `BATTERY` or `CONSUMER`.
- TCP framing is UTF-8 JSON Lines: one JSON object per line ending in `\n`. The receiver also accepts `\r\n`.
- `fault` is a required boolean on every event.
- `sequence` is a positive integer per device, starting at 1, with gaps allowed. The first event a receiver sees need not be 1.
- `batteryPowerKw` is required for BATTERY. Positive means discharge, negative means charging, zero means no transfer.
- Measurement fields of other device types are omitted, not sent as null.
- `grid_load` is not part of device telemetry.

## Open questions

| # | Question | Status | My assumption (not agreed) | Needed by |
|---|----------|--------|----------------------------|-----------|
| 1 | What happens to `sequence` when the simulator restarts or a device reconnects? (a) the simulator remembers its last sequence, (b) it restarts from 1 and the backend needs a rule for a new stream, or (c) something else | Asked 15 Dec and 16 Dec, no reply yet | An event with `sequence` less than or equal to the last seen for that device is treated as stale or duplicate | Before socket integration (20 Dec) |
| 2 | What is the formula for the regional `grid_load` percentage? | Open | None. The backend will derive it from aggregated readings and the capacity model | Before Week 2 state rules (21 Dec) |
| 3 | TCP host and port for the simulator connection | Proposed by Yuvraj: 127.0.0.1:9000. Not yet implemented | Host and port are read from configuration, never hard-coded | Before socket integration (20 Dec) |
| 4 | Where does the backend live in the repo? | Not confirmed by Yuvraj | Top-level `backend/` folder (already on my branch) | Now |
| 5 | What are the battery state thresholds (low SOC, high SOC, hysteresis margin) and charge/discharge limits? | Open | Thresholds are configurable, with values to be agreed | Before Week 2 (21 Dec) |
| 6 | How should `batteryPowerKw` be used by the state machine? Does it drive the state, or only confirm it? What if it disagrees with SOC (for example, SOC 100% and charging)? | Open | The backend decides the state from SOC, guards and `fault`. `batteryPowerKw` is validated but is not the only input | Before Week 2 (21 Dec) |
| 7 | What should the backend do with an invalid line: silently drop and count it, or reply to the simulator with an error? | Open | Reject, count it in metrics, and keep the connection open | Before socket integration (20 Dec) |
| 8 | Duplicate `eventId` handling: how long must the backend remember seen IDs? | Open | Decide when duplicate detection is implemented | Week 3 |
| 9 | Durable audit storage for transitions: which storage, retention and restart recovery? | Open | None | Before Week 3 (28 Dec) |

## Technical risks to check

- **Spring Boot 4.2.0 and Spring State Machine compatibility.** My project uses Spring Boot 4.2.0. I have not yet tested whether Spring State Machine works with it. This will be tested in Week 1, and I will report the result. If it fails, the Boot version may need to change.
- **Virtual-thread and socket targets** (10,000 sockets, 50,000+ virtual threads) are targets to measure, not results.

## How to update this file

When an answer is agreed, move it into "Already agreed" with the date and who agreed it, and update the contract examples if needed.