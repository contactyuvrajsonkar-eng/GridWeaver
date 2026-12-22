"""Compare captured replay JSONL with the matching devices in a saved /api/snapshot.

Use stdout from replay-telemetry.py: it contains the actual rewritten IDs and times.
This is an offline comparison of node fields, independent of API or UI availability.
"""
import argparse
from datetime import datetime
from decimal import Decimal
import json
from pathlib import Path
import re
import sys


READINGS = {
    "SOLAR": ("generationKw",),
    "BATTERY": ("batterySocPct", "batteryPowerKw"),
    "CONSUMER": ("demandKw",),
}
MISSING = object()


def json_object(pairs):
    obj = {}
    for key, value in pairs:
        if key in obj:
            raise ValueError(f"duplicate JSON field {key!r}")
        obj[key] = value
    return obj


def reject_constant(value):
    raise ValueError(f"non-finite JSON number {value}")


def parse(text):
    return json.loads(text, object_pairs_hook=json_object, parse_float=Decimal,
                      parse_constant=reject_constant)


def utc_key(value):
    """Retain all fractional digits, including precision beyond microseconds."""
    match = re.fullmatch(r"(\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d)(?:\.(\d+))?(?:Z|\+00:00)", str(value))
    if not match:
        raise ValueError(f"invalid UTC timestamp {value!r}")
    seconds, fraction = match.groups()
    datetime.fromisoformat(seconds)  # Reject invalid days, hours and minutes.
    return seconds, (fraction or "").rstrip("0")


def latest_replay(path):
    latest = {}
    count = 0
    with path.open(encoding="utf-8-sig") as stream:
        for count, line in enumerate(stream, 1):
            try:
                event = parse(line)
                if not isinstance(event, dict):
                    raise ValueError("expected an event object")
                device = event["deviceId"]
                kind = event["deviceType"]
                if not isinstance(device, str) or not device or not isinstance(kind, str) or kind not in READINGS:
                    raise ValueError("invalid device ID or type")
                if not isinstance(event["regionId"], str) or not event["regionId"]:
                    raise ValueError("invalid regionId")
                sequence = event["sequence"]
                if type(sequence) is not int or not 1 <= sequence <= 9007199254740991:
                    raise ValueError("invalid sequence")
                if device in latest and sequence <= latest[device]["sequence"]:
                    raise ValueError(f"replay sequence for {device} must increase")
                utc_key(event["observedAt"])
                for field in READINGS[kind]:
                    if type(event[field]) not in (Decimal, int):
                        raise ValueError(f"{field} must be numeric")
                latest[device] = event
            except (KeyError, ValueError) as error:
                raise ValueError(f"{path}:{count}: {error}") from error
    if not latest:
        raise ValueError("empty replay")
    return count, latest


def compare(path, latest, telemetry_key):
    snapshot = parse(path.read_text(encoding="utf-8-sig"))
    if not isinstance(snapshot, dict) or not isinstance(snapshot.get("nodes"), list):
        raise ValueError("expected snapshot object with a nodes array")
    nodes = {}
    for node in snapshot["nodes"]:
        if not isinstance(node, dict) or not isinstance(node.get("deviceId"), str) or not node["deviceId"]:
            raise ValueError("snapshot node missing valid deviceId")
        device = node["deviceId"]
        if device in nodes:
            raise ValueError(f"duplicate snapshot device {device}")
        nodes[device] = node

    matched = 0
    for device, event in latest.items():
        if device not in nodes:
            print(f"MISSING {device}: no node in snapshot")
            continue
        node = nodes[device]
        readings = node if telemetry_key is None else node.get(telemetry_key)
        expected = {"deviceType": event["deviceType"], "regionId": event["regionId"],
                    "lastSequence": event["sequence"], "lastObservedAt": event["observedAt"]}
        fields = READINGS[event["deviceType"]]
        expected.update({field: event[field] for field in fields})
        errors = []
        for field, want in expected.items():
            source = readings if field in fields else node
            got = source.get(field, MISSING) if isinstance(source, dict) else MISSING
            equal = got == want
            if field == "lastObservedAt" and got is not MISSING:
                try:
                    equal = utc_key(got) == utc_key(want)
                except ValueError:
                    equal = False
            elif field == "lastSequence":
                equal = equal and type(got) is int
            elif field in fields:
                equal = equal and type(got) in (Decimal, int)
            if not equal:
                observed = "<missing>" if got is MISSING else repr(got)
                errors.append(f"{field}: expected {want}, got {observed}")
        if errors:
            print(f"MISMATCH {device}: " + "; ".join(errors))
        else:
            matched += 1
            print(f"MATCH {device}: " + ", ".join(f"{k}={v}" for k, v in expected.items()))
    return matched


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("replay", type=Path, help="captured UTF-8 JSONL")
    parser.add_argument("snapshot", type=Path, help="saved UTF-8 snapshot JSON")
    parser.add_argument("--telemetry-key", help="node object holding type-specific readings (default: node fields)")
    args = parser.parse_args()
    try:
        count, latest = latest_replay(args.replay)
        matched = compare(args.snapshot, latest, args.telemetry_key)
    except (OSError, ValueError) as error:
        print(f"Input error: {error}", file=sys.stderr)
        return 2
    print(f"Offline comparison: {matched}/{len(latest)} devices match the latest of {count} replay events.")
    return 0 if matched == len(latest) else 1


if __name__ == "__main__":
    sys.exit(main())
