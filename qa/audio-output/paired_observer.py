#!/usr/bin/env python3
"""Numeric host/guest metadata only. No audio sample, microphone, track link or account is read."""
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time


def mono():
    return time.monotonic_ns() / 1_000_000


def anchor():
    lo = mono()
    s = subprocess.check_output(["adb", "exec-out", "cat", "/proc/uptime"], text=True, timeout=7)
    return [lo, float(s.split()[0]) * 1000, mono()]


def proc(pid):
    # Linux stat has a parenthesized command that can include spaces.
    tail = Path(f"/proc/{pid}/stat").read_text().rsplit(")", 1)[1].split()
    return int(tail[1]), int(tail[11]) + int(tail[12])


def descendant(pid, root):
    try:
        while pid > 1:
            if pid == root:
                return True
            pid, _ = proc(pid)
    except (OSError, ValueError, IndexError):
        pass
    return False


def qemu_pid(launched):
    # The emulator launcher either execs QEMU or parents it. Do not sample a CLI helper.
    ids = []
    for p in Path("/proc").glob("[0-9]*/exe"):
        try:
            pid = int(p.parent.name)
            if os.path.basename(os.readlink(p)).startswith("qemu-system") and descendant(pid, launched):
                ids.append(pid)
        except OSError:
            pass
    if len(ids) != 1:
        raise ValueError(f"Cannot identify one QEMU renderer process: {ids}")
    return ids[0]


def pactl(what):
    return json.loads(subprocess.check_output(["pactl", "-f", "json", "list", what], text=True, timeout=4))


def nonzero(item):
    # Require real per-channel volume entries, not truthiness of a property string.
    v = item.get("volume", {})
    return bool(v) and all(int(x["value"]) > 0 for x in v.values())


def host_row(pid):
    lo = mono()
    ticks = list(map(int, Path("/proc/stat").read_text().splitlines()[0].split()[1:9]))
    _, q = proc(pid)
    sinks = [s for s in pactl("sinks") if s["name"] == "qa_rate_bus"]
    if len(sinks) != 1:
        raise ValueError("Timed playback sink not identifiable")
    sink = sinks[0]
    all_inputs = pactl("sink-inputs")
    number, matching, unmuted = 0, 0, 0
    for entry in all_inputs:
        if str(entry.get("sink")) != str(sink["index"]):
            continue
        number += 1
        p = entry.get("properties", {})
        pid_attr = str(p.get("application.process.id", ""))
        if pid_attr.isdigit() and descendant(int(pid_attr), pid):
            matching += 1
            if entry["corked"] is False and entry["mute"] is False and nonzero(entry):
                unmuted += 1
    return [lo, mono(), sum(ticks), ticks[3] + ticks[4], q, number, matching, unmuted,
            sink["state"] == "RUNNING", sink["mute"] is False and nonzero(sink)]


def monitor(out, launched):
    pid = qemu_pid(launched)
    first = anchor()
    rows = []
    while not (out / "stopped").exists() and mono() - first[0] < 165_000:
        rows.append(host_row(pid))
        time.sleep(0.55)
    last = anchor()
    (out / "host.json").write_text(json.dumps(dict(hz=os.sysconf("SC_CLK_TCK"), first=first, last=last, rows=rows)))


def inside(host, start, end):
    # Guest uptime is rounded down to 10ms. Use wider (not intersected) offset
    # bounds from the adb round trips before/after, and only wholly inside samples.
    pairs = [host["first"], host["last"]]
    lo = min(guest - after for _, guest, after in pairs)
    hi = max(guest + 10 - before for before, guest, _ in pairs)
    if hi - lo > 300:
        raise ValueError("Host/guest clock alignment too uncertain")
    rows = [r for r in host["rows"] if r[0]+lo >= start and r[1]+hi <= end]
    if len(rows) < 3 or rows[-1][0] - rows[0][0] < 2000:
        raise ValueError("Too few within-window host output/CPU samples")
    return rows, round(hi - lo, 1)


def result(arm, folder, analyze):
    log = (folder / "device.log").read_text()
    original = bool(re.search(r"OK \(1 tests?\)", log)) and "INSTRUMENTATION_STATUS_CODE: 0" in log
    clock = analyze(log)
    labels = {}
    for line in log.splitlines():
        m = re.search(r"RATE_TRACE \d+ S (\S+) (.*)", line)
        if m:
            labels[m[1]] = dict(kv.split("=", 1) for kv in m[2].split() if "=" in kv)
    before, after = labels["before-play:2.0"], labels["end:2.0:3"]
    keys = [f"start:2.0:{i}" if j == -1 else f"end:2.0:{i}" if j == 10 else f"poll:2.0:{i}:{j}" for i in range(1,4) for j in range(-1,11)]
    fast = [labels[k] for k in keys]
    host = json.loads((folder / "host.json").read_text())
    rows, align = inside(host, int(before["wall"]), int(after["wall"]))
    first, last = rows[0], rows[-1]
    span = (last[0]-first[0])/1000
    route_count = sum(r[6] > 0 for r in rows)
    active = sum(r[7] > 0 and r[8] and r[9] for r in rows)
    valid_route = (all(r[5] == 0 for r in rows) if arm == "disabled"
                   else active >= 3 and route_count == len(rows))
    wall = int(after["wall"]) - int(before["wall"])
    delta = lambda key: int(after[key])-int(before[key])
    audio = delta("audioFrames")
    gain = [float(p["playerGain"]) for p in fast]
    phone = [int(before["phoneMusic"]), int(after["phoneMusic"])]
    native = all(float(p["nativeRate"]) == 2 and float(p["sdkRate"]) == 2 and int(p["sdk"]) == int(p["raw"]) for p in fast)
    media_ok = (min(gain) > 0 and min(phone) > 0 and audio > 0 and delta("frames") > 0 and
                all(int(p["audioHz"]) > 0 and int(p["audioChannels"]) > 0 for p in fast) and native)
    clock_delta = last[2]-first[2]
    return dict(arm=arm, clock=clock, original_assertions_pass=original,
                sample_routing_verified=bool(valid_route), audio_video_decoding_verified=bool(media_ok),
                host=dict(samples=len(rows), samples_with_any_sink_input=sum(r[5] > 0 for r in rows),
                          samples_with_qemu_input=route_count, samples_active_unmuted=active, span_ms=round(span*1000),
                          alignment_uncertainty_ms=align, qemu_cpu_cores=round((last[4]-first[4])/host["hz"]/span,3),
                          host_cpu_busy_pct=round(100*(1-(last[3]-first[3])/clock_delta),1)),
                guest=dict(app_cpu_cores=round(delta("cpuMs")/wall,3), audio_buffers_rendered=audio, video_frames_rendered=delta("frames"),
                           video_drops=delta("dropped"), audio_sample_rate_hz=sorted({int(p["audioHz"]) for p in fast}),
                           audio_channels=sorted({int(p["audioChannels"]) for p in fast}), player_gain=[min(gain), max(gain)],
                           phone_music=phone, video_heights=sorted({int(p["height"]) for p in fast}),
                           buffered_ms=[min(int(p["bufferedMs"]) for p in fast), max(int(p["bufferedMs"]) for p in fast)]))


def main():
    if sys.argv[1] == "monitor":
        monitor(Path(sys.argv[2]), int(sys.argv[3]))
        return 0
    if sys.argv[1] != "judge":
        return 2
    sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "tools"))
    from public_rate_clock_report import analyze
    paired = []
    for arm in ("disabled", "normal"):
        r = result(arm, Path(sys.argv[2])/arm, analyze)
        print("PAIR_RESULT " + json.dumps(r, sort_keys=True), flush=True)
        paired.append(r)
    if not all(x["sample_routing_verified"] and x["audio_video_decoding_verified"] for x in paired):
        print("HELD: actual route or guest decoding not proven for both arms.")
        return 2
    if not (paired[1]["clock"]["status"] == "verified" and paired[1]["original_assertions_pass"]):
        print("HELD: the normal output route did not prove the existing speed gates.")
        return 1
    if paired[0]["clock"]["status"] == "verified" and paired[0]["original_assertions_pass"]:
        print("HELD: both arms passed, so the output switch does not isolate the earlier issue.")
        return 1
    if paired[1]["host"]["samples_active_unmuted"] != paired[1]["host"]["samples"]:
        print("HELD: working unmuted output not present at every aligned treatment sample.")
        return 2
    print("Matched contrast on one standard host; not acoustic or handset evidence.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
