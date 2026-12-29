package com.kerim.dizitv;
import android.os.SystemClock; import android.view.*; import android.widget.*;
/** Sucht am Anfang einer Folge nach Hinweistafel und Ozet und findet auf Wunsch das Ende vom Ozet. Laeuft nur mit Haken. */
class Schrift {
  static final int GRENZE = 5 * 60000; private final Player p; private final Intro in; private final boolean karte, ozet; private final Bildtext bt = new Bildtext(); private boolean liest, zu; private long naechst; private int fehler;
  private int kAb = -1, kZuletzt; private boolean kFertig; private int oErst = -1, oZuletzt, oTreffer; /** Schriftzug ist gerade zu sehen. */ boolean live; private boolean oBekannt;
  Schrift(Player pl, Intro i, boolean k, boolean o, boolean bekannt) { p = pl; in = i; karte = k; ozet = o; oBekannt = bekannt; }
  private Vid vid() { return p.video instanceof Vid && Bildtext.geht((Vid) p.video) ? (Vid) p.video : null; }
  void tick(int t) {
    if (zu || liest || lo >= 0 || fehler > 8 || !p.video.isPlaying() || p.load.getVisibility() == View.VISIBLE) return; Vid v = vid(); if (v == null) return; long jetzt = SystemClock.elapsedRealtime(); boolean k = karte && !kFertig && t < 25000, o = ozet && !oBekannt && (t < GRENZE || live); if (!k && !o || jetzt < naechst) return;
    liest = true; bt.lies(v, w -> { liest = false; if (zu || lo >= 0 || p.closed || p.video != v) return; long dauer = SystemClock.elapsedRealtime() - jetzt; naechst = SystemClock.elapsedRealtime() + (w == Bildtext.OZET && !live ? 600 : Math.min(4000, Math.max(k ? 500 : 1500, dauer * 3))); if (w < 0) { fehler++; return; } fehler = 0; if (k) karte(w, t); if (o) ozet(w, t); });
  }
  private void karte(int w, int t) {
    if (w == Bildtext.KARTE) { boolean neu = kAb < 0; if (neu) kAb = t < 15000 ? 0 : t - 1000; kZuletzt = t; int len = IntroScan.karte(p.act, p.s), b = in.introAb(); int bis = b > t && b < t + 15000 ? b : len > 0 ? kAb + len : kAb + 5500; if (bis < t + 1500) bis = t + 2500; in.teil("Vorspann", kAb, bis); }
    else if (kAb >= 0) { kFertig = true; if (t - kZuletzt < 3000 && t > kZuletzt) IntroScan.merkeKarte(p.act, p.s, (kZuletzt + t) / 2 - kAb); }
  }
  private void ozet(int w, int t) {
    if (w == Bildtext.OZET) { if (oErst < 0 || t < oErst || t - oZuletzt > 20000) { oErst = t; oTreffer = 0; } oZuletzt = t; if (++oTreffer >= 2 && !live) { live = true; android.util.Log.i("DiziTV", "Ozet laeuft seit " + oErst); in.ozetDa(); } }
    else if (live && t - oZuletzt > 4000) { live = false; if (t - oZuletzt < 20000) fertig(oErst, oZuletzt + 1000); else { oErst = -1; oTreffer = 0; } }
    else if (live && t < oErst - 1000) { live = false; oErst = -1; oTreffer = 0; }
  }
  private void fertig(int a, int b) { if (b - a < 8000) return; oBekannt = true; IntroScan.merkeOzet(p.act, p.s, p.ep(), a, b); in.teil("\u00d6zet", a, b); android.util.Log.i("DiziTV", "Ozet: " + a + " bis " + b); }

  // ---------------- Ende vom Ozet suchen: springt verdeckt vor, bis der Schriftzug weg ist, und grenzt dann ein ----------------
  private int lo = -1, hi, schritt, anfang, probe, runde; private boolean zweite; private TextView decke; private Vid v;
  boolean sucht() { return lo >= 0; }
  boolean suche() {
    v = vid(); if (v == null || lo >= 0 || zu) return false; lo = anfang = v.getCurrentPosition(); hi = -1; schritt = 20000; runde = 0; v.pause(); android.util.Log.i("DiziTV", "Ozet: Ende gesucht ab " + anfang);
    decke = Ui.tv(p.act, "\u00d6zet wird \u00fcbersprungen \u2026", 20, Ui.TXT, true, 1); decke.setGravity(Gravity.CENTER); decke.setBackgroundColor(0xFF101417); decke.setClickable(true); p.addView(decke, new FrameLayout.LayoutParams(-1, -1)); weiter(); return true;
  }
  private void weiter() {
    if (lo < 0) return; if (hi >= 0 && hi - lo <= 2500) { int z = lo + 500; schluss(); fertig(oErst >= 0 ? oErst : anfang, z); live = false; android.util.Log.i("DiziTV", "Ozet uebersprungen: " + anfang + " -> " + z + ", " + runde + " Proben"); p.seek(z); v.start(); p.save(false); in.gelandet(z); return; }
    if (hi < 0) { probe = lo + schritt; schritt = Math.min(120000, schritt * 2); if (probe > Math.min(v.getDuration() - 30000, anfang + 25 * 60000)) { abbruch("Das Ende vom \u00d6zet war nicht zu finden"); return; } } else probe = (lo + hi) / 2; zweite = false; pruefe(probe);
  }
  private void pruefe(final int ms) {
    runde++; decke.bringToFront(); final boolean[] da = {false}; final Runnable zeit = () -> { if (!da[0] && lo >= 0) { da[0] = true; abbruch("Das Video l\u00e4dt zu langsam"); } }; p.h.postDelayed(zeit, 12000);
    v.beimBild = () -> { if (da[0]) return; da[0] = true; p.h.removeCallbacks(zeit); p.h.postDelayed(() -> { if (lo < 0) return; bt.lies(v, w -> { if (lo < 0) return; if (w < 0) { abbruch("Das Bild l\u00e4sst sich hier nicht lesen"); return; } if (w == Bildtext.OZET) { lo = ms; weiter(); } else if (!zweite) { zweite = true; pruefe(ms + 1200); } else { hi = probe; weiter(); } }); }, 180); }; p.seek(ms);
  }
  private void schluss() { lo = -1; v.beimBild = null; if (decke != null) { p.removeView(decke); decke = null; } }
  void abbruch(String grund) { if (lo < 0) return; schluss(); android.util.Log.i("DiziTV", "Ozet: abgebrochen, " + grund); p.seek(anfang); v.start(); live = false; oErst = -1; oTreffer = -3; if (grund.length() > 0) p.act.toast(grund); p.overlay(true); }
  void zu() { zu = true; if (lo >= 0) { schluss(); try { p.seek(anfang); } catch (Throwable x) { } } bt.zu(); }
}
