#!/usr/bin/env bash
# Preserve the exact original gate status, independently capture sanitized metadata.
set -euo pipefail
if bash ../security/nexa-pro315-r02/run-geometry.sh 26 ../diagnostic-proof/inset bash ../security/nexa-pro315/run-selected-tests.sh 26; then
    result=0
else
    result=$?
fi
if ! adb logcat -d -v brief -s NexaBackDiag:I '*:S' > ../diagnostic-proof/back-metadata.log; then
    echo 'Diagnostic log capture failed' >&2
    exit 1
fi
if [[ "$result" -eq 0 ]]; then
    grep -F 'history-passed[0]' ../diagnostic-proof/back-metadata.log
    grep -F 'modal-passed[0]' ../diagnostic-proof/back-metadata.log
fi
exit "$result"
