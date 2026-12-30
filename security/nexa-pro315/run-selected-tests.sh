#!/usr/bin/env bash
# One shell: emulator runner executes each top-level script line separately.
set -euo pipefail
api="$1"
payload="$(cd "$(dirname "$0")" && pwd)"
selectors="$(python3 - "$payload/expected-tests.json" "$api" <<'PY2'
import json,re,sys
api=sys.argv[2];assert api in ("26","35")
rows=json.load(open(sys.argv[1]))[api]
pairs=[(cls,name) for cls,names in rows.items() for name in names]
count={"26":30,"35":31}[api];assert len(pairs)==len(set(pairs))==count
assert all(re.fullmatch(r"com\.example\.silenttimer\.[A-Za-z0-9_]+",c) and re.fullmatch(r"[A-Za-z0-9_]+",n) for c,n in pairs)
print(",".join(c+"#"+n for c,n in pairs))
PY2
)"
test -n "$selectors"
printf 'Exact requested API%s Android methods: %s\n' "$api" "$selectors"
gradle --no-daemon -Pandroid.useAndroidX=true -PnexaRegressionOnly=true "-Pandroid.testInstrumentationRunnerArguments.class=$selectors" connectedDebugAndroidTest
