#!/usr/bin/env python3
"""Offline, read-only assessment of a completed PublicRateTraceDeviceTest. No media or network access."""
from collections import Counter
from fractions import Fraction
import json
import re
import sys

TARGET = Fraction(2)
LIMIT = TARGET * Fraction(22, 100)


def at_speed(media, wall):
    return wall > 0 and abs(Fraction(media, wall) - TARGET) < LIMIT


def break_reason(name):
    if name.startswith("state:") and name != "state:READY":
        return name
    if name.startswith(("audio-underrun:", "discontinuity:", "pwr:false")):
        return name.split(":")[0]
    if name.startswith("renderer-ready:") and name.endswith("/false"):
        return "renderer-not-ready"
    if name.startswith("suppression:") and name != "suppression:0":
        return "suppressed"
    if name.startswith("parameters:") and Fraction(name.split(":")[1].split("/")[0]) != TARGET:
        return "off-parameter"
    if name == "playing:false":
        return name
    return None


def window(points, events):
    a, b = points[0], points[-1]
    lo, hi = int(a["wall"]), int(b["wall"])
    wall = hi - lo
    media = int(b["raw"]) - int(a["raw"])
    reasons = Counter()
    for t, name in events:
        if lo <= t <= hi:
            why = break_reason(name)
            if why:
                reasons[why] += 1
    if wall < 2000:
        reasons["under-two-seconds"] += 1
    for p in points:
        if (p["state"] != "READY" or p["playing"] != "true" or p["sdkPlaying"] != "true"
                or p["pwr"] != "true" or p["suppression"] != "0"):
            reasons["sample-not-playing-ready"] += 1
        if Fraction(p["sdkRate"]) != TARGET or Fraction(p["nativeRate"]) != TARGET:
            reasons["sample-off-parameter"] += 1
    if any(int(y["wall"]) < int(x["wall"]) or int(y["raw"]) < int(x["raw"])
           for x,y in zip(points, points[1:])):
        reasons["non-monotone"] += 1
    verdict = "interrupted" if reasons else ("matched" if at_speed(media, wall) else "outside-rate")
    return dict(verdict=verdict, media_ms=media, wall_ms=wall, reasons=dict(reasons))


def analyze(log):
    # A reordered/missing row could conceal an intervening BUFFERING event: fail closed.
    samples, events, summaries = {}, [], []
    count = 0
    for line in log.splitlines():
        m = re.search(r"(?:^|\s)RATE_TRACE (\d+) (S|EV|WINDOW|ALL) (.*?)\s*$", line)
        if not m:
            continue
        n, kind, body = m.groups()
        if int(n) != count:
            raise ValueError("Missing, duplicated or reordered observation at " + str(count))
        count += 1
        name = body.split()[0]
        f = dict(re.findall(r"(?:^| )([A-Za-z]+)=([^ ]+)", body))
        if kind == "S":
            # Tap labels repeat during the eight-rate cycle; measurement labels are unique.
            if name.startswith(("start:2.0:", "poll:2.0:", "end:2.0:", "before-play:2.0", "paused:2.0")):
                if name in samples:
                    raise ValueError("Duplicate measurement label")
                samples[name] = f
        elif kind == "EV":
            events.append((int(f["generated"]), name))
        elif kind == "ALL" and f.get("target") == "2.0":
            summaries.append(f)

    before = samples["before-play:2.0"]
    last = samples["end:2.0:3"]
    tap, start, end = map(int, (before["wall"], samples["start:2.0:1"]["wall"], last["wall"]))
    if (len(summaries) != 1 or int(samples["paused:2.0"]["wall"]) < end
            or not any(t <= tap and n.startswith("parameters:2.0/") for t,n in events)
            or not any(tap <= t <= end and n.startswith("pwr:true:") for t,n in events)):
        raise ValueError("Missing complete Media3 parameter, Play and pause evidence")
    windows = []
    for i in range(1, 4):
        keys = [f"start:2.0:{i}", *(f"poll:2.0:{i}:{j}" for j in range(10)), f"end:2.0:{i}"]
        windows.append(window([samples[k] for k in keys], events))
    wall, media = end-tap, int(last["raw"])-int(before["raw"])
    if wall != int(summaries[0]["playTapToLastWallMs"]) or media != int(summaries[0]["playTapToLastRawMs"]):
        raise ValueError("Tap-to-end report disagrees with paired measurements")
    interval = [(t,n) for t,n in events if start <= t <= end]
    cuts = sorted([start, end, *(t for t,n in interval if break_reason(n))])
    first_clean = next((w["verdict"] for w in windows if w["verdict"] != "interrupted"), None)
    # Choose by continuity, not by slope. Keep the full wall-clock denominator AS WELL.
    proven = first_clean == "matched" and at_speed(media, wall)
    return dict(status="verified" if proven else "held", first_continuous_window=first_clean,
                play_to_end=dict(media_ms=media, wall_ms=wall, retained_threshold=at_speed(media, wall)),
                buffering_entries=sum(n == "state:BUFFERING" for _,n in interval),
                audio_underruns=sum(n.startswith("audio-underrun:") for _,n in interval),
                discontinuities=sum(n.startswith("discontinuity:") for _,n in interval),
                max_signal_free_gap_ms=max(b-a for a,b in zip(cuts,cuts[1:])), windows=windows)


if __name__ == "__main__":
    try:
        result = analyze(sys.stdin.read())
    except (KeyError, ValueError, IndexError, ZeroDivisionError) as error:
        print("Incomplete/invalid rate evidence:", error, file=sys.stderr)
        sys.exit(2)
    print(json.dumps(result, indent=2))
    sys.exit(0 if result["status"] == "verified" else 1)
