#!/usr/bin/env bash
set -euo pipefail

app_package=com.example.silenttimer.regression
output=visual-results
mkdir -p "$output"
adb shell input keyevent 82
gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true assembleDebug assembleDebugAndroidTest
adb install -g app/build/outputs/apk/debug/app-debug.apk
adb install -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
runner=$(adb shell pm list instrumentation "$app_package" | awk '/^instrumentation:/ {sub(/^instrumentation:/,""); print $1}')
test -n "$runner"

capture() {
    local profile="$1"
    adb shell pm clear "$app_package"
    local screen_dir="$output/$profile"
    mkdir -p "$screen_dir"
    adb logcat -c
    local adb_result=0
    adb shell am instrument -w -r \
        -e class com.example.silenttimer.NexaVisualAuditTest \
        -e nexaVisualProfile "$profile" "$runner" | tee "$output/$profile-instrumentation.txt" || adb_result=$?
    adb logcat -d -s NexaVisualAudit:I AndroidRuntime:E > "$output/$profile-logcat.txt"
    if adb shell "run-as $app_package test -d files/visual-audit/$profile"; then
        adb exec-out run-as "$app_package" tar cf - -C "files/visual-audit/$profile" . > "$output/$profile.tar"
        tar xf "$output/$profile.tar" -C "$screen_dir"
        rm "$output/$profile.tar"
    fi
    test "$adb_result" -eq 0
    grep -F 'OK (1 test)' "$output/$profile-instrumentation.txt"
    test "$(find "$screen_dir" -type f -name '*.png' | wc -l)" -eq 38
}

trap 'adb shell wm size reset; adb shell wm density reset; adb shell settings put system font_scale 1.0' EXIT
capture normal
adb shell wm size 640x1136
adb shell wm density 320
adb shell settings put system font_scale 1.40
capture compact-large-text
