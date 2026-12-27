# Metrics Notes

The `rejected` field represents the total number of rejected telemetry events.

The following counters explain the reasons for rejection:

- `malformedJson`
- `validationFailed`
- `oversized`
- `invalidUtf8`
- `stale`

The total rejected count is the sum of these reason counters.

Do not add the reason counters to `rejected`, as this would double-count rejected events.