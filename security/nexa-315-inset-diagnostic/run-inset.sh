#!/usr/bin/env bash
# Disposable emulator only. One shell retains exit status and captures our metadata tag even on test failure.
set -euo pipefail
proof=../inset-proof; mkdir -p "$proof"
cleanup(){
 status=$?;trap - EXIT
 # Never collect the entire log buffer or any user/accessibility text.
 set +e
 adb logcat -d -v brief -s NexaInsetQA:I '*:S' | grep -E 'NexaInsetQA.*route=(EmergencyActivity|SmartSilentActivity|SilentHubActivity) stage=' | tail -n 16 > "$proof/geometry.log"
 if [[ $status -eq 0 ]];then
   for route in EmergencyActivity SmartSilentActivity SilentHubActivity; do
     if [[ $(grep -c "route=$route stage=" "$proof/geometry.log") -ne 1 ]]; then echo "Missing or ambiguous route geometry: $route" >&2;status=1;fi
   done
 fi
 exit "$status"
}
trap cleanup EXIT
# Every prior permission/login/financial action remains untouched; read-only route tests only.
selectors=com.example.silenttimer.R03OrbitFocusUiTest#actualEmergencyReadOnly,com.example.silenttimer.R03OrbitFocusUiTest#actualSmartSilentReadOnly,com.example.silenttimer.R03OrbitFocusUiTest#actualSilentHubReadOnly
printf 'Exact native selectors: %s\n' "$selectors"
gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true "-Pandroid.testInstrumentationRunnerArguments.class=$selectors" connectedDebugAndroidTest
