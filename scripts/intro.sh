#!/bin/bash
# Intro ueberspringen: Fenster, Knopf, direkt ueberspringen, Neustart, zu kurze Folge, Webseiten-Player, Kanal D.
adb(){ timeout 60 "$(which adb)" "$@"; }
O=uit; mkdir -p $O; P=com.kerim.dizitv; adb logcat -G 8M; S=http://10.0.2.2:8000
shot(){ adb exec-out screencap -p > $O/$1.png; }
lg(){ adb logcat -d -s DiziTV:*; }
k(){ for x in "$@"; do adb shell input keyevent $x; sleep 0.8; done; }
mal(){ for i in $(seq $1); do adb shell input keyevent $2; sleep 0.3; done; }
wart(){ for i in $(seq $2); do lg | grep -qE -- "$1" && return 0; sleep 1; done; return 1; }
pruef(){ if wart "$1" $2; then echo "OK $3" >> $O/result.txt; else echo "FEHLT: $3" >> $O/result.txt; lg | grep -v Messung | tail -6 >> $O/result.txt; fi; }
nicht(){ if lg | grep -qE -- "$1"; then echo "FEHLT: $2" >> $O/result.txt; lg | grep -E -- "$1" | tail -3 >> $O/result.txt; else echo "OK $2" >> $O/result.txt; fi; }
sichern(){ { echo "== $1"; lg; } >> $O/protokoll.txt; }
xml(){ adb shell uiautomator dump /sdcard/u.xml > /dev/null; adb shell cat /sdcard/u.xml; }
hat(){ xml > /tmp/h.xml; grep -qE "text=\"$1\"" /tmp/h.xml && echo "OK $2" >> $O/result.txt || { echo "FEHLT: $2" >> $O/result.txt; grep -oE 'text="[^"]+"' /tmp/h.xml | head -12 >> $O/result.txt; }; }
raus(){ for i in 1 2 3; do k BACK; sleep 1; xml | grep -q "Folgen aktualisieren" && return; done; }
send(){ adb logcat -c; adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "$1" > /dev/null; }
probe(){ k DPAD_CENTER; wart "Inhalt: |Erste Medienquelle|laeuft in der Seite" 40; sleep 7; k DPAD_CENTER; wart "erstes Bild" 40; sleep 3; }
adb install -r /tmp/test.apk; adb shell am start -n $P/.MainActivity; sleep 45; adb shell am force-stop $P; adb shell am start -n $P/.MainActivity; sleep 6
send $S/bilder2; wart "Folgen fertig: 4" 40; sleep 3; shot 01_serie; hat "Intro" "Knopf Intro auf der Serienseite"
k DPAD_RIGHT DPAD_CENTER; sleep 1; shot 02_fenster; k DPAD_RIGHT DPAD_RIGHT DPAD_LEFT DPAD_LEFT DPAD_DOWN; mal 15 DPAD_LEFT; sleep 1; shot 03_eingestellt; k DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_CENTER; pruef "Intro Bilder2: 45000$" 5 "Zeit eingestellt und gespeichert"; sleep 1; shot 04_gespeichert; hat "Intro  ·  00:45" "Zeit steht auf dem Knopf"
adb logcat -c; k DPAD_LEFT; probe; nicht "Intro-Knopf da" "Beim Testen der Quelle kein Knopf"; k DPAD_CENTER; pruef "Quelle gewaehlt" 10 "Quelle gewaehlt"; pruef "Intro-Knopf da" 5 "Knopf nach der Quellenwahl"; k DPAD_CENTER; pruef "Intro uebersprungen: .* -> 45000" 3 "OK springt zur Minute"; sleep 2; shot 05_gesprungen; nicht "Pause" "Folge laeuft weiter"; sichern f1
adb logcat -c; k MEDIA_NEXT; pruef "erstes Bild" 40 "Folge 2 startet"; pruef "erstes Bild.*Stelle [0-9]{1,3}$" 1 "Ohne Haken von vorne"; pruef "Intro-Knopf da" 5 "Knopf bei Folge 2"; sleep 1; shot 06_knopf_mit_leiste; sleep 5; shot 07_knopf; pruef "Intro-Knopf weg" 15 "Knopf verschwindet"; shot 08_weg; adb logcat -c; k DPAD_UP; pruef "Intro-Knopf da" 3 "Taste holt ihn zurueck"; shot 09_wieder; k DPAD_CENTER; pruef "Intro uebersprungen: .* -> 45000" 3 "Springt auch danach"; adb logcat -c; k DPAD_UP; sleep 2; nicht "Intro-Knopf da" "Hinter der Minute kein Knopf"; sichern f2
adb logcat -c; k MEDIA_NEXT; wart "erstes Bild" 40; wart "Intro-Knopf da" 5; k MEDIA_PAUSE; pruef "Intro-Knopf weg" 3 "In der Pause kein Knopf"; k DPAD_CENTER; sleep 1; nicht "Intro uebersprungen" "OK nach Pause spielt weiter statt zu springen"; k DPAD_DOWN DPAD_DOWN; sleep 1; shot 10_leiste_gewaehlt; k DPAD_CENTER; sleep 1; nicht "Intro uebersprungen" "OK auf Knopf Pause haelt an"; sichern f3; raus; sleep 3
adb logcat -c; k DPAD_RIGHT DPAD_CENTER DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_CENTER; sleep 1; shot 11_haken; k DPAD_DOWN DPAD_CENTER; pruef "Intro Bilder2: 45000 direkt" 5 "Haken gespeichert"; sleep 1; shot 12_direkt
adb logcat -c; k DPAD_LEFT DPAD_CENTER; pruef "erstes Bild.*Stelle 4[5-9][0-9]{3}$" 40 "Mit Haken direkt ab der Minute"; shot 13_direkt_spielt; nicht "Intro-Knopf da" "Mit Haken kein Knopf"; adb logcat -c; pruef "erstes Bild.*Stelle 4[5-9][0-9]{3}$" 45 "Naechste Folge von selbst, auch ohne Intro"; sleep 5; sichern direkt; raus; sleep 2
adb logcat -c; k DPAD_CENTER; pruef "erstes Bild" 40 "Fortsetzen hinter dem Intro"; nicht "Intro direkt" "Fortsetzen geht vor"; sichern weiter; raus
adb shell am force-stop $P; adb shell am start -n $P/.MainActivity > /dev/null; sleep 6; k DPAD_CENTER; sleep 3; shot 14_neustart; hat "Intro direkt überspringen  ·  00:45" "Nach Neustart noch da"
adb logcat -c; k DPAD_RIGHT DPAD_CENTER; mal 5 DPAD_RIGHT; shot 15_minuten; k DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_CENTER; pruef "Intro Bilder2: 345000 direkt" 5 "Minuten einstellbar"; adb logcat -c; k DPAD_LEFT DPAD_CENTER; pruef "laenger als die Folge" 40 "Zu kurze Folge erkannt"; sleep 6; shot 16_zu_kurz; [ $(lg | grep -c "bereit nach") -eq 1 ] && echo "OK Zu kurze Folge springt nicht weiter" >> $O/result.txt || echo "FEHLT: Zu kurze Folge springt weiter" >> $O/result.txt; sichern kurz; raus; sleep 2
adb logcat -c; k DPAD_RIGHT DPAD_CENTER DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_RIGHT; shot 17_loeschen; k DPAD_CENTER; pruef "Intro Bilder2: 0$" 5 "Zeit loeschbar"; sleep 1; hat "Intro" "Knopf wieder ohne Zeit"
# andere Serie bleibt unberuehrt; Player der Webseite
send $S/bau/nurseite; wart "Folgen fertig: 2" 40; sleep 3; hat "Intro" "Andere Serie ohne Zeit"; k DPAD_RIGHT DPAD_CENTER DPAD_DOWN; mal 25 DPAD_LEFT; k DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_CENTER; sleep 1; k DPAD_LEFT; probe; k DPAD_CENTER; wart "Quelle gewaehlt" 10; pruef "Intro-Knopf da" 5 "Knopf im Webseiten-Player"; k DPAD_CENTER; pruef "Intro uebersprungen: .* -> 35000" 3 "Springt im Webseiten-Player"; sleep 2; shot 18_webseite; sichern web; k BACK BACK BACK
# echte Serie
send "https://www.kanald.com.tr/kucuk-aga/bolumler"; wart "vorbereitet" 150; sleep 2; k DPAD_RIGHT DPAD_CENTER; mal 2 DPAD_RIGHT; k DPAD_DOWN; mal 10 DPAD_LEFT; k DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_CENTER; sleep 1; shot 19_kanald; adb logcat -c; k DPAD_LEFT DPAD_CENTER; wart "erstes Bild" 60; pruef "Intro-Knopf da" 5 "Kanal D: Knopf"; sleep 1; shot 20_kanald_knopf; k DPAD_CENTER; pruef "Intro uebersprungen: .* -> 170000" 3 "Kanal D: springt"; sleep 8; shot 21_kanald_danach; sichern kanald; k BACK BACK
adb logcat -d -b crash > $O/crash.txt; cat $O/result.txt; true
