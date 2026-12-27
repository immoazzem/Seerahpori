#!/usr/bin/env python3
"""Replay one frozen diagnostic, offline. Exit 2 means the pair is incomplete, not verified."""
from hashlib import sha256
import gzip
import importlib.util
import json
from pathlib import Path
from tempfile import TemporaryDirectory

from public_rate_clock_report import analyze

ROOT = Path(__file__).resolve().parents[1]
ARCHIVE = ROOT / "docs/qa/audio-output/52069467424"
EXPECTED = {
    "disabled": ("59869db34853933b239f1e2219cf7d431da006aa919635478511fabbfc8849d2",
                 "f8b8dc6321b01b56333b0bbbf07b6d1a3e38ff2d13952ada9f725e0c43d9d6cd"),
    "normal": ("5a86d7e39f854b98acb6ac83bfc033b782bca85c45e4934ac7c7349f184ac534",
               "bcf68f1bb3b9662ecc92c92e4f383e12bc1914f8196cf1b74293d21a322a6413"),
}


def replay():
    spec = importlib.util.spec_from_file_location("paired_observer", ROOT/"qa/audio-output/paired_observer.py")
    observer = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(observer)
    incomplete = False
    for arm, (trace_hash, host_hash) in EXPECTED.items():
        zipped = (ARCHIVE/f"{arm}.trace.gz").read_bytes()
        host = (ARCHIVE/f"{arm}.host.json").read_bytes()
        if sha256(zipped).hexdigest() != trace_hash or sha256(host).hexdigest() != host_hash:
            raise ValueError(f"{arm}: recording differs from hashes printed in the job")
        trace = gzip.decompress(zipped)
        if not trace:
            rows = json.loads(host)["rows"]
            print(json.dumps({"arm":arm, "status":"incomplete", "guest_records":0, "host_samples":len(rows),
                              "samples_with_sink_input":sum(r[5]>0 for r in rows), "paired_speed":None}))
            incomplete = True
            continue
        with TemporaryDirectory() as scratch:
            p = Path(scratch)
            # The only successful/failed assertions considered here are recorded
            # clock results; the numbers cannot recover an absent control test.
            (p/"device.log").write_bytes(trace)
            (p/"host.json").write_bytes(host)
            row = observer.result(arm, p, analyze)
            row.pop("original_assertions_pass")  # raw instrumentation status is not a numeric trace
            print(json.dumps(row, sort_keys=True))
    if incomplete:
        print("INCOMPLETE PAIR: do not infer an output switch effect.")
    return 2 if incomplete else 1  # this archive documents no accepted pair


if __name__ == "__main__":
    raise SystemExit(replay())
