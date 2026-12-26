"""Helpers of ios-hitches.sh.

  python3 ios-hitches.py pid <device> <bundle id>   the pid of the app's running process on the phone
  python3 ios-hitches.py summary <trace> ...        one PERF line per Animation Hitches trace
  python3 ios-hitches.py drag <from> <to>           "x y dx" in points of a drag on the control that `agent-device
                                                    get attrs` describes on stdin, in percent of its width

The pid comes from devicectl: the app's install folder (`device info apps`), then the running process whose
executable is directly inside it, not an extension's (`device info processes`). Neither the folder nor the pid is
the same twice, so nothing about the phone is written down here.
"""

import json
import pathlib
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

# A full path for subprocess, as the linter asks (S607).
XCRUN = shutil.which("xcrun") or "/usr/bin/xcrun"


def devicectl(*args):
    with tempfile.TemporaryDirectory() as folder:
        output = pathlib.Path(folder) / "out.json"
        subprocess.run(
            [XCRUN, "devicectl", *args, "--json-output", str(output)],
            check=True,
            stdout=subprocess.DEVNULL,
        )
        return json.loads(output.read_text())["result"]


def pid(device, bundle):
    apps = devicectl("device", "info", "apps", "--device", device, "--bundle-id", bundle)["apps"]
    if not apps:
        sys.exit(f"error: {bundle} is not installed on {device}")
    folder = apps[0]["url"].rstrip("/") + "/"
    processes = devicectl("device", "info", "processes", "--device", device)["runningProcesses"]
    # The app's own executable sits directly in its folder; the widget extension's is deeper, in PlugIns/.
    found = [
        p["processIdentifier"]
        for p in processes
        if p.get("executable", "").startswith(folder) and "/" not in p["executable"][len(folder) :]
    ]
    if not found:
        sys.exit(f"error: {bundle} is not running on {device}")
    # The newest process, should an old one still be exiting.
    print(max(found))


def drag(start, end):
    frame = json.load(sys.stdin)["rect"]

    def x(percent):
        return round(frame["x"] + frame["width"] * int(percent) / 100)

    print(x(start), round(frame["y"] + frame["height"] / 2), x(end) - x(start))


def summary(trace):
    trace = pathlib.Path(trace)
    exported = trace.with_suffix(".hitches.xml")
    subprocess.run(
        [
            XCRUN,
            "xctrace",
            "export",
            "--input",
            str(trace),
            "--xpath",
            "/trace-toc/run[@number='1']/data/table[@schema='hitches']",
            "--output",
            str(exported),
        ],
        check=True,
        capture_output=True,
    )
    # The file is Instruments' own export of a trace recorded here, not input from elsewhere.
    root = ET.parse(exported)  # noqa: S314
    # Instruments writes a repeated value once and refers to it by id afterwards.
    by_id = {e.get("id"): e for e in root.iter() if e.get("id")}

    def value(e):
        return by_id[e.get("ref")] if e.get("ref") else e

    # Columns by name, from the table's schema: their order may change with Xcode. Every row has a cell per
    # column, empty ones included (`<sentinel/>`).
    columns = [c.findtext("mnemonic") for c in root.iter("col")]
    missing = [name for name in ("duration", "narrative-description") if name not in columns]
    if missing:
        sys.exit(f"error: the hitches table of {trace} has no {', '.join(missing)} column; it has {columns}")
    duration = columns.index("duration")
    issue = columns.index("narrative-description")

    durations = []
    kinds = {}
    for row in root.iter("row"):
        fields = [value(c) for c in row]
        durations.append(int(fields[duration].text) / 1e6)
        kind = fields[issue].get("fmt")
        kinds[kind] = kinds.get(kind, 0) + 1
    page = trace.with_suffix(".page")
    shown = page.read_text().strip().rstrip(",") if page.exists() else ""
    end = f" end={shown}" if shown else ""
    longest = max(durations) if durations else 0
    print(
        f"PERF hitches run={trace.stem} hitches={len(durations)} totalMs={sum(durations):.1f} "
        f"maxMs={longest:.1f} kinds={kinds}{end}"
    )


if __name__ == "__main__":
    command, *arguments = sys.argv[1:] or [""]
    if command == "pid" and len(arguments) == len(("device", "bundle")):
        pid(*arguments)
    elif command == "drag" and len(arguments) == len(("from", "to")):
        drag(*arguments)
    elif command == "summary" and arguments:
        for t in arguments:
            summary(t)
    else:
        sys.exit(__doc__)
