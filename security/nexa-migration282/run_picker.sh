#!/usr/bin/env bash
# This script requires an isolated disposable CI emulator. No user or production device/credential.
set -euo pipefail
source_dir=$(realpath "$1"); dest_dir=$(realpath "$2"); fixture=$(realpath "$3"); evidence=$(realpath -m "$4")
mkdir -p "$evidence"
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
src=com.example.silenttimer.regression; dst=com.example.silenttimer.pilot
runner=androidx.test.runner.AndroidJUnitRunner
fixture_class=com.example.silenttimer.PickerMigrationFixture
adb shell getprop ro.kernel.qemu | tr -d '\r' | grep -Fx 1
adb shell getprop ro.build.version.sdk | tee "$evidence/api.txt"
if adb shell pm path "$src" | grep -q '^package:' || adb shell pm path "$dst" | grep -q '^package:'; then echo 'Expected fresh test emulator' >&2; exit 1; fi
cp "$fixture" "$source_dir/app/src/androidTest/java/com/example/silenttimer/PickerMigrationFixture.java"
cp "$fixture" "$dest_dir/app/src/androidTest/java/com/example/silenttimer/PickerMigrationFixture.java"
# Only isolated test checkout: make debug instrumentation target the Pilot package.
python3 - "$dest_dir/app/build.gradle" <<'PY'
import sys,pathlib
p=pathlib.Path(sys.argv[1]);s=p.read_text();old="if (project.hasProperty('nexaRegressionOnly')) applicationIdSuffix '.regression'";assert s.count(old)==1;p.write_text(s.replace(old,"if (project.hasProperty('nexaRegressionOnly')) applicationIdSuffix (pilotBuild ? '.pilot' : '.regression')"))
PY
cp -r "$dest_dir/ocr-native" "$source_dir/"
(cd "$source_dir"; gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true assembleRelease assembleDebugAndroidTest)
(cd "$dest_dir"; gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true -PnexaPilot=true assembleRelease assembleDebugAndroidTest)
srcapk="$source_dir/app/build/outputs/apk/release/app-release.apk"; srctest="$source_dir/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
dstunsigned="$dest_dir/app/build/outputs/apk/release/app-release-unsigned.apk"; dsttest="$dest_dir/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
aapt=$(find "$ANDROID_HOME/build-tools" -type f -name aapt | sort -V | tail -1)
apksigner=$(find "$ANDROID_HOME/build-tools" -type f -name apksigner | sort -V | tail -1)
# Separate, disposable test certificate for both destination target and instrumentation.
export NEXA_MIGRATION_TEST_PASSWORD=$(openssl rand -hex 24)
keytool -genkeypair -keystore "$work/pilot.p12" -storetype PKCS12 -alias migration-test -storepass:env NEXA_MIGRATION_TEST_PASSWORD -keypass:env NEXA_MIGRATION_TEST_PASSWORD -keyalg RSA -keysize 3072 -validity 1 -dname 'CN=Isolated Synthetic Migration Test Only'
sign(){ "$apksigner" sign --ks "$work/pilot.p12" --ks-key-alias migration-test --ks-pass env:NEXA_MIGRATION_TEST_PASSWORD --key-pass env:NEXA_MIGRATION_TEST_PASSWORD --out "$2" "$1"; }
sign "$dstunsigned" "$work/pilot.apk"; sign "$dsttest" "$work/pilot-test.apk"
unset NEXA_MIGRATION_TEST_PASSWORD
"$aapt" dump badging "$srcapk" > "$evidence/source-badging.txt"; "$aapt" dump badging "$work/pilot.apk" > "$evidence/destination-badging.txt"
grep -F "package: name='$src' versionCode='280'" "$evidence/source-badging.txt"; grep -F "package: name='$dst' versionCode='282'" "$evidence/destination-badging.txt"
! grep -F application-debuggable "$evidence/source-badging.txt"; ! grep -F application-debuggable "$evidence/destination-badging.txt"
for pair in "source:$srcapk" "destination:$work/pilot.apk" "source-test:$srctest" "destination-test:$work/pilot-test.apk"; do "$apksigner" verify --print-certs "${pair#*:}" > "$evidence/${pair%%:*}-cert.txt"; done
cert(){ sed -nE 's/^(Signer #[0-9]+|V[0-9]+(\.[0-9]+)? Signer:) certificate SHA-256 digest: ([[:xdigit:]]{64})[[:space:]]*$/\3/p' "$evidence/$1-cert.txt" | tr '[:upper:]' '[:lower:]' | sort -u; }
[[ $(cert source) =~ ^[0-9a-f]{64}$ && $(cert destination) =~ ^[0-9a-f]{64}$ ]]
test "$(cert source)" != "$(cert destination)"
test "$(cert source)" = "$(cert source-test)"
test "$(cert destination)" = "$(cert destination-test)"
adb install "$srcapk" | tee "$evidence/install-source.txt"; adb install "$srctest" | tee "$evidence/install-source-test.txt"
adb install "$work/pilot.apk" | tee "$evidence/install-destination.txt"; adb install "$work/pilot-test.apk" | tee "$evidence/install-destination-test.txt"
adb shell pm list instrumentation | tr -d '\r' | tee "$evidence/instrumentation.txt"
grep -F "instrumentation:$src.test/$runner (target=$src)" "$evidence/instrumentation.txt"
grep -F "instrumentation:$dst.test/$runner (target=$dst)" "$evidence/instrumentation.txt"
run(){ local pkg=$1 method=$2; shift 2; adb shell am instrument -w -e class "$fixture_class#$method" "$@" "$pkg.test/$runner" | tr -d '\r'; }

# Only actual DocumentsUI UI actions create files; no raw payload via instrumentation.
run "$src" sourcePickerExport | tee "$evidence/source-picker.txt"
grep -F 'OK (1 test)' "$evidence/source-picker.txt"
for label in 'cancel picker' 'general export via picker' 'multi-MiB media export via picker' 'vault export via picker'; do grep -F "PICKER_STAGE=$label" "$evidence/source-picker.txt"; done
# Inspect the actual filenames chosen by the system; Android versions may append MIME extensions.
# Only this isolated emulator's three synthetic prefix matches are read; preserve the real display names.
declare -A names
for kind in General Photos Vault; do
  mapfile -t matches < <(adb shell "find /sdcard/Download -maxdepth 1 -type f -name 'Nexa_QA_${kind}.*'" | tr -d '\r')
  if [[ ${#matches[@]} != 1 ]]; then echo "Expected exactly one synthetic $kind file" >&2; adb shell "find /sdcard/Download -maxdepth 1 -type f -name 'Nexa_QA_*'" | tr -d '\r' > "$evidence/synthetic-filenames.txt"; exit 1; fi
  path=${matches[0]}; name=${path##*/}
  [[ $name =~ ^Nexa_QA_${kind}\.[A-Za-z0-9.]+$ ]]; names[$kind]=$name
  size=$(adb shell stat -c %s "$path" | tr -d '\r')
  [[ $size =~ ^[0-9]+$ ]]; test "$size" -gt 0
  echo "$name: $size bytes" >> "$evidence/file-sizes.txt"
  if [[ $kind == Photos ]]; then test "$size" -gt 2097152; fi
done
adb shell am force-stop "$src"
run "$src" verifySourceStillPresent | tee "$evidence/source-before-import.txt"
grep -F 'OK (1 test)' "$evidence/source-before-import.txt"
digest=$(sed -nE 's/^.*SYNTHETIC_PHOTO_SHA256=([0-9a-f]{64}).*$/\1/p' "$evidence/source-before-import.txt" | sort -u)
[[ $digest =~ ^[0-9a-f]{64}$ ]]
run "$dst" destinationPickerImport -e expectedPhotoDigest "$digest" -e generalFile "${names[General]}" -e mediaFile "${names[Photos]}" -e vaultFile "${names[Vault]}" | tee "$evidence/destination-picker.txt"
grep -F 'OK (1 test)' "$evidence/destination-picker.txt"
for label in 'general import via picker and explicit review' 'multi-MiB media restore verified' 'vault restore and destination identity verified'; do grep -F "PICKER_STAGE=$label" "$evidence/destination-picker.txt"; done
adb shell am force-stop "$dst"
run "$dst" verifyDestinationAfterRestart | tee "$evidence/destination-after-restart.txt"
grep -F 'OK (1 test)' "$evidence/destination-after-restart.txt"
run "$src" verifySourceStillPresent | tee "$evidence/source-after-transfer.txt"
grep -F 'OK (1 test)' "$evidence/source-after-transfer.txt"
adb shell pm path "$src" | grep '^package:' > "$evidence/source-still-installed.txt"
adb shell pm path "$dst" | grep '^package:' > "$evidence/destination-still-installed.txt"
echo 'PASS actual DocumentsUI cancellation, general/media/vault migration, multi-MiB synthetic image exact digest and both app data verified after restart' | tee "$evidence/result.txt"
