"""Independent fresh guest Home witness on a disposable Android emulator, no test rule.

Only prints focus, package names, dimensions and allowlisted public Home labels. No screenshot
or XML leaves the ephemeral runner. Uses no account, payment or application flows.
"""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PKG = "dev.mh.seerahpori"
TITLE, SWITCH, ROW = "সীরাহ পড়ি", "EN", "বৃত্তি"


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=25).decode("utf-8", errors="replace")


def snapshot():
    dump = adb("shell", "uiautomator", "dump", "/data/local/tmp/faq-guest-home.xml")
    if "dumped to:" not in dump.lower():
        raise AssertionError("Fresh window XML dump failed")
    root = ET.fromstring(adb("exec-out", "cat", "/data/local/tmp/faq-guest-home.xml"))
    nodes = list(root.iter("node"))
    focus = [x.strip() for x in adb("shell", "dumpsys", "window").splitlines() if "mCurrentFocus=" in x]
    print("FAQ_WINDOW", focus[:1], "root=", nodes[0].get("package") if nodes else None,
          "nodes=", len(nodes), "packages=", sorted({n.get("package", "") for n in nodes}), flush=True)
    return root, bool(focus and PKG + "/" in focus[0])


def label(root, wanted):
    for node in root.iter("node"):
        if (node.get("package") == PKG and
                any(wanted in node.get(k, "").splitlines() for k in ("text", "content-desc"))):
            xy = list(map(int, re.findall(r"-?\d+", node.get("bounds", ""))))
            if len(xy) == 4 and xy[2] > xy[0] and xy[3] > xy[1]:
                return node
    return None


def row_clickable(root, row):
    parents = {child: parent for parent in root.iter() for child in parent}
    while row is not None and row.tag == "node":
        if row.get("clickable") == "true" and row.get("enabled") == "true":
            return True
        row = parents.get(row)
    return False


def main():
    adb("shell", "am", "start", "-W", "-n", PKG + "/.MainActivity")
    for _ in range(4):
        root, focused = snapshot()
        t, s = label(root, TITLE), label(root, SWITCH)
        if focused and t is not None and s is not None and row_clickable(root, s):
            print("FAQ_WINDOW visible exact Bengali title, clickable EN:", t.get("bounds"), s.get("bounds"), flush=True)
            break
        time.sleep(.5)
    else:
        raise AssertionError("Bengali title + English switch in focused guest window not proven")
    width, height = map(int, re.findall(r"(\d+)x(\d+)", adb("shell", "wm", "size"))[-1])
    for _ in range(14):
        row = label(root, ROW)
        if row is not None and focused and row_clickable(root, row):
            print("FAQ_WINDOW exact Bengali scholarship control, clickable ancestor; bounds=", row.get("bounds"), flush=True)
            return
        assert focused, "Scroll restricted to focused guest app"
        adb("shell", "input", "swipe", str(width // 2), str(height * 3 // 4),
            str(width // 2), str(height // 4), "350")
        time.sleep(.3)
        root, focused = snapshot()
    raise AssertionError("Native scholarship row not proven after bounded scrolling")


if __name__ == "__main__":
    main()
