"""Replay telemetry fixtures to TCP with fresh, isolated test identities.

Uses only Python's standard library. This is a small integration-test client,
not the durable Java producer. Successful writes are not server acknowledgments.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import json
from pathlib import Path
import re
import socket
import sys
import time
import uuid

ROOT = Path(__file__).resolve().parents[1]
MAX_PAYLOAD = 65536


def strict_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"duplicate property: {key}")
        result[key] = value
    return result


def reject_constant(value):
    raise ValueError(f"non-finite JSON value: {value}")


def load_events(path):
    if path.stat().st_size > 2 * 1024 * 1024:
        raise ValueError("Replay fixture must be at most 2 MiB; use the Java simulator for load.")
    events = []
    last_sequence = {}
    for number, line in enumerate(path.read_text(encoding="utf-8-sig").splitlines(), 1):
        if not line or len(line.encode("utf-8")) > MAX_PAYLOAD:
            raise ValueError(f"line {number}: empty or oversized frame")
        event = json.loads(line, object_pairs_hook=strict_object, parse_constant=reject_constant)
        if not isinstance(event, dict):
            raise ValueError(f"line {number}: expected an object")
        device = event.get("deviceId")
        sequence = event.get("sequence")
        if not isinstance(device, str) or not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_-]{0,63}", device):
            raise ValueError(f"line {number}: invalid deviceId")
        if type(sequence) is not int or not 1 <= sequence <= 9007199254740991:
            raise ValueError(f"line {number}: invalid sequence")
        if sequence <= last_sequence.get(device, 0):
            raise ValueError(f"line {number}: sequence must increase per device")
        last_sequence[device] = sequence
        events.append(event)
    if not events:
        raise ValueError("Replay fixture is empty")
    return events


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--file", type=Path, default=ROOT / "contracts/examples/telemetry-replay-20.jsonl")
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=9000)
    parser.add_argument("--interval-ms", type=float, default=250)
    args = parser.parse_args()
    if not 1 <= args.port <= 65535:
        parser.error("--port must be 1..65535")
    if not 0 <= args.interval_ms <= 10000:
        parser.error("--interval-ms must be 0..10000")
    events = load_events(args.file)
    # A full random UUID namespace avoids restarting the same backend device at 1.
    # Map source IDs to short indices so the wire ID always fits the 64-char limit.
    prefix = "replay-" + uuid.uuid4().hex
    devices = {device: f"{prefix}-d{index}" for index, device in enumerate(dict.fromkeys(e["deviceId"] for e in events))}
    sent = 0
    with socket.create_connection((args.host, args.port), timeout=5) as connection:
        connection.settimeout(5)
        for index, source in enumerate(events):
            event = dict(source)
            event["deviceId"] = devices[source["deviceId"]]
            event["eventId"] = str(uuid.uuid4())
            event["observedAt"] = datetime.now(timezone.utc).isoformat(timespec="milliseconds").replace("+00:00", "Z")
            line = json.dumps(event, separators=(",", ":"), allow_nan=False)
            payload = line.encode("utf-8")
            if len(payload) > MAX_PAYLOAD:
                raise ValueError("Rewritten event exceeds the frame limit")
            connection.sendall(payload + b"\n")
            sent += 1
            print(line, flush=True)
            if index + 1 < len(events):
                time.sleep(args.interval_ms / 1000)
    print(f"Replay: {sent} writes, {len(devices)} fresh test devices; no backend ACK is defined.", file=sys.stderr)
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (OSError, ValueError) as error:
        print(f"Replay failed: {error}. A failed TCP write may have partially arrived; no automatic retry.", file=sys.stderr)
        raise SystemExit(1)
