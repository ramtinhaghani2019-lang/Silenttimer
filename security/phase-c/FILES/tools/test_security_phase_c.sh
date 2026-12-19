#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
base=app/src/main/java/com/example/silenttimer
java tools/phase_a_jvm/ParseJava.java "$base"/{PortableBackupPolicy,PortableBackupUtil,NexaStore,SettingsActivity,SmsEmergencyReceiver,UserPresentReceiver,CallStateReceiver,BackgroundReliability,AssetReceiptOcr,NotificationPrivacy,NexaNotificationEngine,ReminderScheduler,TodayNotificationManager,NotificationChannelHelper,NexaApplication,AttachmentStore,NexaListActivity,FileCenterActivity,NexaWidgetProvider}.java app/src/androidTest/java/com/example/silenttimer/SecurityHardeningPhaseCTest.java tools/phase_c_upgrade/PhaseCUpgradeFixture.java
python3 tools/test_phase_c_contract.py
