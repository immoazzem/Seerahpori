#!/usr/bin/env python3
"""Run existing installed test APK on an explicitly isolated emulator. No install/clear/boot."""
import argparse
import os
from pathlib import Path
import re
import secrets
import subprocess
import time

PKG = "dev.mh.seerahpori"
RUNNER = PKG + ".test/androidx.test.runner.AndroidJUnitRunner"
STORE = PKG + ".BookmarkDurabilityDeviceTest"
UI = PKG + ".BookmarkRefusalDeviceTest"

def main():
    p = argparse.ArgumentParser()
    p.add_argument("--serial", required=True)
    p.add_argument("--out", required=True, type=Path)
    opts = p.parse_args()
    if os.environ.get("SEERAH_QA_DISPOSABLE") != "YES" or not re.fullmatch(r"emulator-\d+", opts.serial):
        p.error("Explicit disposable emulator serial and SEERAH_QA_DISPOSABLE=YES required")
    opts.out.mkdir(parents=True, exist_ok=False)
    prefix = ["adb", "-s", opts.serial]

    def adb(*args, timeout=12, check=True):
        return subprocess.run(prefix + list(args), text=True, capture_output=True, timeout=timeout, check=check)

    if adb("get-state").stdout.strip() != "device":
        raise RuntimeError("Emulator is not ready")
    props = {adb("shell", "getprop", prop).stdout.strip() for prop in ("ro.kernel.qemu", "ro.boot.qemu")}
    if "1" not in props:
        raise RuntimeError("Refusing non-emulator target")
    if f"instrumentation:{RUNNER} (target={PKG})" not in adb("shell", "pm", "list", "instrumentation").stdout:
        raise RuntimeError("The exact debug test instrumentation is not already installed")
    uid = adb("shell", "run-as", PKG, "id", "-u").stdout.strip()
    if not uid.isdigit() or int(uid) < 10000:
        raise RuntimeError("Debug application UID not independently verified")

    def shell_instrument(cls, method, args):
        cmd = prefix + ["shell", "am", "instrument", "-w", "-r",
                        "-e", "class", cls+"#"+method, "-e", "qaDisposable", "YES"]
        for key, value in args.items():
            cmd.extend(["-e", key, value])
        return cmd + [RUNNER]

    def marker(id, name):
        return f"files/qa-bookmark-durability-{id}/{name}"

    def read_marker(id, name):
        r = adb("shell", "run-as", PKG, "cat", marker(id, name), check=False)
        return r.stdout.strip() if r.returncode == 0 else None

    def wait_marker(id, name, writer=None, timeout=12, required=True):
        end = time.monotonic() + timeout
        while time.monotonic() < end:
            value = read_marker(id, name)
            if value is not None:
                return value
            if writer is not None and writer.poll() is not None:
                raise RuntimeError(f"Writer exited before {name}")
            time.sleep(0.1)
        if required:
            raise RuntimeError(f"Timed out waiting for {name}")
        return None

    def package_pids():
        return adb("shell", "pidof", PKG, check=False).stdout.split()

    def kill_verified_writer(id, require_live=False):
        pid = read_marker(id, "writerPid")
        if not pid or not pid.isdigit() or int(pid) <= 1:
            raise RuntimeError("No exact writer PID; will not guess a process to kill")
        # Only a PID explicitly published by this run, which still belongs to
        # the exact target package. Never use global force-stop or killall.
        live = pid in package_pids()
        if require_live and not live:
            raise RuntimeError("Deferred writer is not alive at the required kill point")
        if live:
            adb("shell", "run-as", PKG, "kill", "-9", pid)
            print(f"Issued SIGKILL to exact writer PID {pid}", flush=True)
        end = time.monotonic() + 6
        while pid in package_pids() and time.monotonic() < end:
            time.sleep(0.1)
        if pid in package_pids():
            raise RuntimeError(f"Writer PID {pid} still alive")
        return pid

    def assert_single_pass(log_path, code):
        log = log_path.read_text(errors="replace")
        if code != 0 or not re.search(r"OK\s*\(1 test\)", log) or "FAILURES!!!" in log:
            raise RuntimeError(f"Instrumentation failed, inspect {log_path}")

    def one(cls, method, filename, args):
        log = opts.out / filename
        with log.open("w") as stream:
            result = subprocess.run(shell_instrument(cls, method, args), stdout=stream,
                                    stderr=subprocess.STDOUT, timeout=60)
        assert_single_pass(log, result.returncode)

    def case(action, mode):
        id = secrets.token_hex(6)
        args = {"qaId": id, "qaAction": action, "qaMode": mode}
        tag = f"{mode}-{action}"
        writer_log = opts.out / (tag+"-writer.log")
        with writer_log.open("w") as stream:
            writer = subprocess.Popen(shell_instrument(STORE, "writer", args), stdout=stream,
                                      stderr=subprocess.STDOUT)
            try:
                wait_marker(id, "writerPid", writer)
                if mode == "normal":
                    code = writer.wait(timeout=50)
                    assert_single_pass(writer_log, code)
                    ack = wait_marker(id, "ack")
                    if ack != "true true":
                        raise RuntimeError("Normal orderly control did not finish its explicit flush")
                    premature = False
                else:
                    pending = wait_marker(id, "pending", writer)
                    if pending not in ("apply", "commit"):
                        raise RuntimeError("No recognized write boundary")
                    if pending == "apply":
                        # Real product returned from apply, but injected disk work
                        # remains held. Do not release before kill.
                        ack = wait_marker(id, "ack", writer)
                    else:
                        # Give an erroneously early return an opportunity to publish
                        # its own ack; otherwise release synchronous write deliberately.
                        ack = wait_marker(id, "ack", writer, timeout=2, required=False)
                        if ack is None:
                            adb("shell", "run-as", PKG, "touch", marker(id, "release"))
                            ack = wait_marker(id, "ack", writer)
                    if ack not in ("true false", "true true"):
                        raise RuntimeError("Valid fixture mutation was not acknowledged: "+ack)
                    premature = ack == "true false"
                    if pending == "apply" and read_marker(id, "release") is not None:
                        raise RuntimeError("Deferred apply witness is contaminated by release")
                writer_pid = kill_verified_writer(id, require_live=(mode == "deferred"))
                # The intentionally SIGKILLed writer is not a test pass.
                if writer.poll() is None:
                    writer.wait(timeout=15)
                reader_error = None
                try:
                    one(STORE, "reader", tag+"-reader.log", args)
                except Exception as exc:
                    reader_error = str(exc)
                reader_pid = read_marker(id, "readerPid")
                print(f"{tag}: writer={writer_pid} reader={reader_pid} ack={ack} premature={premature}",
                      flush=True)
                if not reader_pid or reader_pid == writer_pid:
                    raise RuntimeError("Distinct cold reader not demonstrated")
                if premature or reader_error:
                    raise RuntimeError(f"Durability gate RED; early ack={premature}; reader={reader_error}")
            finally:
                # Only our marked writer, not any later process. If there is no
                # marker, let the instrumentation's own bounded timeout terminate it.
                if writer.poll() is None:
                    if read_marker(id, "writerPid") is not None:
                        kill_verified_writer(id)
                    try:
                        writer.wait(timeout=35)
                    except subprocess.TimeoutExpired:
                        writer.terminate() # own local adb client; not an app process
                        writer.wait(timeout=5)

    failures = []
    def gate(label, fn):
        try:
            fn()
            print("PASS "+label, flush=True)
        except Exception as exc:
            failures.append(label)
            print("FAIL "+label+": "+str(exc), flush=True)

    gate("malformed-native-editor-and-toast", lambda: one(
        UI, "malformedShelfRefusalRetainsDraftAndSurfacesNotice", "native-refusal.log",
        {"qaId": secrets.token_hex(6)}))
    for mode in ("normal", "deferred"):
        for action in ("save", "delete"):
            gate(mode+"-"+action, lambda action=action, mode=mode: case(action, mode))
    gate("injected-disk-failure-save-and-delete", lambda: one(
        STORE, "diskFailureReportsNoAcknowledgmentForSaveAndDelete", "disk-failure.log",
        {"qaId": secrets.token_hex(6)}))
    print("Failed gates:", failures)
    return 1 if failures else 0

if __name__ == "__main__":
    raise SystemExit(main())
