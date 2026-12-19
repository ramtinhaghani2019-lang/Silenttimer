#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
compiler=(java -m jdk.compiler/com.sun.tools.javac.Main)
if command -v javac >/dev/null; then compiler=(javac); fi
base=app/src/main/java/com/example/silenttimer
java tools/phase_a_jvm/ParseJava.java "$base"/{VaultCrypto,VaultBackupUtil,VaultActivity,NexaStore,SettingsActivity,AccountSetupActivity,SecurityActivity,UnlockActivity}.java app/src/androidTest/java/com/example/silenttimer/SecurityHardeningPhaseATest.java
"${compiler[@]}" -d "$tmp" "$base/VaultCrypto.java" "$base/SecurityUtil.java" $(find tools/phase_a_jvm/android tools/phase_a_jvm/com -name '*.java' -print)
java -cp "$tmp" com.example.silenttimer.CryptoSmoke
