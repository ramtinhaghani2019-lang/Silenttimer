#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
base=app/src/main/java/com/example/silenttimer
compiler=(java -m jdk.compiler/com.sun.tools.javac.Main)
if command -v javac >/dev/null; then compiler=(javac); fi
java tools/phase_a_jvm/ParseJava.java "$base"/{AuthThrottlePolicy,AuthAttemptLimiter,SessionState,SecurityGate,EmailRecoveryClient,NexaApplication,AssetsActivity,MainActivity,UnlockActivity,SecurityActivity,SettingsActivity,VaultActivity,AccountSetupActivity,TheftAlarmActivity,NexaStore}.java app/src/androidTest/java/com/example/silenttimer/SecurityHardeningPhaseBTest.java
"${compiler[@]}" -d "$tmp" "$base"/{AuthThrottlePolicy,SessionState}.java tools/phase_b_jvm/PhaseBSmoke.java
java -cp "$tmp" com.example.silenttimer.PhaseBSmoke
