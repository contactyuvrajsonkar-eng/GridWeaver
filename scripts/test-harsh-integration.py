"""Run small, auditable TCP integration checks against an unchanged Harsh snapshot.

Requires a built Spring Boot backend JAR, its target/classes, the built simulator
JAR and Java 21. Uses only Python's standard library. No Git mutation or push.
The raw-line and DTO-logging prototypes expose different evidence. Parser
counters measure DTO binding. State and validated acceptance require a separate
observable backend contract.
"""
from __future__ import annotations

import argparse
from collections import Counter
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import re
import socket
import subprocess
import sys
import time
import urllib.error
import urllib.request
import uuid
import zipfile

ROOT = Path(__file__).resolve().parents[1]


def utc():
    return datetime.now(timezone.utc).isoformat().replace("+00:00", "Z")


def save(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2, allow_nan=False) + "\n", encoding="utf-8")


def wait_for(condition, label, timeout=15):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if condition():
            return
        time.sleep(.1)
    raise RuntimeError("Timed out waiting for " + label)


def http(url):
    try:
        with urllib.request.urlopen(url, timeout=2) as response:
            body = response.read().decode("utf-8")
            return {"status": response.status, "body": json.loads(body)}
    except urllib.error.HTTPError as error:
        return {"status": error.code, "body": error.read().decode("utf-8")}
    except (OSError, ValueError) as error:
        return {"status": None, "error": str(error)}


def listening(port):
    try:
        with socket.create_connection(("127.0.0.1", port), timeout=.3):
            return True
    except OSError:
        return False


def require_free(port, all_interfaces=False):
    with socket.socket() as reservation:
        reservation.bind(("0.0.0.0" if all_interfaces else "127.0.0.1", port))


def owners(port):
    if os.name != "nt":
        return []
    # Include IPv4 and IPv6 listeners; Java may use an IPv4-mapped IPv6 socket.
    result = subprocess.run(["netstat.exe", "-ano"], capture_output=True, text=True, timeout=10)
    rows = []
    for line in result.stdout.splitlines():
        fields = line.split()
        if len(fields) == 5 and fields[0] == "TCP" and fields[1].endswith(":" + str(port)) and fields[2].endswith(":0"):
            rows.append({"localAddress": fields[1], "state": fields[3], "pid": int(fields[4])})
    return rows


def raw_frames(log):
    if not log.exists():
        return []
    return [line.split(" received:", 1)[1] for line in log.read_text(encoding="utf-8", errors="replace").splitlines()
            if " received:" in line]


def read_observation(line, parsed_logger):
    if not parsed_logger:
        return json.loads(line)
    # Harsh's record toString() omits scenario. Only our controlled test values
    # (no embedded ", " or "]") can be reconstructed from this log format.
    match = re.fullmatch(r"TelemetryEvent\[(.*)\]", line.strip())
    if not match:
        raise ValueError("Unrecognized TelemetryEvent record in backend log")
    text_fields = {"deviceId", "eventId", "observedAt", "deviceType", "schemaVersion", "regionId"}
    fields = {}
    for item in match[1].split(", "):
        name, value = item.split("=", 1)
        fields[name] = value if name in text_fields and value != "null" else json.loads(value)
    return fields


def execute(command, name, directory, timeout=30, cwd=None):
    with (directory / (name + ".stdout.log")).open("wb") as stdout, (directory / (name + ".stderr.log")).open("wb") as stderr:
        result = subprocess.run([str(part) for part in command], cwd=cwd or ROOT, stdout=stdout, stderr=stderr,
                                timeout=timeout, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
    if result.returncode:
        raise RuntimeError(f"{name} exited {result.returncode}; inspect its stderr log")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--backend-dir", type=Path, required=True)
    parser.add_argument("--backend-ref", required=True)
    parser.add_argument("--parsed-logger", action="store_true",
                        help="Read the parsed DTO and disconnect counters emitted by HARSH 675c8d3")
    parser.add_argument("--http-port", type=int, default=18080)
    parser.add_argument("--java", type=Path)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    branch = subprocess.check_output(["git", "branch", "--show-current"], cwd=ROOT, text=True).strip()
    if branch != "YUVRAJ":
        raise RuntimeError("Run this integration task on YUVRAJ")
    if not 1 <= args.http_port <= 65535 or args.http_port == 9000:
        raise ValueError("Choose an HTTP port distinct from hardcoded TCP port 9000")
    backend = args.backend_dir.resolve()
    simulator = ROOT / "simulator/target/gridweaver-simulator-0.1.0-SNAPSHOT.jar"
    if not simulator.exists():
        raise RuntimeError("Build the simulator JAR before running integration")
    jars = list((backend / "target").glob("backend-*.jar"))
    if len(jars) != 1:
        raise RuntimeError("Build the unchanged backend snapshot with Maven verify first")
    java = args.java or next((ROOT / ".tools/jdk-21").glob("*/bin/java.exe"))
    java = java.resolve()
    javac = java.with_name("javac.exe" if os.name == "nt" else "javac")
    version = subprocess.check_output([str(java), "--version"], text=True)
    if not version.startswith(("openjdk 21", "java 21")):
        raise RuntimeError("Java 21 is required")
    run_id = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%SZ") + "-" + uuid.uuid4().hex[:8]
    output = (args.output or ROOT / "output/integration" / ("harsh-" + args.backend_ref[:7] + "-" + run_id)).resolve()
    output.mkdir(parents=True, exist_ok=True)
    if (output / "summary.json").exists() or (output / "tcp.stdout.log").exists():
        raise RuntimeError("Use a fresh output directory")
    summary = {"startedAtUtc": utc(), "branch": branch, "yuvrajCommit": subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip(),
               "backendCommit": args.backend_ref, "backendDirectory": str(backend), "javaVersion": version.strip(),
               "backendJarSha256": hashlib.sha256(jars[0].read_bytes()).hexdigest(),
               "simulatorJarSha256": hashlib.sha256(simulator.read_bytes()).hexdigest(),
               "simulatorSourceSha256": {path.relative_to(ROOT).as_posix(): hashlib.sha256(path.read_bytes()).hexdigest()
                   for path in sorted((ROOT / "simulator/src").rglob("*.java"))},
               "simulatorUncommittedPaths": subprocess.check_output(["git", "diff", "--name-only", "--", "simulator"], cwd=ROOT, text=True).splitlines()
                   + subprocess.check_output(["git", "ls-files", "--others", "--exclude-standard", "--", "simulator"], cwd=ROOT, text=True).splitlines(),
               "fullIntegrationStatus": "not-verified", "checks": {}, "cleanup": []}
    checks = summary["checks"]
    processes = []

    def start(name, command):
        stdout = (output / (name + ".stdout.log")).open("wb")
        stderr = (output / (name + ".stderr.log")).open("wb")
        process = subprocess.Popen([str(part) for part in command], cwd=output, stdout=stdout, stderr=stderr,
                                   creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        processes.append((name, process, stdout, stderr))
        return process

    try:
        require_free(args.http_port)
        require_free(9000, all_interfaces=True)
        app = start("spring", [java, "-Xms32m", "-Xmx256m", "-jar", jars[0],
                               "--server.address=127.0.0.1", "--server.port=" + str(args.http_port)])
        base = f"http://127.0.0.1:{args.http_port}"
        wait_for(lambda: app.poll() is None and http(base + "/api/health").get("status") == 200, "Spring health", 45)
        checks["health"] = http(base + "/api/health")
        assert checks["health"]["body"] == {"status": "UP"}
        checks["httpListenerOwners"] = owners(args.http_port)
        if os.name == "nt" and not any(row["pid"] == app.pid for row in checks["httpListenerOwners"]):
            raise RuntimeError("HTTP listener is not owned by the started backend")
        checks["springStartsTcpListener"] = listening(9000)
        if checks["springStartsTcpListener"]:
            raise RuntimeError("Unexpected existing TCP listener; do not send test data to an unverified process")
        checks["metricsEndpoint"] = http(base + "/api/metrics")
        checks["snapshotEndpoint"] = http(base + "/api/snapshot")
        libraries = backend / "target/integration-probe-libs" / run_id
        libraries.mkdir(parents=True)
        with zipfile.ZipFile(jars[0]) as archive:
            for member in archive.namelist():
                if member.startswith("BOOT-INF/lib/") and member.endswith(".jar"):
                    (libraries / Path(member).name).write_bytes(archive.read(member))
        backend_classpath = os.pathsep.join((str(backend / "target/classes"), str(libraries / "*")))
        tcp = start("tcp", [java, "-Xms16m", "-Xmx128m", "-Dstdout.encoding=UTF-8", "-cp", backend_classpath,
                            "com.gridweaver.backend.ingestion.PlainThreadLineServer"])
        wait_for(lambda: tcp.poll() is None and listening(9000), "Harsh's separate TCP listener")
        checks["tcpListenerOwners"] = owners(9000)
        if os.name == "nt" and not any(row["pid"] == tcp.pid for row in checks["tcpListenerOwners"]):
            raise RuntimeError("TCP listener is not owned by the started Harsh process")
        tcp_log = output / "tcp.stdout.log"

        before = len(raw_frames(tcp_log))
        execute([sys.executable, ROOT / "scripts/replay-telemetry.py", "--port", 9000, "--interval-ms", 10], "replay-20", output)
        sent_text = (output / "replay-20.stdout.log").read_text(encoding="utf-8")
        (output / "replay-wire.jsonl").write_text(sent_text, encoding="utf-8")
        sent = [json.loads(line) for line in sent_text.splitlines()]
        wait_for(lambda: len(raw_frames(tcp_log)) >= before + len(sent), "20 received lines")
        received = [read_observation(line, args.parsed_logger) for line in raw_frames(tcp_log)[before:before + len(sent)]]
        assert len(sent) == len(received) == 20
        assert [row["eventId"] for row in sent] == [row["eventId"] for row in received]
        if not args.parsed_logger:
            assert sent == received
        else:
            save(output / "replay-parsed.json", received)
            for original, record in zip(sent, received):
                for key in ("deviceId", "observedAt", "deviceType", "regionId", "sequence", "fault", "schemaVersion",
                            "batteryPowerKw", "generationKw", "demandKw"):
                    assert original.get(key) == record[key], f"Replay field changed: {key}"
        execute([sys.executable, ROOT / "scripts/validate-contracts.py", "--jsonl", output / "replay-wire.jsonl"], "wire-schema", output)
        checks["replay20"] = {"status": "transport-pass", "sent": 20, "receivedLines": 20,
                              "exactPayloadMatch": None if args.parsed_logger else True, "orderedEventIdsMatch": True,
                              "byDeviceType": dict(Counter(event["deviceType"] for event in received)),
                              "fractionalSocValues": [event["batterySocPct"] for event in received if event["deviceType"] == "BATTERY"],
                              "backendAccepted": None, "backendRejected": None,
                              "scope": "Parsed backend DTO records" if args.parsed_logger else "Matching raw JSONL lines"}

        prefix = "integration-" + uuid.uuid4().hex[:12]
        state = ROOT / ".tools/integration-state" / run_id
        runs = []
        wire_runs = []
        for number in (1, 2):
            report = output / f"simulator-{number}.json"
            before = len(raw_frames(tcp_log))
            execute([java, "-Xms32m", "-Xmx256m", "-jar", simulator, "--mode", "tcp", "--host", "127.0.0.1", "--port", 9000,
                     "--devices", 3, "--connections", 3, "--device-type", "mixed", "--duration-seconds", 2,
                     "--events-per-device-per-second", 1, "--scenario", "both", "--storm-after-seconds", 1,
                     "--identity-mode", "persistent", "--device-prefix", prefix, "--state-dir", state, "--report", report],
                    f"simulator-{number}", output)
            result = json.loads(report.read_text(encoding="utf-8"))
            wait_for(lambda: len(raw_frames(tcp_log)) >= before + result["framesSent"], "simulator frames")
            wire = [read_observation(line, args.parsed_logger) for line in raw_frames(tcp_log)[before:before + result["framesSent"]]]
            assert result["status"] == "COMPLETED" and result["framesSent"] == len(wire) == 6
            assert result["framesFailed"] == result["sendErrors"] == result["framesRetried"] == 0
            assert {e["deviceType"] for e in wire} == {"SOLAR", "BATTERY", "CONSUMER"}
            assert result["normalFramesSent"] == result["stormFramesSent"] == 3
            if args.parsed_logger:
                assert [e["generationKw"] for e in wire if e["deviceType"] == "SOLAR"] == [5.0, 0.5]
            else:
                assert {e["scenario"] for e in wire} == {"NORMAL", "STORM"}
            for device_id in {e["deviceId"] for e in wire}:
                assert [e["sequence"] for e in wire if e["deviceId"] == device_id] == [result["sentSequenceMin"], result["sentSequenceMax"]]
            runs.append(result)
            wire_runs.append(wire)
            suffix = "parsed" if args.parsed_logger else "wire"
            (output / f"simulator-{number}-{suffix}.jsonl").write_text("".join(json.dumps(e, separators=(",", ":")) + "\n" for e in wire), encoding="utf-8")
        assert {e["deviceId"] for e in wire_runs[0]} == {e["deviceId"] for e in wire_runs[1]}
        assert min(e["sequence"] for e in wire_runs[1]) > runs[0]["identityReservation"]["reservedThroughMax"]
        checks["simulatorTcp"] = {"status": "transport-pass", "runs": [{"framesSent": r["framesSent"], "receivedLines": len(w),
                    "normalFrames": r["normalFramesSent"], "stormFrames": r["stormFramesSent"], "sequenceMin": r["sentSequenceMin"],
                    "sequenceMax": r["sentSequenceMax"], "reservedThrough": r["identityReservation"]["reservedThroughMax"]} for r, w in zip(runs, wire_runs)],
                    "sameDeviceIdentities": True, "persistentProducerRestart": "pass-on-wire", "backendStaleGuard": "not-implemented"}

        unknown = dict(sent[0], eventId=str(uuid.uuid4()), unexpectedField="must-reject")
        stale = dict(sent[0], eventId=str(uuid.uuid4()), sequence=1)
        diagnostics = [json.dumps(sent[0], separators=(",", ":")), json.dumps(stale, separators=(",", ":")),
                       json.dumps(unknown, separators=(",", ":")), "{not-valid-json}"]
        recovery = dict(sent[0], eventId=str(uuid.uuid4()), sequence=100)
        if args.parsed_logger:
            diagnostics.append(json.dumps(recovery))
        before = len(raw_frames(tcp_log))
        with socket.create_connection(("127.0.0.1", 9000), timeout=3) as connection:
            connection.sendall(("\n".join(diagnostics) + "\n").encode("utf-8"))
        if args.parsed_logger:
            expected = [sent[0], stale, unknown, recovery]
            wait_for(lambda: len(raw_frames(tcp_log)) >= before + len(expected), "parsed diagnostic events")
            observed = [read_observation(line, True) for line in raw_frames(tcp_log)[before:]]
            assert [item["eventId"] for item in observed] == [item["eventId"] for item in expected]
            def final_parser_totals():
                lines = tcp_log.read_text(encoding="utf-8").splitlines()
                return "Total parsed: 36" in lines and "Total rejected: 1" in lines
            wait_for(final_parser_totals, "backend disconnect counters")
            assert tcp_log.read_text(encoding="utf-8").count(" rejected: invalid JSON") == 1
            checks["diagnosticLines"] = {"sent": 5, "parsed": ["duplicate", "stale", "unknown-field", "valid-after-malformed"],
                                         "rejected": ["malformed-json"], "finalParserTotals": {"parsed": 36, "rejected": 1}}
        else:
            wait_for(lambda: len(raw_frames(tcp_log)) >= before + len(diagnostics), "diagnostic line logging")
            assert raw_frames(tcp_log)[before:before + len(diagnostics)] == diagnostics
            checks["diagnosticLines"] = {"sent": 4, "loggedUnchanged": 4, "cases": ["duplicate", "stale", "unknown-field", "malformed-json"],
                                          "rejectionEvidence": "unavailable: this entrypoint logs lines without parsing or counters"}
        probe_classes = output / "probe-classes"
        probe_classes.mkdir()
        classpath = os.pathsep.join((str(backend / "target/classes"), str(libraries / "*"), str(probe_classes)))
        execute([javac, "--release", 21, "-cp", classpath, "-d", probe_classes, ROOT / "integration-tests/BackendTelemetryProbe.java"], "probe-compile", output)
        cases = [{"caseId": f"fixture-{i:02d}", "payload": json.dumps(event)} for i, event in enumerate(sent, 1)]
        missing = dict(sent[0]); missing.pop("fault")
        cases += [{"caseId": "unknown-field", "payload": json.dumps(unknown)}, {"caseId": "missing-required-fault", "payload": json.dumps(missing)},
                  {"caseId": "safe-long-sequence", "payload": json.dumps(dict(sent[0], sequence=2147483648))},
                  {"caseId": "malformed-json", "payload": "{not-valid-json}"}]
        probe_input = output / "parser-cases.jsonl"
        probe_input.write_text("".join(json.dumps(case) + "\n" for case in cases), encoding="utf-8")
        execute([java, "-cp", classpath, "BackendTelemetryProbe", probe_input], "parser-probe", output)
        parsed = [json.loads(line) for line in (output / "parser-probe.stdout.log").read_text(encoding="utf-8").splitlines()]
        assert len(parsed) == len(cases)
        checks["isolatedDtoProbe"] = {"scope": "Isolated actual backend ObjectMapper and TelemetryEvent binding", "cases": parsed}
        checks["snapshotAfterReplayAndRestart"] = http(base + "/api/snapshot")
        summary["fullIntegrationStatus"] = "blocked-by-backend-implementation-gaps"
        summary["transportStatus"] = "passed"
        summary["blockers"] = ["Spring startup does not start TCP ingestion", "TCP logger does not connect validation to state processing",
                               "No accepted/rejected/stale metrics or snapshot endpoints", "DTO fractional SOC and safe-long sequence compatibility",
                               "Unknown-field/required-field validation is not enforced", "Bounded framing and virtual-thread Spring ingestion are pending"]
    except Exception as error:
        summary["transportStatus"] = "failed-or-incomplete"
        summary["failure"] = f"{type(error).__name__}: {error}"
    finally:
        for name, process, stdout, stderr in reversed(processes):
            forced = False
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=10)
                except subprocess.TimeoutExpired:
                    process.kill(); process.wait(timeout=5); forced = True
            stdout.close(); stderr.close()
            summary["cleanup"].append({"name": name, "pid": process.pid, "stopped": process.poll() is not None, "forcedKill": forced})
        summary["finishedAtUtc"] = utc()
        save(output / "summary.json", summary)
        print(json.dumps({"report": str(output / "summary.json"), "transportStatus": summary.get("transportStatus"),
                          "fullIntegrationStatus": summary["fullIntegrationStatus"], "failure": summary.get("failure")}, indent=2))
    return 1 if summary.get("failure") else 0


if __name__ == "__main__":
    raise SystemExit(main())
