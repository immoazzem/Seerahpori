#!/usr/bin/env python3
"""Report one disposable emulator marker at a process boundary; never dump the shelf."""
import subprocess
import sys
from xml.etree import ElementTree

PACKAGE = "dev.mh.seerahpori"
KEY = ("seconds:https://www.seerahpori.com/courses/seerah-shikkha/preview/"
       "deccc9a1-20f1-462a-a45c-decde42f6f90")


def marker():
    try:
        # Filter on the device. No history, names, account data, or other pref rows are read.
        result = subprocess.run(
            ["adb", "shell", "-T", "run-as", PACKAGE, "grep", "-F", KEY, "shared_prefs/shelf.xml"],
            capture_output=True, timeout=8, check=False,
        )
        if result.returncode == 1 and not result.stdout.strip() and not result.stderr.strip():
            return "absent"
        if result.returncode != 0:
            return "unavailable"
        item = ElementTree.fromstring(result.stdout.strip())
        if item.tag == "int" and item.get("name") == KEY and item.get("value", "").isdecimal():
            return item.get("value") + "s"
    except (OSError, subprocess.TimeoutExpired, ElementTree.ParseError):
        pass
    return "unavailable"


if __name__ == "__main__":
    # The label is a checked-in instrumentation class/method, never learner input.
    print("Public fixture marker before " + sys.argv[1] + ": " + marker(), flush=True)
