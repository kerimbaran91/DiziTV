# Einschränkungen in Dizi TV

## Entfernt mit Version 1.6

| Vorher | Jetzt |
|---|---|
| Nur Adressen von kanald.com.tr wurden angenommen | Jede HTTP- und HTTPS-Adresse geht in den Scanner |
| Bereiche wie `canli-yayin`, `diziler`, `programlar`, `haberler` wurden abgelehnt | Sie werden vom Scanner verarbeitet |
| Im Hintergrund durfte die Seite nur auf kanald.com.tr wechseln | Weiterleitungen, iFrames und Medien sind auf jeder Domain erlaubt |
| Videos unter 20 Minuten und Livestreams wurden übersprungen | Gilt nur noch bei der automatischen Folgenerkennung von Kanal D |
| Nur MP4, HLS | Zusätzlich WebM, DASH, SmoothStreaming, MKV, MOV, FLV, AVI, OGG u. a. |

Abgesehen vom abschaltbaren Werbeblocker enthält der Scanner (`Scanner`, `Probe`, `ScanView`) keine Listen erlaubter oder gesperrter Domains und keine Filter
nach Anbieter, Kategorie, Dauer, Größe oder Auflösung. Es gibt auch keine Sonderbehandlung einzelner Anbieter.

## Nur in der Kanal-D-Serienlogik (`Web`, `Hls`, `Store.slug`)

- Folgen müssen etwa zur angegebenen Länge passen (sonst mindestens 20 Minuten), damit keine Werbung statt der Folge startet.
- Fragmane und Zusammenfassungen zählen nicht als Folge.
- Die Einwilligungsabfrage wird nur hier automatisch bestätigt. Auf anderen Seiten entscheidet der Nutzer über „Seite anzeigen“.
- Kurze Kanal-D-Videos sind über „Nur nach Videos scannen“ erreichbar.

## Werbeblocker (seit 1.7, abschaltbar)

Auf Wunsch des Nutzers. Schalter in der Quellenliste, dazu „Ohne Werbeblocker neu scannen“, wenn nichts gefunden wird.

- Blockiert Anfragen an fremde Werbe- und Trackingserver nach öffentlichen Filterlisten: EasyList, EasyList Germany und AdGuard Turkish. Die Listen werden beim Nutzer geladen und alle 4 Tage erneuert.
- Die aufgerufene Seite selbst wird nie gesperrt. Medienquellen von Werbeservern werden nicht blockiert, sondern als „Werbung“ gekennzeichnet.
- Wechsel zu fremden Webseiten: bekannte Werbung wird verhindert, sonst fragt die App. Beim unsichtbaren Scan bleibt sie auf der Seite.
- Ausgewertet werden Regeln mit fester Serveradresse (`||server^`) und seitenbezogene Ausblendregeln, nicht der volle Umfang der Listen.
- Werbung, die fest im Video steckt, bleibt. Kanal-D-Serien sind vom Blocker nicht betroffen.

## Folgenerkennung (seit 1.7)

- Allgemeine Regeln statt Domainlisten: Nummern, Begriffe (Folge, Episode, Bölüm, Ep, E01, S01E01), Aufbau der Liste, Staffeln, Seitennummern.
- Automatisch eingelesen wird nur eine eindeutige Liste. Unklare Listen stehen zur Auswahl in der Quellenliste. „Nur nach Videos scannen“ überspringt die Erkennung.
- Jede Übersichtsseite wird höchstens einmal geladen, Folgenseiten erst bei Auswahl. Nach zwei Listenseiten ohne neue Folgen endet das Blättern.
- Trailer, Fragmane und Zusammenfassungen zählen nicht als Folge. Sie bleiben über „Videos der Seite“ erreichbar.
- Folgen ohne eigene Adresse: Die Seite wird geladen und der Knopf gedrückt. Ändert die Seite ihren Aufbau, hilft „Folgen aktualisieren“.
- Alle Quellen einer Folge stehen im Player unter „Quellen“.
- Eingebettete Player werden alle gleich behandelt. Verschlüsselte oder versteckte Adressen werden nicht entschlüsselt.

## Erkennung und Auswahl (seit 1.8)

- Ereignisse statt Wartezeiten: MutationObserver, Medienereignisse, Netzwerk (fetch, XHR, WebViewClient), Media Source, Shadow DOM, offen lesbare Adressen im Quelltext.
- Hauptvideo nach Punkten: Größe, Wiedergabe, Dauer, Art, Hinweise auf Werbung oder Trailer. Keine Mindestlänge. Bei Zweifel wartet die App höchstens 5 s auf ein besseres Video und nimmt sonst das vorhandene.
- Play wird mit einer echten Berührung ausgelöst, je Knopf höchstens fünfmal. Links zu anderen Seiten werden nicht berührt. Führt eine solche automatische Berührung zu einer fremden Webseite oder in ein neues Fenster, bleibt die App auch ohne Werbeblocker auf der Seite.
- Zeigt eine Seite genau ein klares Video, startet es sofort. „Nur nach Videos scannen“ zeigt immer die Liste.
- Anfragen tragen dieselben Kopfzeilen, die der Browser für diese Seite sendet. Anmeldungen, DRM und verschleierte Adressen werden nicht umgangen.
- Spielt eine gefundene Quelle in der App nicht (abgelehnt, 6 s keine Daten, Format unbekannt), übernimmt der Player der Webseite, ohne die Seite neu zu laden. Die App merkt sich das je Serie für drei Tage und versucht es danach wieder direkt.
- Ohne direkte Quelle übernimmt der Player der Webseite im Vollbild. Spulen geht dort nur, wenn die Seite es erlaubt.

## Dynamische Quellen (seit 2.3)

- Kommt 1,5 s lang keine Quelle, scrollt die App einmal im Hintergrund durch die Seite (höchstens 40 Schritte) und probiert danach bis zu 8 Auswahlknöpfe wie „Player 1“. Links zu anderen Seiten werden nicht gedrückt.
- Offen lesbare Videoadressen in Seitendaten (JSON, Skript) werden genutzt. Verschlüsselte oder verschleierte Angaben werden nicht entschlüsselt.
- Listen aus dem Speicher der Seite (Blob, data:, POST) spielt die App direkt. Sie werden nicht gespeichert, weil sie beim nächsten Mal neu erzeugt werden.
- Die gewählte Auflösung ist die Obergrenze, niedriger wird nur bei langsamer Verbindung geschaltet.

## Videokatalog und Einordnung (seit 2.4)

- Der Katalog startet nur über „Als Videokatalog öffnen“ und arbeitet getrennt von der Serienerkennung (`Katalog`, `js/kat.js`).
- Videokacheln werden am Aufbau erkannt (Bild, Ziel, Titel, Dauer, gleiche Bauart), ohne Domainlisten. Videoseiten öffnet die App erst nach der Auswahl.
- Nachladen: Knopf „Mehr laden“, nächste Seite oder Herunterrollen. Kommt auf allen drei Wegen nichts Neues, ist der Katalog vollständig.
- Ausgeblendet werden Vorschauclips (klein oder vielfach gleich **und** mindestens ein weiteres Zeichen), Streamteile, einzelne Auflösungen, Werbung und Vorschauadressen aus Seitendaten. Die Länge allein blendet nichts aus. „Alle Medienquellen anzeigen“ zeigt alles.
- „Qualität“ gibt es, wenn der Stream mehrere Auflösungen in einer Hauptliste anbietet.
- LIVE: nur bei fehlender Endmarke **und** kurzem Fenster, Uhrzeit oder fortlaufender Nummer.
- Abfragen zu Cookies, Alter oder Anmeldung bestätigt der Nutzer selbst über „Seite anzeigen“.

## Vorschläge unter dem Video (seit 2.5)

- Nur bei Katalog- und Einzelvideos (`Vorschlaege`). Bei Serien wird das Modul nicht angelegt.
- Gelesen wird die Seite, die zum Finden des Videos ohnehin geladen war. Nur bei gemerkter Quelle oder wenn dort noch nichts zu sehen war, lädt die App sie nach dem Start einmal leise: ohne Ton und ohne Mediendateien.
- Gezeigt wird, was die Seite selbst als Videokacheln anbietet. Vorschläge, die nur innerhalb eines eingebetteten Players stehen, sieht die App nicht.
- Weitere Blöcke zählen dazu, wenn sie zur selben Webseite führen, Querformat-Bilder und Titel haben und ihre Adressen gleich tief sind wie beim Hauptblock. Querformat-Kategorien können deshalb mitkommen.
- Läuft das Video im Player der Webseite, werden Vorschläge nur mitgelesen, nicht nachgeladen.

## Seriencover und Folgenbilder (seit 2.7)

- Nur im Serienbereich (`Bilder`, `Standbild`). Katalog, Vorschläge und Einzelvideos benutzen das Modul nicht.
- Reihenfolge Cover: gespeichertes Bild, JSON-LD, Open Graph (nicht, wenn die Startseite dasselbe Bild angibt), Poster und Banner, zuletzt ein Folgenbild oder Standbild.
- Reihenfolge Folge: gespeichertes Bild, eigenes Bild der Folgenseite (nicht, wenn zwei Folgen dasselbe angeben), Standbild bei 10 % der Laufzeit, bei schwarzem Bild später.
- Es läuft immer nur ein Auftrag, nur auf Startseite und Serienseite, nie während Wiedergabe oder Scan und erst 2 Sekunden nach der letzten Taste.
- Kein Standbild gibt es bei Kopierschutz, Livestreams und Folgen, die nur im Player der Webseite laufen. Bei Letzteren kann das Bild beim Anschauen entstehen (ab Android 8, Videos ab 1 Minute).
- Werbung und Vorspann werden nicht erkannt, nur durch die Stelle im Video möglichst umgangen.
- Die Bilder liegen dauerhaft in der App und werden mit der Serie gelöscht. Fehlversuche wiederholt die App nach 3 Tagen oder bei „Folgen aktualisieren“.

## Bildformat (seit 2.8)

- Reine Anzeige: Original, Vollbild (beschnitten), stärker vergrößern (1,34-fach, für fest eingebaute Balken), strecken.
- Gemerkt je Serie oder Einzelvideo, bei Katalogvideos gemeinsam.
- Im Player der Webseite über CSS am Videoelement; Seiten mit eigenen Regeln können das verhindern.

## Intro überspringen (seit 2.9)

- Feste Zeit je Serie, keine Erkennung. Ein anders langes Intro oder eine Zusammenfassung davor verschiebt die Stelle.
- Ohne Haken erscheint der Knopf 15 Sekunden lang und nach jeder Taste wieder, bis die Zeit erreicht ist. Solange er da ist, springt OK, statt anzuhalten.
- Mit Haken startet jede Folge ab dieser Zeit; eine spätere gemerkte Stelle geht vor.
- Ist eine Folge kürzer als die Zeit, startet sie von vorne. Livestreams und Videos ohne Spulen haben keinen Knopf.

## Intro-Scan (seit 2.10)

- Nur bei Serien mit Haken. Ohne Haken bleibt der Player unverändert, es wird nichts mitgehört.
- Hört beim Anschauen die ersten 15 Minuten mit und speichert 20 Kennzahlen je Sekunde, keinen Ton. Alles bleibt auf dem Gerät und wird mit der Serie oder über „Löschen“ entfernt.
- Gelernt wird das längste gemeinsame Stück zweier Folgen (15 Sekunden bis 4 Minuten). Danach werden die Aufzeichnungen gelöscht, nur das Muster bleibt (bis zu drei, z. B. je Staffel).
- Seit 2.11 liest ein zweiter, stummer Leser den Ton bis zu 30 Sekunden voraus, bis das Intro gefunden ist (höchstens 20 Minuten). Knopf und Sprung kommen dadurch am Anfang des Intros. Das kostet in dieser Zeit zusätzliche Daten.
- Stockt das Video ohne Spulen, hört das Vorauslauschen für diese Folge auf. Dann gilt wie bei 2.10: erkannt etwa 3 Sekunden nach Beginn der Musik.
- Beginnt eine Folge sofort mit dem Intro, muss dessen Ton erst geladen werden; der Knopf kann dort kurz nach dem Start kommen.
- Die Zeiten werden je Folge gemerkt.
- Nicht möglich im Player der Webseite, bei Kopierschutz und bei Ton, den erst der Fernseher entschlüsselt (Durchleitung).
- Gemessen an 8 Folgen Küçük Ağa mit künstlich verschobenem Anfang: 168 von 168 erkannt, kein Fehlalarm.

## Sponsor, Hinweistafel, Özet (seit 2.12)

- Nur mit Haken. Teile mit höchstens 3 Sekunden Abstand werden zusammen übersprungen.
- Sponsor: gleicher Ton in zwei Folgen, 2 bis 60 Sekunden (seit 2.12.1, vorher ab 5; geprüft mit dem Tims-Logo bei Kavak Yelleri), im gleichen Abstand zum Intro oder in der ersten Minute.
- Hinweistafel („Genel İzleyici“) und „Özet“ werden im Bild gelesen (ML Kit, auf dem Gerät, Versand von Nutzungsdaten ausgebaut). Ab Android 7, nicht im Player der Webseite und nicht bei Kopierschutz.
- Özet: Seit 2.12.2 sucht ein zweiter, stummer Leser das Ende im Hintergrund, sobald das Intro-Ende bekannt oder der Schriftzug zu sehen ist. Nur wenn das Gerät das nicht schafft, springt der Player verdeckt vor, bis der Schriftzug weg ist. Steht er nur kurz am Anfang, passt die Stelle nicht.
- 2.12 wurde auf Wunsch ohne Testläufe herausgegeben.

## Technische Grenzen

- **DRM** (Widevine, PlayReady, FairPlay): Die Quelle wird angezeigt, aber nicht abgespielt.
- **Zugriffsschutz** (HTTP 401/403, Anmeldung, Geosperre): Die Meldung des Servers wird angezeigt.
- **Blob-Adressen** gelten nur innerhalb der Webseite. Abspielbar ist die HLS-, DASH- oder Videoquelle dahinter, wenn die Seite sie über das Netz lädt.
- **Direkt erzeugte Streams** (Seite baut das Video selbst aus Einzelteilen, ohne Playlist): nur die Anzahl der Teile ist sichtbar.
- **Geschlossenes Shadow DOM** und **DRM-Worker** sind für Skripte nicht einsehbar; Netzwerkanfragen werden trotzdem erkannt.
- **Alte WebView-Versionen** ohne Nachrichtenkanal: In fremden iFrames werden nur Netzwerkanfragen erkannt, nicht die Videoelemente selbst.
- **Codecs** hängen vom Gerät ab (z. B. AV1 oder HEVC auf älteren Sticks).
- **Automatisches Starten** klappt nicht auf jeder Seite. Dann „Seite anzeigen“ und mit dem Zeiger starten.
- **Prüfung am Inhalt:** Findet die App keine Adresse, obwohl die Seite ein Video spielt, fragt sie bis zu 120 unbekannte Anfragen der Seite einmal selbst ab.
- Ungültige Zertifikate werden aus Sicherheitsgründen nicht akzeptiert. App-Links (`intent:`, `market:`) kann eine WebView nicht laden.
- Wartezeiten: 12 s Verbindungsaufbau, 20 s Antwort je Anfrage.
