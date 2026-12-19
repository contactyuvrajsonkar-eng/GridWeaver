"""Validate the local telemetry contract/fixtures or supplied JSON/JSONL files.

Install the development validator with: python -m pip install 'jsonschema==4.26.0'
No network requests or repository writes are performed by this script.
"""
from __future__ import annotations

import argparse
import copy
from datetime import datetime
import json
from pathlib import Path
import sys

try:
    from jsonschema import Draft202012Validator, FormatChecker
except ImportError:
    raise SystemExit("Install the validator: python -m pip install \"jsonschema==4.26.0\"")

ROOT = Path(__file__).resolve().parents[1]
MAX_PAYLOAD_BYTES = 65536


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"duplicate JSON property: {key}")
        result[key] = value
    return result


def reject_constant(value):
    raise ValueError(f"non-finite JSON number: {value}")


def loads(text):
    return json.loads(text, object_pairs_hook=unique_object, parse_constant=reject_constant)


def events_from_file(path, jsonl):
    if jsonl:
        with path.open("r", encoding="utf-8") as stream:
            for line_number, line in enumerate(stream, 1):
                payload = line.rstrip("\r\n")
                if not payload:
                    raise ValueError(f"{path}:{line_number}: empty JSONL frame")
                if len(payload.encode("utf-8")) > MAX_PAYLOAD_BYTES:
                    raise ValueError(f"{path}:{line_number}: frame exceeds {MAX_PAYLOAD_BYTES} bytes")
                yield f"{path.name}:{line_number}", loads(payload)
    else:
        value = loads(path.read_text(encoding="utf-8-sig"))
        if isinstance(value, list):
            for index, event in enumerate(value, 1):
                yield f"{path.name}[{index}]", event
        else:
            yield path.name, value


def self_test(validator):
    base = loads((ROOT / "contracts/examples/normal.json").read_text(encoding="utf-8"))
    bad = []
    for field, value in [
        ("generationKw", -1), ("sequence", 0), ("sequence", 9007199254740992),
        ("eventId", "evt_001"), ("observedAt", "not-a-date"),
        ("observedAt", "2026-02-30T10:00:00Z"),
        ("observedAt", "2026-12-15T10:00:00+05:30"),
        ("fault", "false"), ("demandKw", 1.0), ("grid_load", 80),
        ("unknownField", "x"), ("deviceType", "solar"),
    ]:
        candidate = copy.deepcopy(base)
        candidate[field] = value
        bad.append(candidate)
    missing = copy.deepcopy(base)
    missing.pop("fault")
    bad.append(missing)
    battery = loads((ROOT / "contracts/examples/battery.json").read_text(encoding="utf-8"))
    for value in (-1, 101):
        candidate = copy.deepcopy(battery)
        candidate["batterySocPct"] = value
        bad.append(candidate)
    candidate = copy.deepcopy(battery)
    candidate.pop("batteryPowerKw")
    bad.append(candidate)
    for event in bad:
        if validator.is_valid(event):
            raise ValueError(f"schema accepted a negative self-test case: {event}")
    for text in ('{"fault":false,"fault":true}', '{"generationKw":NaN}', '{"generationKw":Infinity}'):
        try:
            loads(text)
        except ValueError:
            pass
        else:
            raise ValueError("strict JSON parser accepted duplicate keys or a non-finite number")
    return len(bad) + 3


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("paths", nargs="*", type=Path, help="JSON files; fixtures by default")
    parser.add_argument("--jsonl", action="store_true", help="treat supplied files as UTF-8 JSONL")
    parser.add_argument("--skip-self-test", action="store_true", help="validate input only")
    args = parser.parse_args()
    if args.jsonl and not args.paths:
        parser.error("--jsonl requires at least one input path")
    schema = loads((ROOT / "contracts/telemetry-v1.schema.json").read_text(encoding="utf-8"))
    Draft202012Validator.check_schema(schema)
    checker = FormatChecker()

    @checker.checks("date-time", raises=(ValueError, TypeError))
    def utc_timestamp(value):
        # This contract intentionally accepts only the UTC-Z subset of RFC3339.
        # Calendar/time validation must work without optional format packages.
        if not isinstance(value, str):
            return True  # The schema's type check rejects non-strings.
        if not value.endswith("Z"):
            return False
        parsed = datetime.fromisoformat(value[:-1] + "+00:00")
        return parsed.utcoffset().total_seconds() == 0

    validator = Draft202012Validator(schema, format_checker=checker)
    checked = 0
    failures = 0
    fixture_directory = ROOT / "contracts/examples"
    default_paths = sorted(fixture_directory.glob("*.json")) + sorted(fixture_directory.glob("*.jsonl"))
    for path in args.paths or default_paths:
        is_jsonl = args.jsonl or (not args.paths and path.suffix == ".jsonl")
        for label, event in events_from_file(path, is_jsonl):
            errors = sorted(validator.iter_errors(event), key=lambda error: str(error.path))
            if errors:
                failures += 1
                for error in errors:
                    print(f"FAIL {label}: {error.message}", file=sys.stderr)
            checked += 1
    negative_tests = 0 if args.skip_self_test else self_test(validator)
    print(f"Telemetry validation: {checked} events, {failures} invalid, {negative_tests} negative checks passed")
    return 1 if failures else 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (OSError, ValueError) as error:
        print(f"Contract validation failed: {error}", file=sys.stderr)
        raise SystemExit(1)
