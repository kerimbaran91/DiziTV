#!/bin/bash
# Alte Version installieren und das Update nur ueber die App einspielen.
O=uit; mkdir -p $O; P=com.kerim.dizitv; shot(){ timeout 30 adb exec-out screencap -p > $O/$1.png; }; ver(){ adb shell dumpsys package $P | grep -m1 versionName; }
adb install /tmp/alt.apk; ver > $O/result.txt; adb logcat -c
adb shell am start -n $P/.MainActivity; sleep 8; shot 1_start
# Serie anlegen, damit die Startseite erscheint
adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "https://www.kanald.com.tr/kucuk-aga/bolumler"; sleep 45; shot 2_serie
adb shell am force-stop $P; sleep 1; adb shell am start -n $P/.MainActivity; sleep 8; shot 3_angebot
adb shell input keyevent DPAD_CENTER; sleep 4; shot 4_erlaubnis
adb shell appops set $P REQUEST_INSTALL_PACKAGES allow; adb shell am force-stop $P; adb shell am force-stop com.android.tv.settings; sleep 1
adb shell am start -n $P/.MainActivity; sleep 8; shot 5_angebot2; adb shell input keyevent DPAD_CENTER; sleep 12; shot 6_system
adb shell input keyevent DPAD_CENTER; sleep 10; shot 7_danach; ver >> $O/result.txt
if ! ver | grep -q 1.5; then adb shell input keyevent DPAD_RIGHT; adb shell input keyevent DPAD_CENTER; sleep 10; shot 8_zweiter_versuch; ver >> $O/result.txt; fi
adb shell am start -n $P/.MainActivity; sleep 6; shot 9_neu; adb logcat -d -b crash > $O/crash.txt; true
