import json
import sys
from collections import defaultdict
from pathlib import Path

fixture = Path("contracts/examples/telemetry-replay-20.jsonl")
capture = Path(sys.argv[1])

expected = defaultdict(list)
for line in fixture.read_text(encoding="utf-8-sig").splitlines():
    event = json.loads(line)
    expected[event["deviceId"]].append(event)

received = defaultdict(list)
partitions = {}
last_offset = {}

for line in capture.read_text(encoding="utf-8-sig").splitlines():
    partition, offset, key, value = line.split("\t", 3)
    event = json.loads(value)
    offset = int(offset.removeprefix("Offset:"))

    if key != event["deviceId"]:
        sys.exit(f"FAIL: key {key} does not match deviceId {event['deviceId']}")
    if partitions.setdefault(key, partition) != partition:
        sys.exit(f"FAIL: {key} appeared in multiple partitions")
    if offset <= last_offset.get(partition, -1):
        sys.exit(f"FAIL: offset out of order in {partition}")

    last_offset[partition] = offset
    received[key].append(event)

if received != expected:
    sys.exit("FAIL: captured events or per-device order differ from the fixture")

for device, events in received.items():
    print(device, partitions[device], [e["sequence"] for e in events])
print(f"PASS: {sum(map(len, received.values()))} events verified")