# Backend integration diagnostics

Owner: Yuvraj. These diagnostics inspect the actual built Harsh backend without
editing its source or changing the active branch.

- `BackendTelemetryProbe.java` binds supplied JSON text to the actual backend
  DTO using the same unconfigured `ObjectMapper` as its `ParseDemo`. It reports
  parsed fields or errors as JSONL. It is an isolated compatibility probe, not a
  replacement ingestion service or proof of backend acceptance.
- `../scripts/test-harsh-integration.py` starts the actual Spring application
  and separate line-server prototype, checks listener ownership, sends the
  twenty-event replay, runs two persistent normal/storm simulator processes,
  captures diagnostic lines, compiles/runs the DTO probe against the exact
  backend dependencies and stops only its own children.

See [the 21 December integration result](../docs/HARSH_BACKEND_INTEGRATION_2026-12-21.md)
for source versions, reproduction, evidence and backend blockers. The current
runner is designed for HARSH `6213543`'s separate TCP prototype. Full validation,
metrics/state and UI checks must be added against the actual later APIs.
