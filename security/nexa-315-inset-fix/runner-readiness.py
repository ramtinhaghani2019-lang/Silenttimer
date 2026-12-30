#!/usr/bin/env python3
"""Strict CI boot/API gate and separate bounded read-only window diagnostic."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import time
import stat
import zipfile

NATIVE_INVENTORY = "1803cb3df3bd7a210b6ae20f2cbfe9a4fdea90fb13bf9958a1730e90ad70a44b"
NATIVE_TARBALL = "a3c83bf1daff5ebf8f2893573fd62d0db27e7c1121fae30fe3175ee5e275b107"
AAR_NAME = "tesseract4android-4.9.0-nexa-png-1.6.59.aar"
SOURCE_MANIFEST = "99c53357f08679ffed620e9d6b209c5a3ae6d45303a61de5dd07b2603928bb1c"
COMP = r"[A-Za-z0-9_]+(?:\.[A-Za-z0-9_]+)*/[A-Za-z0-9_.$]+"
WINDOW = re.compile(r"^\s*mCurrentFocus=Window\{[0-9a-fA-F]+ u0 (" + COMP + r")\}\s*$")
ACTIVITY = re.compile(r"^\s*mFocusedApp=ActivityRecord\{[0-9a-fA-F]+ u0 (" + COMP + r")(?:\s+[^}]*)?\}\s*$")

def canonical(component):
    pkg, name = component.split("/", 1)
    return pkg + "/" + (pkg + name if name.startswith(".") else name)

def resolve_home(raw):
    candidates = [canonical(s.strip()) for s in raw.splitlines() if re.fullmatch(COMP, s.strip())]
    return candidates[0] if len(candidates) == 1 and not candidates[0].startswith(("android/", "com.android.systemui/")) else None

def focus(raw, home):
    windows, apps = [], []
    window_lines, app_lines = [], []
    for line in raw.splitlines():
        stripped = line.strip()
        if stripped.startswith("mCurrentFocus="):
            window_lines.append(line)
            m = WINDOW.fullmatch(line)
            if m:
                windows.append(canonical(m[1]))
        if stripped.startswith("mFocusedApp="):
            app_lines.append(line)
            m = ACTIVITY.fullmatch(line)
            if m:
                apps.append(canonical(m[1]))
    # Unknown, null, duplicate or multiple-display focus owners are not readiness.
    if len(window_lines) != 1 or len(app_lines) != 1 or len(windows) != 1 or len(apps) != 1:
        return None, "unknown-or-ambiguous"
    if not home or windows[0] != apps[0] or windows[0] != home:
        return None, "not-resolved-launcher"
    return windows[0], "launcher-focused"

def verify_source(root):
    root = Path(root)
    assert root.is_dir()
    entries = {}
    for p in root.rglob("*"):
        assert not p.is_symlink(), "unexpected symlink"
        if p.is_file():
            entries[p.relative_to(root).as_posix()] = hashlib.sha256(p.read_bytes()).hexdigest()
    digest = hashlib.sha256((json.dumps(entries, indent=2, sort_keys=True) + "\n").encode()).hexdigest()
    assert len(entries) == 845 and digest == SOURCE_MANIFEST, (len(entries), digest)
    print(json.dumps({"files": len(entries), "manifestSha256": digest, "exact": True}))


def sha(data):
    return hashlib.sha256(data).hexdigest()

def verify_native(root):
    root = Path(root)
    expected_names = {AAR_NAME, AAR_NAME+".sha256", "native-build-evidence.json", "libpng-1.6.59-source.tar.gz"}
    assert root.is_dir() and sorted(p.name for p in root.iterdir()) == sorted(expected_names), "native root inventory mismatch"
    assert all(p.is_file() and not p.is_symlink() for p in root.iterdir()), "unexpected native root file type"
    aar = root / AAR_NAME
    report_path = root / "native-build-evidence.json"
    report = json.loads(report_path.read_text())
    tar_sha = sha((root / "libpng-1.6.59-source.tar.gz").read_bytes())
    aar_sha = sha(aar.read_bytes())
    assert tar_sha == NATIVE_TARBALL == report["source_archive_sha256"], "native source mismatch"
    assert aar_sha == report["generated_aar_sha256"] == (root / (AAR_NAME+".sha256")).read_text().strip(), "current native AAR hash/provenance mismatch"
    # Exact canonical names/types/content. Container timestamps/compression and
    # non-type mode bits are not payload; the established verifier runs separately.
    entries = {}
    files = dirs = 0
    with zipfile.ZipFile(aar) as z:
        assert z.testzip() is None, "AAR CRC failure"
        for info in z.infolist():
            name = info.filename
            parts = name.rstrip("/").split("/")
            assert name and all(p not in ("", ".", "..") for p in parts) and "\\" not in name, "unsafe AAR path"
            assert name not in entries and not (info.flag_bits & 1), "duplicate/encrypted AAR entry"
            typ = stat.S_IFMT(info.external_attr >> 16)
            if info.is_dir():
                assert typ in (0, stat.S_IFDIR) and info.file_size == 0, "wrong AAR directory type"
                kind = "directory"
                dirs += 1
            else:
                assert typ in (0, stat.S_IFREG), "wrong AAR file type"
                kind = "file"
                files += 1
            data = z.read(info)
            assert len(data) == info.file_size
            entries[name] = {"kind": kind, "bytes": len(data), "sha256": sha(data)}
    canonical = sha((json.dumps(entries, indent=2, sort_keys=True)+"\n").encode())
    assert len(entries) == 27 and files == 22 and dirs == 5 and canonical == NATIVE_INVENTORY, "native canonical inventory/payload mismatch"
    print(json.dumps({"entries":len(entries), "files":files, "dirs":dirs, "canonicalInventorySha256":canonical,
                      "currentAarSha256":aar_sha, "currentProvenanceSha256":sha(report_path.read_bytes()),
                      "sourceTarSha256":tar_sha, "exact":True}))


def query(deadline, *args):
    timeout = min(4.0, deadline - time.monotonic())
    if timeout <= 0:
        return ""
    # No raw shell output or title is emitted; only allowlisted status below.
    try:
        p = subprocess.run(["adb", "shell", *args], capture_output=True, text=True, errors="replace", timeout=timeout, check=False)
        return p.stdout if p.returncode == 0 else ""
    except (subprocess.TimeoutExpired, OSError):
        return ""

def probe(api, out):
    # Boot/API are the only strict environment preconditions. Their time budget
    # cannot be consumed by unsupported optional HOME/window dump metadata.
    deadline = time.monotonic() + 45
    boot_samples = []
    consecutive = 0
    while time.monotonic() < deadline:
        actual_api = query(deadline, "getprop", "ro.build.version.sdk").strip()
        boot = query(deadline, "getprop", "sys.boot_completed").strip()
        matches = actual_api == str(api) and boot == "1"
        boot_samples.append({"elapsedMs": 45000 - max(0, int((deadline-time.monotonic())*1000)),
                             "apiMatches": actual_api == str(api), "bootComplete": boot == "1"})
        consecutive = consecutive + 1 if matches else 0
        if consecutive >= 2:
            break
        time.sleep(min(1.0, max(0, deadline-time.monotonic())))
    boot_passed = consecutive >= 2

    # Window ownership is a diagnostic only. Observe up to two bounded samples;
    # unsupported layouts / overlays remain explicitly unresolved. This does
    # not attest readiness and does not replace any in-app native focus check.
    focus_samples = []
    window_result = "not-run-boot-api-unproven"
    if boot_passed and api == 26:
        window_result = "not-requested-api26"
    elif boot_passed:
        window_deadline = time.monotonic() + 12
        for attempt in range(2):
            if time.monotonic() >= window_deadline:
                break
            home = resolve_home(query(window_deadline, "cmd", "package", "resolve-activity", "--brief", "-a", "android.intent.action.MAIN", "-c", "android.intent.category.HOME"))
            owner, state = focus(query(window_deadline, "dumpsys", "-t", "3", "window"), home)
            focus_samples.append({"state": state, "launcher": owner})
            if attempt == 0:
                time.sleep(min(1.0, max(0, window_deadline-time.monotonic())))
        if len(focus_samples) == 2 and focus_samples[0]["launcher"] and focus_samples[0]["launcher"] == focus_samples[1]["launcher"]:
            window_result = "launcher-observed-two-samples-not-readiness-proof"
        else:
            window_result = "unresolved-diagnostic-only-not-readiness-proof"

    proof = {"api": api, "bootPreconditionPassed": boot_passed,
             "bootSamples": boot_samples, "windowDiagnostic": window_result,
             "windowSamples": focus_samples}
    Path(out).write_text(json.dumps(proof, indent=2)+"\n")
    print(json.dumps(proof))
    assert boot_passed, "CI boot/API precondition unproven; no tests skipped or accepted"

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--source")
    parser.add_argument("--native")
    parser.add_argument("--api", type=int, choices=[26,34,35])
    parser.add_argument("--out")
    args = parser.parse_args()
    if args.source and not args.native and args.api is None and not args.out:
        verify_source(args.source)
    elif args.native and not args.source and args.api is None and not args.out:
        verify_native(args.native)
    elif args.api and args.out and not args.source and not args.native:
        probe(args.api, args.out)
    else:
        parser.error("choose --source, --native or --api/--out")
