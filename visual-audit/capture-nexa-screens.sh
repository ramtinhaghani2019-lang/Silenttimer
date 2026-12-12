#!/usr/bin/env bash
set -euo pipefail

app_package=com.example.silenttimer.regression
output=visual-results
mkdir -p "$output"
adb shell input keyevent 82

capture() {
    local profile="$1"
    if adb shell pm path "$app_package" | grep -q '^package:'; then
        adb shell pm clear "$app_package"
    fi
    local exit_code=0
    gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true \
        -Pandroid.testInstrumentationRunnerArguments.class=com.example.silenttimer.NexaVisualAuditTest \
        -Pandroid.testInstrumentationRunnerArguments.nexaVisualProfile="$profile" \
        connectedDebugAndroidTest || exit_code=$?
    local screen_dir="$output/$profile"
    mkdir -p "$screen_dir"
    if adb shell "run-as $app_package test -d files/visual-audit/$profile"; then
        adb exec-out run-as "$app_package" tar cf - -C "files/visual-audit/$profile" . > "$output/$profile.tar"
        tar xf "$output/$profile.tar" -C "$screen_dir"
        rm "$output/$profile.tar"
    fi
    if [ "$exit_code" -eq 0 ]; then
        test "$(find "$screen_dir" -type f -name '*.png' | wc -l)" -eq 32
    fi
    return "$exit_code"
}

trap 'adb shell wm size reset; adb shell wm density reset; adb shell settings put system font_scale 1.0' EXIT
capture normal
adb shell wm size 640x1136
adb shell wm density 320
adb shell settings put system font_scale 1.40
capture compact-large-text
