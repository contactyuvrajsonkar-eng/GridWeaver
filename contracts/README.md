# Shared telemetry contract

**Status: core telemetry fields/framing and decision-reply points 1-9 are accepted
in Harsh's messages supplied by Yuvraj.** Contract owners
are Yuvraj and Harsh; consumers include the simulator, backend, Varun's map and
Usha's dashboard. The nine decisions are in
[the decision reply](../docs/HARSH_OPEN_QUESTIONS_REPLY_2026-12-18.md).
See the [latest simulator handoff](../docs/HARSH_SIMULATOR_HANDOFF.md) for
fractional SOC, unknown-field rejection and the 20-event replay sample.

[telemetry-v1.schema.json](telemetry-v1.schema.json) uses JSON Schema draft
2020-12. Unknown properties are rejected, including energy fields belonging to
a different device type. Validators must enable `uuid` and `date-time` format
checking as well as schema validation. Use strict JSON parsing: numeric values
must be finite JSON numbers; `NaN` and `Infinity` are not valid input.

| Field | Requirement and meaning |
| --- | --- |
| `schemaVersion` | Required; exactly the string `"1.0"`. |
| `eventId` | Required UUID identifying one event. Keep it unchanged when retrying that event; use it for duplicate detection. |
| `deviceId`, `regionId` | Required identifiers, 1-64 characters; start with a letter or digit, followed by letters, digits, `_` or `-`. |
| `deviceType` | Required; `SOLAR`, `CONSUMER` or `BATTERY`. |
| `sequence` | Required increasing per-device integer from 1 through 9007199254740991. Sequences need not be contiguous. |
| `observedAt` | Required UTC ISO 8601 observation timestamp, with uppercase `T` and a trailing `Z`; fractional seconds are allowed. |
| `fault` | Required boolean reporting a device fault. A storm does not automatically mean a hardware fault. |
| `scenario` | Optional simulator annotation: `NORMAL` or `STORM`. Operational decisions must use measured values and `fault`, not this label. |
| `generationKw` | Required only for `SOLAR`; nonnegative generation in kilowatts. |
| `demandKw` | Required only for `CONSUMER`; nonnegative demand in kilowatts. |
| `batterySocPct` | Required only for `BATTERY`; JSON number from 0 through 100 inclusive. Whole and fractional values, e.g. 55, 55.5 or 55.75, are valid. |
| `batteryPowerKw` | Required only for `BATTERY`; signed kilowatts: positive discharges to the grid, negative charges from the grid, zero transfers no power. |

Power fields describe instantaneous power in **kW**, not energy in kWh. The
schema does not yet define energy capacity, battery transition rules, grid-load
percentages, device metadata or regional balancing commands.

## Ordering and duplicate handling

Order events by `sequence` independently for each `deviceId`; timestamps alone
do not establish device order. Allow gaps rather than requiring the next value
to equal the previous value plus one. An identical `eventId` is a retry, not a
new measurement. Proposed consumers should deduplicate event IDs and prevent
stale sequences from overwriting newer device state. The JSON Schema validates
individual events; it cannot enforce uniqueness or sequence history.

The normal TCP producer uses stable identity and durable range reservation so
existing device sequences do not reset after a process restart. Reconnecting
within a run retains the same identity/counter; retries retain event identity.
Unused reserved sequences are skipped after restart. Preserve the producer's
state directory; full deletion/rollback needs a new identity or an explicit
backend resynchronization. Only one producer may own each identity.

Load-test profiles explicitly use isolated identities, representing new
simulated devices each run. Sample/console mode remains illustrative. See the
simulator documentation for the persistence flags and its verification status.

## Normal and storm examples

[examples/normal.json](examples/normal.json) and
[examples/storm.json](examples/storm.json) are consecutive observations of the
same solar device in `zone-a`. Generation falls from 5.0 kW to 0.5 kW while
`fault` stays `false`. The `scenario` label makes the demonstration readable;
the measured generation change is the operational input.

These files contain fixed, illustrative UUIDs and timestamps. Actual CLI runs
must create fresh event UUIDs and current UTC observation timestamps, while
preserving an event's identity and timestamp for retries. The current
simulator now generates solar, consumer and battery events. Backend support and
business-state decisions remain Harsh's implementation responsibility.

## TCP framing and integration profile

The wire format is UTF-8 JSON Lines (JSONL): one complete telemetry JSON
object per line, terminated by a newline. Pretty-printed example files are
documentation fixtures; each event must be serialized onto one line before
transmission. TCP receivers must assemble complete lines across partial reads
and handle multiple lines in a read.

The simulator implements this TCP sender profile. Local host/port are
`127.0.0.1:9000`, confirmed in Harsh's message; both are configurable. The
agreed maximum payload is 65,536 bytes excluding delimiters. No application
ACK is defined, so socket-write counters are separate from backend acceptance.
The decision reply specifies invalid-line/error metrics and retention defaults.
Reject an unknown field as an invalid event, count the validation error, and do
not advance device sequence/state. Keep the socket open for a bounded complete
invalid JSON/schema line; close for oversized frames or invalid UTF-8.
Snapshot/live updates and state-transition payloads are in
the [API handoff](../docs/API_HANDOFF.md).

## Twenty-event replay

`examples/telemetry-replay-20.jsonl` has 7 solar, 7 battery and 6 consumer events,
with per-device sequences, normal/storm values and fractional SOC. Validate it:

```bat
python scripts\validate-contracts.py --jsonl contracts\examples\telemetry-replay-20.jsonl
```

Start Harsh's listener, then run `python scripts\replay-telemetry.py` from the
repository. It creates fresh isolated device IDs/event UUIDs and current UTC
timestamps, retaining per-device ordering. The output is the actual JSONL sent.
This prevents replaying old fixture timestamps as fresh data. Use the Java
producer's persistent mode for actual restart testing.
