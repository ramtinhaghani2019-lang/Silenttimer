#!/usr/bin/env bash
# Disposable exact full synthetic transition; use exact 315 baseline and independent QA316/secure317 pair. No owner delivery.
set -euo pipefail
repo="$PWD"; prior="$1"; api="$2"; pkg="com.example.silenttimer.pilot"
test "$prior" = 315
test "$api" = 26 || test "$api" = 35
proof="$repo/transition-proof"; mkdir -p "$proof"
tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' EXIT
export NEXA_PILOT_PASSWORD="$(openssl rand -hex 24)"
tool="$repo/ownerqa-baseline/tools/pilot_sign.py"
apksigner="$(find "$ANDROID_HOME/build-tools" -type f -name apksigner | sort -V | tail -1)"
(cd "$repo/pair" && sha256sum -c SHA256SUMS)
python3 "$tool" init --home "$tmp/key" > "$proof/disposable-cert.txt"
sha(){ sha256sum "$1"|cut -d' ' -f1; }
python3 "$tool" sign --home "$tmp/key" --first --apk "$repo/prior-unsigned.apk" --sha256 "$(sha "$repo/prior-unsigned.apk")" --out "$tmp/prior.apk" > "$proof/sign-prior.txt"
python3 "$tool" sign --home "$tmp/key" --previous "$tmp/prior.apk" --apk "$repo/pair/QA316-unsigned.apk" --sha256 "$(sha "$repo/pair/QA316-unsigned.apk")" --out "$tmp/qa.apk" > "$proof/sign-qa.txt"
python3 "$tool" sign --home "$tmp/key" --previous "$tmp/qa.apk" --apk "$repo/pair/secure317-unsigned.apk" --sha256 "$(sha "$repo/pair/secure317-unsigned.apk")" --out "$tmp/restore.apk" > "$proof/sign-restore.txt"
if python3 "$tool" sign --home "$tmp/key" --previous "$tmp/qa.apk" --apk "$repo/pair/QA316-unsigned.apk" --sha256 "$(sha "$repo/pair/QA316-unsigned.apk")" --out "$tmp/equal.apk" > "$proof/reject-equal.txt" 2>&1; then exit 1; fi
grep -F 'Version must increase' "$proof/reject-equal.txt";test ! -e "$tmp/equal.apk"
if python3 "$tool" sign --home "$tmp/key" --previous "$tmp/restore.apk" --apk "$repo/pair/QA316-unsigned.apk" --sha256 "$(sha "$repo/pair/QA316-unsigned.apk")" --out "$tmp/downgrade.apk" > "$proof/reject-downgrade.txt" 2>&1; then exit 1; fi
grep -F 'Version must increase' "$proof/reject-downgrade.txt";test ! -e "$tmp/downgrade.apk"
if python3 "$tool" sign --home "$tmp/key" --previous "$tmp/qa.apk" --apk "$repo/pair/secure317-unsigned.apk" --sha256 "$(printf 0%.0s {1..64})" --out "$tmp/wrong-digest.apk" > "$proof/reject-digest.txt" 2>&1; then exit 1; fi
grep -F 'Input file digest mismatch' "$proof/reject-digest.txt";test ! -e "$tmp/wrong-digest.apk"
python3 "$tool" init --home "$tmp/wrong-key" > /dev/null
if python3 "$tool" sign --home "$tmp/wrong-key" --previous "$tmp/prior.apk" --apk "$repo/pair/QA316-unsigned.apk" --sha256 "$(sha "$repo/pair/QA316-unsigned.apk")" --out "$tmp/wrong.apk" > "$proof/reject-wrong-key.txt" 2>&1; then exit 1; fi
grep -F 'Pilot certificate mismatch' "$proof/reject-wrong-key.txt";test ! -e "$tmp/wrong.apk"
"$apksigner" sign --ks "$tmp/key/pilot.p12" --ks-key-alias nexa-pilot --ks-pass env:NEXA_PILOT_PASSWORD --key-pass env:NEXA_PILOT_PASSWORD --out "$tmp/fixture.apk" "$repo/pair/fixture-test.apk"
for name in prior qa restore fixture; do
 "$apksigner" verify --verbose --print-certs "$tmp/$name.apk" > "$proof/$name-signature.txt"
 grep -F "certificate SHA-256 digest: $(cat "$tmp/key/pilot.sha256")" "$proof/$name-signature.txt"
done
test "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = "$api"
# No actual phone: require disposable emulator hardware before any install.
adb shell getprop ro.hardware | tr -d '\r' | grep -Ex 'ranchu|goldfish'
if adb shell pm path "$pkg" | grep '^package:'; then echo 'Synthetic Pilot already installed'; exit 1; fi
if adb shell pm path "$pkg.test" | grep '^package:'; then echo 'Synthetic fixture already installed'; exit 1; fi
adb install "$tmp/prior.apk" | tee "$proof/install-prior.txt"
adb install -t "$tmp/fixture.apk" | tee "$proof/install-test.txt"
grep -Fx Success "$proof/install-prior.txt";grep -Fx Success "$proof/install-test.txt"
adb shell pm list instrumentation | grep -F "com.example.silenttimer.pilot.test/androidx.test.runner.AndroidJUnitRunner (target=$pkg)"
run_test(){
 local method="$1" v="$2" log="$3"
 adb shell am force-stop "$pkg"
 # API26 may deny clearing main; diagnostics are read-only, never a prerequisite for tests.
 if ! adb logcat -d -s NexaOwnerQaDiag:I > "$proof/$log.capture-before.txt" 2>&1; then echo "capture diagnostics before unavailable (read-only)" >> "$proof/$log.capture-before.txt"; fi
 local instrument_status=0
 if adb shell am instrument -w -e nexaExpected "$v" -e class "com.example.silenttimer.OwnerQaPilotTransitionFixture#$method" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$proof/$log"; then instrument_status=0; else instrument_status=$?; fi
 if ! adb logcat -d -s NexaOwnerQaDiag:I > "$proof/$log.capture-diagnostics.txt" 2>&1; then echo "capture diagnostics after unavailable (read-only)" >> "$proof/$log.capture-diagnostics.txt"; fi
 test "$instrument_status" -eq 0
 test "$(grep -Fxc 'OK (1 test)' "$proof/$log")" -eq 1
 if grep -E 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed' "$proof/$log"; then exit 1; fi
}

ocr(){
 local name="$1"
 adb shell am force-stop "$pkg"
 adb shell am instrument -w -e class com.example.silenttimer.OcrNativeParityTest "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$proof/$name-ocr.txt"
 # The runner can prefix its first instrumentation status with exactly this
 # class. Parse all three unique status fields; preserve exact canonical values
 # but not emission order (observed API26/35 order differs).
 python3 - "$proof/$name-ocr.txt" "$proof/$name-ocr-values.txt" <<'PY2'
import base64, binascii, re, sys, unicodedata
from pathlib import Path
source, target = map(Path, sys.argv[1:])
log = source.read_text(encoding="utf-8")
lines = log.splitlines()
fields = {}
prefix = r"(?:com\.example\.silenttimer\.OcrNativeParityTest:)?"
pattern = re.compile(prefix + r"INSTRUMENTATION_STATUS: nexa_ocr_(english|persian|png)=([^\s]+)")
assert lines.count("OK (1 test)") == 1, "Expected exactly one successful native OCR test"
assert not any(re.search(r"FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed", line) for line in lines), "Native OCR test failure"
for line in lines:
    if "nexa_ocr_" not in line:
        continue
    match = pattern.fullmatch(line)
    assert match, "Malformed OCR status, wrong class or unrecognized key"
    key, value = match.groups()
    assert key not in fields, "Duplicate OCR status: " + key
    if key == "png":
        assert value == "1450x300", "Unexpected native PNG dimensions"
    else:
        try:
            binary = base64.b64decode(value, validate=True)
            decoded = binary.decode("utf-8", errors="strict")
        except (binascii.Error, UnicodeError) as error:
            raise AssertionError("Invalid OCR base64/UTF-8") from error
        assert base64.b64encode(binary).decode("ascii") == value, "Noncanonical OCR base64"
        assert decoded.strip() and not any(unicodedata.category(c) in ("Cc", "Cs") for c in decoded), "Empty or control-character OCR result"
        if key == "english":
            assert "".join(str(unicodedata.decimal(c)) for c in decoded if c.isdecimal()) == "1234567890", "Unexpected synthetic English digits"
    fields[key] = value
assert set(fields) == {"english", "persian", "png"}, "Missing OCR status fields"
assert lines.count("INSTRUMENTATION_STATUS_CODE: 2") == 1, "Missing or duplicate native status result code"
# Compare these byte-identical complete values between stages on the SAME API.
target.write_text("".join(f"INSTRUMENTATION_STATUS: nexa_ocr_{key}={fields[key]}\n" for key in ("english", "persian", "png")), encoding="utf-8")
PY2
}

run_test seedOnInstalledPredecessor "$prior" seed.txt
run_test verifyInstalledStageDataAndCapture "$prior" verify-secure315.txt
ocr prior
adb install -r "$tmp/qa.apk" | tee "$proof/install-qa.txt";grep -Fx Success "$proof/install-qa.txt"
run_test verifyInstalledStageDataAndCapture 316 verify-qa316.txt
ocr qa
adb install -r "$tmp/restore.apk" | tee "$proof/install-restore.txt";grep -Fx Success "$proof/install-restore.txt"
run_test verifyInstalledStageDataAndCapture 317 verify-secure317.txt
ocr restore
cmp "$proof/prior-ocr-values.txt" "$proof/qa-ocr-values.txt";cmp "$proof/prior-ocr-values.txt" "$proof/restore-ocr-values.txt"
echo 'PASS actual monotonic Pilot 315 → QA316 → secure317, data/UID/auth/protection/receipt capture and OCR parity' > "$proof/result.txt"

