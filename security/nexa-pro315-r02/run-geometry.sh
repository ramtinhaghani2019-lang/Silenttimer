#!/usr/bin/env bash
# Existing gradle invocation, wrapped only for synthetic inset evidence.
set -euo pipefail
api="$1"; proof="$2"; shift 2
[[ "$api" = 26 || "$api" = 34 || "$api" = 35 ]]
[[ "$#" -gt 0 ]]
mkdir -p "$proof"
adb shell getprop ro.build.version.sdk | tr -d '\r' > "$proof/api-before.txt"
[[ "$(cat "$proof/api-before.txt")" = "$api" ]]
adb logcat -v brief -T 1 -s NexaInsetQA:I '*:S' > "$proof/geometry.log" &
log_pid=$!
cleanup(){
    status=$?; trap - EXIT
    set +e
    if ! kill -0 "$log_pid" 2>/dev/null; then
        echo 'Inset evidence stream ended before test completion' >&2
        [[ "$status" -ne 0 ]] || status=1
    else
        kill "$log_pid" 2>/dev/null || { [[ "$status" -ne 0 ]] || status=1; }
    fi
    wait "$log_pid" 2>/dev/null
    if [[ "$api" = 26 ]];then
        adb logcat -d -v brief -s NexaRegWindowDiag:I '*:S' > "$proof/registration.log"
    fi
    if [[ "$status" -eq 0 ]];then
        adb shell getprop ro.build.version.sdk | tr -d '\r' > "$proof/api-after.txt"
        [[ "$(cat "$proof/api-after.txt")" = "$api" ]] || status=1
    fi
    if [[ "$status" -eq 0 ]];then
        python3 - "$api" "$proof/geometry.log" <<'PY2'
import collections,itertools,re,sys
api=sys.argv[1]
wanted=set(itertools.product(("EmergencyActivity","SmartSilentActivity","SilentHubActivity"),("orbit","classic"),("dark","light")))
rows=[]
for line in open(sys.argv[2],encoding="utf-8"):
    if "route=" not in line:continue
    match=re.search(r"route=(\w+) theme=(\w+) tone=(\w+) stage=(\w+) focus=(\w+)(.*)$",line)
    assert match is not None,line
    route,theme,tone,stage,focus,tail=match.groups()
    assert stage==focus=="true",line
    if api in ("26","34"):
        assert tail.strip()=="legacyColorAndPadding=true",line
    else:
        assert all(x in tail for x in (" status="," cutout="," combined="," metrics="," visibleFrame="," decor={"," outer={"," scroll={"," row={"," heading={"," back={")),line
    rows.append((route,theme,tone))
counts=collections.Counter(rows)
assert len(rows)==12 and set(counts)==wanted and all(n==1 for n in counts.values()),counts
print("PASS API"+api+" exactly 12 actual route/theme inset evidence records")
PY2
        [[ "$?" -eq 0 ]] || status=1
    fi
    exit "$status"
}
trap cleanup EXIT
kill -0 "$log_pid"
"$@"
