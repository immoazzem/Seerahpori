#!/usr/bin/env python3
"""Report one disposable emulator marker at a process boundary; never dump the shelf."""
import hashlib
import json
import shlex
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


SIBLING = ("seconds:https://www.seerahpori.com/courses/seerah-shikkha/preview/"
           "8d85ac0f-3ee5-49fb-8fb2-5741e9a69cef")


def exact_value(key, tag):
    # On the disposable upgrade emulator, select one exact XML attribute on-device.
    # No unfiltered shelf, history or recent title/URL is logged.
    query = "run-as " + PACKAGE + " grep -F " + shlex.quote(' name="' + key + '"') + " shared_prefs/shelf.xml"
    result = subprocess.run(["adb", "shell", "-T", query], capture_output=True, timeout=8)
    if result.returncode == 1 and not result.stdout.strip() and not result.stderr.strip():
        return None
    if result.returncode != 0 or result.stderr.strip():
        raise RuntimeError("Cannot read the disposable fixture for comparison")
    item = ElementTree.fromstring(result.stdout.strip())
    if item.tag != tag or item.get("name") != key:
        raise ValueError("Unexpected disposable preference type or name")
    if tag == "string":
        return item.text or ""
    value = item.get("value", "")
    if not value.isdecimal():
        raise ValueError("Invalid public fixture marker")
    return int(value)


def outline_signature():
    snapshot = [exact_value(KEY, "int"), exact_value(SIBLING, "int"), exact_value("last-public", "string")]
    # Presence is significant: absent, zero and an empty recent must not collide.
    return hashlib.sha256(json.dumps(snapshot, ensure_ascii=False).encode("utf-8")).hexdigest()


if __name__ == "__main__":
    if sys.argv[1] == "--outline-signature":
        print(outline_signature(), flush=True)
    else:
        # The label is a checked-in instrumentation class/method, never learner input.
        print("Public fixture marker before " + sys.argv[1] + ": " + marker(), flush=True)
