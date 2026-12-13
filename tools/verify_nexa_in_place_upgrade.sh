#!/usr/bin/env bash
set -euo pipefail

pkg=com.example.silenttimer
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

cat > "$tmp/fixtures.xml" <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="account_configured" value="true" />
    <string name="ledger_parties">[{"id":"audit-party","name":"حساب آزمایشی","note":"بررسی به‌روزرسانی"}]</string>
    <string name="ledger_entries">[{"id":"audit-tx","party":"audit-party","date":1767225600000,"kind":"CREDIT","amount":2400520,"note":"نمونهٔ تراکنش"}]</string>
    <string name="assets">[{"id":"audit-asset","name":"دارایی نمونه","type":"سایر","amount":1.25,"buy":3120050,"currency":"تومان","alertAtBuy":true,"alertTarget":3100000,"alertDirection":"both"}]</string>
    <string name="bills">[{"id":"audit-bill","title":"قبض نمونه","amount":120850,"due":1924992000000,"paid":false}]</string>
    <string name="reminders">[{"id":"audit-reminder","title":"یادآور نمونه","when":1924992000000,"active":true}]</string>
    <string name="todos">[{"id":"audit-todo","title":"کار نمونه","done":false}]</string>
    <string name="documents">[{"id":"audit-doc","title":"مدرک نمونه","expiry":1924992000000}]</string>
    <string name="vehicles">[{"id":"audit-car","name":"خودروی نمونه","km":10020}]</string>
    <string name="services">[{"id":"audit-service","vehicle":"audit-car","cost":302000}]</string>
    <string name="home_items">[{"id":"audit-home","title":"سرویس نمونه","cost":201000}]</string>
</map>
XML
printf 'Synthetic Nexa attachment for the in-place upgrade audit.\n' > "$tmp/attachment"

adb install "$1"
adb shell dumpsys package "$pkg" | awk '/versionCode=249 / {ok=1} END {if (!ok) exit 1}'
adb shell "run-as $pkg mkdir -p shared_prefs files/nexa_media/audit"
adb shell -T "run-as $pkg sh -c 'cat > shared_prefs/nexa_store.xml'" < "$tmp/fixtures.xml"
adb shell -T "run-as $pkg sh -c 'cat > files/nexa_media/audit/attachment.img'" < "$tmp/attachment"
adb shell am start -W -n "$pkg/$pkg.MainActivity"
adb shell am force-stop "$pkg"
adb exec-out run-as "$pkg" cat shared_prefs/nexa_store.xml > "$tmp/before.xml"

adb install -r "$2"
adb shell dumpsys package "$pkg" | awk '/versionCode=250 / {ok=1} END {if (!ok) exit 1}'
adb shell am start -W -n "$pkg/$pkg.MainActivity"
adb exec-out run-as "$pkg" cat shared_prefs/nexa_store.xml > "$tmp/after.xml"
adb exec-out run-as "$pkg" cat files/nexa_media/audit/attachment.img > "$tmp/after.attachment"
cmp "$tmp/attachment" "$tmp/after.attachment"

python3 - "$tmp/fixtures.xml" "$tmp/before.xml" "$tmp/after.xml" <<'PY'
import sys
import xml.etree.ElementTree as ET

def values(path):
    return {element.attrib["name"]: (element.text, element.attrib.get("value"))
            for element in ET.parse(path).getroot()}

fixtures, before, after = (values(path) for path in sys.argv[1:])
for key, value in fixtures.items():
    assert before.get(key) == value, f"Build 249 changed fixture {key}"
    assert after.get(key) == value, f"Build 250 changed fixture {key}"
    print(f"PASS: {key}")
print("PASS: attachment retained byte for byte after the in-place update.")
PY
