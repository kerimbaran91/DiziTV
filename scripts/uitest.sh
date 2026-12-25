#!/bin/bash
# Bedient die App auf einem virtuellen Android TV nur mit Fernbedienungstasten.
O=uit; mkdir -p $O; P=com.kerim.dizitv
shot(){ timeout 30 adb exec-out screencap -p > $O/$1.png; }
log(){ adb logcat -d -s DiziTV:* AndroidRuntime:E ActivityManager:E > $O/log.txt; }
waitfor(){ for i in $(seq $2); do adb logcat -d -s DiziTV:* | grep -q "$1" && return 0; sleep 1; done; echo "NICHT GESEHEN: $1" >> $O/result.txt; return 1; }
adb install -r /tmp/test.apk > $O/install.txt 2>&1
adb shell dumpsys package com.google.android.webview | grep -m1 versionName > $O/webview.txt; adb logcat -G 8M; adb logcat -c
adb shell am start -n $P/.MainActivity; sleep 8; shot 01_start
adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "https://www.kanald.com.tr/kucuk-aga/bolumler"; sleep 5; shot 02_suche
waitfor "vorbereitet" 150; shot 03_serie; log
adb logcat -c; adb shell input keyevent DPAD_CENTER; sleep 2; shot 04_laden
waitfor "erstes Bild" 60 && echo "OK Fortsetzen-Knopf (vorbereitet)" >> $O/result.txt; adb logcat -d -s DiziTV:* > $O/log1.txt; sleep 8; shot 05_bild
adb shell input keyevent DPAD_CENTER; sleep 2; shot 06_pause; adb shell input keyevent DPAD_CENTER
for i in 1 2 3 4; do adb shell input keyevent DPAD_RIGHT; done; sleep 8; shot 07_gespult
adb shell input keyevent BACK; sleep 5; shot 08_zurueck
adb logcat -c; adb shell input keyevent DPAD_DOWN; sleep 1; adb shell input keyevent DPAD_RIGHT; sleep 1; shot 09_folge2; adb shell input keyevent DPAD_CENTER
waitfor "erstes Bild" 120 && echo "OK Folge aus der Liste (kalt)" >> $O/result.txt; adb logcat -d -s DiziTV:* > $O/log2.txt; sleep 12; shot 10_folge2_bild
adb shell input keyevent BACK; sleep 5; shot 11_fortsetzen
adb logcat -c; adb shell input keyevent DPAD_CENTER; waitfor "erstes Bild" 60 && echo "OK Fortsetzen (gemerkte Adresse)" >> $O/result.txt; adb logcat -d -s DiziTV:* > $O/log3.txt; sleep 4; shot 12_weiter
adb logcat -c; adb shell input keyevent DPAD_DOWN; sleep 1; adb shell input keyevent DPAD_DOWN; sleep 1; adb shell input keyevent DPAD_RIGHT; adb shell input keyevent DPAD_RIGHT; sleep 1; shot 13_knopf; adb shell input keyevent DPAD_CENTER; sleep 2; shot 14_naechste_laedt
waitfor "erstes Bild" 120 && echo "OK Naechste Folge" >> $O/result.txt; adb logcat -d -s DiziTV:* > $O/log4.txt; sleep 10; shot 15_folge3
adb shell input keyevent BACK; sleep 3; adb shell input keyevent BACK; sleep 3; shot 16_home
adb logcat -d -b crash > $O/crash.txt; adb logcat -d | grep -E "ANR in|FATAL EXCEPTION" > $O/anr.txt; cat $O/result.txt
true
