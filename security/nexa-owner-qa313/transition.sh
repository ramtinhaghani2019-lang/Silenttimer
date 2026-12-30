#!/usr/bin/env bash
# Disposable emulator only. Temporary signer deleted after run; never logs its password.
set -euo pipefail
repo="$PWD"; prior="$1"; api="$2"; pkg="com.example.silenttimer.pilot"
test "$prior" = 309 || test "$prior" = 311 || test "$prior" = 312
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
python3 "$tool" sign --home "$tmp/key" --previous "$tmp/prior.apk" --apk "$repo/pair/QA313-unsigned.apk" --sha256 "$(sha "$repo/pair/QA313-unsigned.apk")" --out "$tmp/qa.apk" > "$proof/sign-qa.txt"
python3 "$tool" sign --home "$tmp/key" --previous "$tmp/qa.apk" --apk "$repo/pair/secure314-unsigned.apk" --sha256 "$(sha "$repo/pair/secure314-unsigned.apk")" --out "$tmp/restore.apk" > "$proof/sign-restore.txt"
if python3 "$tool" sign --home "$tmp/key" --previous "$tmp/qa.apk" --apk "$repo/pair/QA313-unsigned.apk" --sha256 "$(sha "$repo/pair/QA313-unsigned.apk")" --out "$tmp/equal.apk" > "$proof/reject-equal.txt" 2>&1; then exit 1; fi
grep -F 'Version must increase' "$proof/reject-equal.txt";test ! -e "$tmp/equal.apk"
if python3 "$tool" sign --home "$tmp/key" --previous "$tmp/restore.apk" --apk "$repo/pair/QA313-unsigned.apk" --sha256 "$(sha "$repo/pair/QA313-unsigned.apk")" --out "$tmp/downgrade.apk" > "$proof/reject-downgrade.txt" 2>&1; then exit 1; fi
grep -F 'Version must increase' "$proof/reject-downgrade.txt";test ! -e "$tmp/downgrade.apk"
if python3 "$tool" sign --home "$tmp/key" --previous "$tmp/qa.apk" --apk "$repo/pair/secure314-unsigned.apk" --sha256 "$(printf 0%.0s {1..64})" --out "$tmp/wrong-digest.apk" > "$proof/reject-digest.txt" 2>&1; then exit 1; fi
grep -F 'Input file digest mismatch' "$proof/reject-digest.txt";test ! -e "$tmp/wrong-digest.apk"
python3 "$tool" init --home "$tmp/wrong-key" > /dev/null
if python3 "$tool" sign --home "$tmp/wrong-key" --previous "$tmp/prior.apk" --apk "$repo/pair/QA313-unsigned.apk" --sha256 "$(sha "$repo/pair/QA313-unsigned.apk")" --out "$tmp/wrong.apk" > "$proof/reject-wrong-key.txt" 2>&1; then exit 1; fi
grep -F 'Pilot certificate mismatch' "$proof/reject-wrong-key.txt";test ! -e "$tmp/wrong.apk"
"$apksigner" sign --ks "$tmp/key/pilot.p12" --ks-key-alias nexa-pilot --ks-pass env:NEXA_PILOT_PASSWORD --key-pass env:NEXA_PILOT_PASSWORD --out "$tmp/fixture.apk" "$repo/pair/fixture-test.apk"
for name in prior qa restore fixture; do
 "$apksigner" verify --verbose --print-certs "$tmp/$name.apk" > "$proof/$name-signature.txt"
 grep -F "certificate SHA-256 digest: $(cat "$tmp/key/pilot.sha256")" "$proof/$name-signature.txt"
done
test "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = "$api"
! adb shell pm path "$pkg" | grep '^package:'
adb install "$tmp/prior.apk" | tee "$proof/install-prior.txt"
adb install -t "$tmp/fixture.apk" | tee "$proof/install-test.txt"
grep -Fx Success "$proof/install-prior.txt";grep -Fx Success "$proof/install-test.txt"
adb shell pm list instrumentation | grep -F "com.example.silenttimer.pilot.test/androidx.test.runner.AndroidJUnitRunner (target=$pkg)"
run_test(){ local method="$1" v="$2" log="$3"; adb shell am force-stop "$pkg"; adb shell am instrument -w -e nexaExpected "$v" -e class "com.example.silenttimer.OwnerQaPilotTransitionFixture#$method" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$proof/$log"; grep -F 'OK (1 test)' "$proof/$log"; ! grep -E 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed' "$proof/$log"; }
ocr(){ local name="$1"; adb shell am force-stop "$pkg"; adb shell am instrument -w -e class com.example.silenttimer.OcrNativeParityTest "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$proof/$name-ocr.txt"; grep -F 'OK (1 test)' "$proof/$name-ocr.txt"; grep -E '^INSTRUMENTATION_STATUS: nexa_ocr_(english|persian|png)=' "$proof/$name-ocr.txt" > "$proof/$name-ocr-values.txt"; test "$(wc -l < "$proof/$name-ocr-values.txt")" -eq 3; }
run_test seedOnInstalledPredecessor "$prior" seed.txt
if [ "$prior" = 312 ]; then run_test verifyInstalledStageDataAndCapture "$prior" verify-secure312.txt; fi
ocr prior
adb install -r "$tmp/qa.apk" | tee "$proof/install-qa.txt";grep -Fx Success "$proof/install-qa.txt"
run_test verifyInstalledStageDataAndCapture 313 verify-qa313.txt
ocr qa
adb install -r "$tmp/restore.apk" | tee "$proof/install-restore.txt";grep -Fx Success "$proof/install-restore.txt"
run_test verifyInstalledStageDataAndCapture 314 verify-secure314.txt
ocr restore
cmp "$proof/prior-ocr-values.txt" "$proof/qa-ocr-values.txt";cmp "$proof/prior-ocr-values.txt" "$proof/restore-ocr-values.txt"
echo 'PASS actual monotonic Pilot predecessor → QA313 → secure314, data/UID/auth/protection/receipt capture and OCR parity' > "$proof/result.txt"
