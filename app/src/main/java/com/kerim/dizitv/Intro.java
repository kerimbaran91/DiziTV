package com.kerim.dizitv;
import android.app.Dialog; import android.graphics.drawable.*; import android.os.SystemClock; import android.view.*; import android.widget.*;
/** Intro ueberspringen: Zeit je Serie, Fenster zum Einstellen und Knopf unten rechts im Player. Nur bei Serien. */
class Intro {
  // ---------------- Knopf im Player ----------------
  private final Player p; final TextView knopf; private long bis; private boolean hell = true;
  /** Diese Folge wurde gleich hinter dem Intro gestartet. */ boolean gesprungen;
  Intro(Player pl) {
    p = pl; knopf = Ui.tv(p.act, "Intro \u00fcberspringen", 17, 0xFF101417, true, 1); knopf.setPadding(Ui.dp(22), Ui.dp(12), Ui.dp(22), Ui.dp(12)); knopf.setFocusable(false); knopf.setVisibility(View.GONE); farbe(true); knopf.setOnClickListener(v -> weiter());
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.RIGHT); l.setMargins(0, 0, Ui.dp(40), Ui.dp(40)); p.addView(knopf, l);
  }
  /** Intro dieser Folge: bei fester Zeit von 0 bis zur Minute, beim Scan das erkannte Stueck. bis = 0: nichts bekannt. */
  private int von, ende; private IntroScan scan; private Voraus voraus; private boolean vorausAus; private boolean schon; private long gezeigt;
  private boolean an() { return ende > 0 && !p.s.introDirekt && !p.s.video(); }
  /** Startstelle einer Folge. Mit Haken nie mitten im bekannten Intro beginnen. */
  int ab(int ms) {
    bis = 0; schon = false; gezeigt = 0; knopf.setVisibility(View.GONE); ende(); von = 0; ende = p.s.video() || p.s.introScan ? 0 : p.s.intro;
    if (p.s.introScan && !p.s.video()) { int[] z = null; try { z = IntroScan.zeiten(p.act, p.s, p.ep()); scan = new IntroScan(p.act, p.s, p.ep(), z != null, new IntroScan.Fund() {
      public void da(Ep e, int a, int b) { if (p.closed || p.ep() != e || !p.s.introScan) return; von = a; ende = b; android.util.Log.i("DiziTV", "Intro da: Stelle " + (p.video == null ? -1 : p.video.getCurrentPosition())); wache.run(); }
      public void gelernt(int l) { if (!p.closed) p.act.toast("Intro erkannt. Ab jetzt l\u00e4sst es sich \u00fcberspringen."); } }); } catch (Throwable t) { android.util.Log.w("DiziTV", "Intro-Scan: " + t); } if (z != null) { von = z[0]; ende = z[1]; } p.h.removeCallbacks(wache); p.h.postDelayed(wache, 500); }
    gesprungen = p.s.introDirekt && ende > 0 && ms < ende && ms >= von - 1500; if (gesprungen) { schon = true; android.util.Log.i("DiziTV", "Intro direkt uebersprungen: ab " + ende); } return gesprungen ? ende : ms;
  }
  /** Fuer den Player: hoert mit, wenn der Scan an ist, sonst null. */
  IntroScan hoerer() { return scan; }
  void webseite() { if (scan != null) { IntroScan.web(p.act, p.s); android.util.Log.i("DiziTV", "Intro-Scan: Player der Webseite, kein Mithoeren"); } }
  private void still() { if (voraus != null) { voraus.ende(); voraus = null; } }
  /** Vorauslauschen starten, begleiten und beenden. Erst wenn das Bild laeuft. */
  private void lausche() {
    if (vorausAus || p.test || !(p.video instanceof Vid) || !p.prepared || p.picAt == 0) return; if (!scan.suchtNoch()) { still(); return; } Vid v = (Vid) p.video; if (v.tonUrl == null || v.isLive() || p.wanted >= 0) return; int t = v.getCurrentPosition();
    try { if (voraus == null) { if (t > IntroScan.BIS * 50) return; voraus = new Voraus(p.act.getApplicationContext(), v.tonUrl, v.tonArt, v.tonKopf, t < 20000 ? 0 : t - 4000, scan); } if (!voraus.tick(t, v.puffer(), v.laedt(), v.isPlaying())) { vorausAus = true; still(); } } catch (Throwable x) { vorausAus = true; still(); android.util.Log.w("DiziTV", "Vorauslauschen: " + x); }
  }
  void ende() { still(); vorausAus = false; p.h.removeCallbacks(wache); if (scan != null) { scan.ende(); scan = null; } }
  /** Beim Scan: merkt, wann das erkannte Intro laeuft, und zeigt den Knopf oder springt. */
  private final Runnable wache = new Runnable() { public void run() { p.h.removeCallbacks(this); if (p.closed || scan == null) return; p.h.postDelayed(this, 500); lausche(); if (ende <= 0 || p.test || p.video == null || !p.prepared || p.picAt == 0 || p.wanted >= 0) return; int t = p.video.getCurrentPosition(); if (t < von) { if (t < von - 2000) { schon = false; gezeigt = 0; } if (von - t < 550) { p.h.removeCallbacks(this); p.h.postDelayed(this, Math.max(20, von - t)); } return; } if ( t >= ende - 1000) return;
    if (p.s.introDirekt) { if (schon || !p.video.isPlaying() || !p.video.canSeek() || p.video.getDuration() <= ende + 1000) return; schon = true; android.util.Log.i("DiziTV", "Intro automatisch uebersprungen: " + t + " -> " + ende); p.seek(ende); p.save(false); } else if (gezeigt == 0) { gezeigt = 1; zeigen(15000); } } };
  /** Nach dem Testen einer Quelle laeuft die Folge schon. */
  void nachWahl() { if (p.s.introDirekt && !p.s.introScan && ende > 0 && p.video.canSeek() && p.video.getDuration() > ende + 1000 && p.video.getCurrentPosition() < ende) { android.util.Log.i("DiziTV", "Intro direkt uebersprungen: ab " + ende); p.seek(ende); } else zeigen(15000); }
  /** Folge ist kuerzer als die eingestellte Zeit: ganz normal von vorne. */
  boolean zuKurz() { if (!gesprungen || p.video == null) return false; int d = p.video.getDuration(); if (d <= 0 || d > ende + 1000) return false; gesprungen = false; p.startAt = 0; android.util.Log.i("DiziTV", "Intro-Zeit laenger als die Folge: von vorne"); p.seek(0); p.video.start(); return true; }
  /** Knopf fuer eine Weile zeigen (bei Beginn und nach jeder Taste). */
  void zeigen(int ms) { if (!an()) return; bis = Math.max(bis, SystemClock.elapsedRealtime() + ms); p.h.removeCallbacks(takt); takt.run(); }
  private final Runnable takt = new Runnable() { public void run() { boolean da = moeglich() && SystemClock.elapsedRealtime() < bis; if (da != sichtbar()) { if (da) knopf.bringToFront(); knopf.setVisibility(da ? View.VISIBLE : View.GONE); android.util.Log.i("DiziTV", "Intro-Knopf " + (da ? "da bei " + p.video.getCurrentPosition() : "weg")); } if (da) { lage(); if (hell == p.inButtons()) farbe(!hell); } if (!p.closed && (da || SystemClock.elapsedRealtime() < bis)) p.h.postDelayed(this, 250); } };
  private boolean moeglich() { return an() && !p.closed && !p.test && p.video != null && p.prepared && p.picAt > 0 && p.wanted < 0 && p.video.isPlaying() && p.video.canSeek() && !p.video.isLive() && p.video.getDuration() > ende + 1000 && p.video.getCurrentPosition() >= von && p.video.getCurrentPosition() < ende - 1000; }
  boolean sichtbar() { return knopf.getVisibility() == View.VISIBLE; }
  /** Ueber der Leiste, solange sie da ist. Weiss = OK springt, dunkel = OK gehoert gerade der Leiste. */
  private void lage() { knopf.setTranslationY(p.over.getVisibility() == View.VISIBLE ? -Math.max(0, p.over.getHeight() - Ui.dp(78)) : 0); }
  private void farbe(boolean h) { hell = h; knopf.setBackground(Ui.round(h ? Ui.FOCUS : 0xE0333639, 8)); knopf.setTextColor(h ? 0xFF101417 : Ui.TXT); }
  /** true = gesprungen */
  boolean weiter() { if (!sichtbar() || !moeglich()) return false; bis = 0; knopf.setVisibility(View.GONE); android.util.Log.i("DiziTV", "Intro uebersprungen: " + p.video.getCurrentPosition() + " -> " + ende); p.seek(ende); p.save(false); p.overlay(false); return true; }
  void stop() { still(); p.h.removeCallbacks(takt); bis = 0; knopf.setVisibility(View.GONE); }

  // ---------------- Einstellung auf der Serienseite ----------------
  static String text(MainActivity a, Series s) { if (s.introScan) return "Intro-Scan" + (IntroScan.gelernt(a, s) > 0 ? "  \u2713" : "") + (s.introDirekt ? "  \u00b7  direkt" : ""); return s.intro <= 0 ? "Intro" : (s.introDirekt ? "Intro direkt \u00fcberspringen  \u00b7  " : "Intro  \u00b7  ") + Ui.time(s.intro); }
  static void fenster(MainActivity a, Series s, Runnable fertig) {
    final Dialog d = new Dialog(a, android.R.style.Theme_Material_NoActionBar); d.requestWindowFeature(Window.FEATURE_NO_TITLE); ScrollView sv = new ScrollView(a); sv.setFocusable(false); sv.setBackground(Ui.round(Ui.PANEL, 12)); sv.setClipToOutline(true); LinearLayout b = Ui.box(a, true); b.setPadding(Ui.dp(22), Ui.dp(16), Ui.dp(22), Ui.dp(16)); sv.addView(b);
    b.addView(Ui.tv(a, "Intro \u00fcberspringen", 20, Ui.TXT, true, 1)); TextView m = Ui.tv(a, "Wann beginnt die Folge nach dem Intro? Gilt f\u00fcr alle Folgen von " + s.name + ".", 14, Ui.MUT, false, 0); m.setPadding(0, Ui.dp(2), 0, Ui.dp(10)); b.addView(m);
    final int[] v = {s.intro / 60000, s.intro / 1000 % 60}; final boolean[] direkt = {s.introDirekt}, scan = {s.introScan};
    final View min = zeile(a, b, "Minuten", v, 0), sek = zeile(a, b, "Sekunden", v, 1); final TextView st = Ui.tv(a, IntroScan.stand(a, s), 13, Ui.MUT, false, 0); st.setPadding(Ui.dp(14), 0, Ui.dp(8), Ui.dp(8));
    final Runnable grau = () -> { for (View z : new View[]{min, sek}) { z.setAlpha(scan[0] ? 0.35f : 1); z.setFocusable(!scan[0]); z.setEnabled(!scan[0]); } st.setVisibility(scan[0] ? View.VISIBLE : View.GONE); };
    View hs = haken(a, b, "Intro-Scan", scan, grau); b.addView(st, -1, -2); haken(a, b, "Direkt \u00fcberspringen", direkt, () -> { }); grau.run();
    LinearLayout k = Ui.box(a, false); TextView ok = Ui.button(a, "Speichern", x -> { d.dismiss(); setze(a, s, (v[0] * 60 + v[1]) * 1000, direkt[0], scan[0]); fertig.run(); }); ok.setGravity(Gravity.CENTER); ok.setBackground(Ui.bg(0xFF1769AA, 0xFF1769AA, 6)); k.addView(ok, Ui.lp(0, -2, 1, 0, 0, 0, 0));
    if (s.intro > 0 || s.introScan || IntroScan.gelernt(a, s) > 0) { TextView weg = Ui.button(a, "L\u00f6schen", x -> { d.dismiss(); IntroScan.weg(a, s); setze(a, s, 0, false, false); fertig.run(); }); weg.setGravity(Gravity.CENTER); weg.setBackground(Ui.bg(Ui.PANEL2, Ui.PANEL2, 6)); k.addView(weg, Ui.lp(0, -2, 1, 10, 0, 0, 0)); } b.addView(k, Ui.lp(-1, -2, 0, 0, 4, 0, 0));
    d.setContentView(sv); d.setCanceledOnTouchOutside(true); Window w = d.getWindow(); w.setBackgroundDrawable(new ColorDrawable(0)); w.setGravity(Gravity.CENTER); w.setLayout(Math.min(Ui.dp(400), a.getResources().getDisplayMetrics().widthPixels - Ui.dp(32)), -2); w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND | WindowManager.LayoutParams.FLAG_FULLSCREEN); w.setDimAmount(0.6f); d.show(); (scan[0] ? hs : min).requestFocus();
  }
  private static View haken(MainActivity a, LinearLayout b, String name, boolean[] w, Runnable neu) {
    final LinearLayout h = reihe(a); final TextView box = Ui.tv(a, "", 16, Ui.TXT, true, 1); box.setGravity(Gravity.CENTER); box.setIncludeFontPadding(false); GradientDrawable rand = Ui.round(0, 4); rand.setStroke(Ui.dp(2), 0xFF8A8D90); box.setBackground(rand); box.setTextColor(Ui.col(Ui.TXT, false)); box.setDuplicateParentStateEnabled(true); h.addView(box, Ui.lp(Ui.dp(24), Ui.dp(24), 0, 0, 0, 12, 0)); h.addView(schrift(a, name), new LinearLayout.LayoutParams(0, -2, 1));
    final Runnable zeig = () -> { box.setText(w[0] ? "\u2713" : ""); h.setContentDescription(name + (w[0] ? " an" : " aus")); }; zeig.run(); h.setOnClickListener(x -> { w[0] = !w[0]; zeig.run(); neu.run(); }); b.addView(h, Ui.lp(-1, -2, 0, 0, 0, 0, 8)); return h;
  }
  private static void setze(MainActivity a, Series s, int ms, boolean direkt, boolean scan) { s.intro = ms; s.introScan = scan; s.introDirekt = direkt && (ms > 0 || scan); a.store.save(); android.util.Log.i("DiziTV", "Intro " + s.name + ": " + ms + (scan ? " scan" : "") + (s.introDirekt ? " direkt" : "")); a.toast(scan ? "Intro-Scan ist an" : ms > 0 ? "Gespeichert: " + Ui.time(ms) : "Kein Intro eingestellt"); }
  private static LinearLayout reihe(MainActivity a) { LinearLayout z = Ui.box(a, false); z.setGravity(Gravity.CENTER_VERTICAL); z.setBackground(Ui.bg(Ui.PANEL2, Ui.PANEL2, 6)); z.setPadding(Ui.dp(14), 0, Ui.dp(8), 0); z.setMinimumHeight(Ui.dp(46)); z.setFocusable(true); z.setClickable(true); Player.setDefaultHighlight(z); return z; }
  private static TextView schrift(MainActivity a, String t) { TextView x = Ui.tv(a, t, 16, Ui.TXT, false, 1); x.setTextColor(Ui.col(Ui.TXT, false)); x.setDuplicateParentStateEnabled(true); return x; }
  /** Fernbedienung: links/rechts aendert, gedrueckt halten geht schneller, OK geht weiter. Handy: Pfeile antippen oder halten. */
  private static View zeile(MainActivity a, LinearLayout b, String name, int[] v, int i) {
    LinearLayout z = reihe(a); z.addView(schrift(a, name), new LinearLayout.LayoutParams(0, -2, 1)); TextView l = pfeil(a, "\u2212"), w = schrift(a, ""), r = pfeil(a, "+"); w.setGravity(Gravity.CENTER); w.setTextSize(20); w.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); z.addView(l, Ui.dp(48), Ui.dp(46)); z.addView(w, Ui.dp(54), -2); z.addView(r, Ui.dp(48), Ui.dp(46));
    final Runnable zeig = () -> { w.setText(i == 0 ? "" + v[0] : (v[1] < 10 ? "0" : "") + v[1]); z.setContentDescription(name + " " + v[i]); }; zeig.run();
    z.setOnKeyListener((x, k, e) -> { if (k != KeyEvent.KEYCODE_DPAD_LEFT && k != KeyEvent.KEYCODE_DPAD_RIGHT) return false; if (e.getAction() == KeyEvent.ACTION_DOWN) { dreh(v, i, k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1, e.getRepeatCount()); zeig.run(); } return true; });
    z.setOnClickListener(x -> { View n = x.focusSearch(View.FOCUS_DOWN); if (n != null) n.requestFocus(); }); halten(l, v, i, -1, zeig); halten(r, v, i, 1, zeig); b.addView(z, Ui.lp(-1, -2, 0, 0, 0, 0, 8)); return z;
  }
  private static TextView pfeil(MainActivity a, String t) { TextView x = schrift(a, t); x.setTextSize(22); x.setGravity(Gravity.CENTER); return x; }
  private static void halten(TextView t, int[] v, int i, int dir, Runnable zeig) {
    final int[] n = {0}; final Runnable lauf = new Runnable() { public void run() { if (!((View) t.getParent()).isEnabled()) return; dreh(v, i, dir, n[0]++); zeig.run(); t.postDelayed(this, n[0] == 1 ? 450 : 110); } };
    t.setOnTouchListener((x, e) -> { int q = e.getActionMasked(); if (q == MotionEvent.ACTION_DOWN) { n[0] = 0; t.getParent().requestDisallowInterceptTouchEvent(true); lauf.run(); } else if (q == MotionEvent.ACTION_UP || q == MotionEvent.ACTION_CANCEL) t.removeCallbacks(lauf); return true; });
  }
  /** Minuten 0 bis 59, Sekunden laufen im Kreis. Nach kurzem Halten geht es bei Sekunden in Fuenferschritten. */
  static void dreh(int[] v, int i, int dir, int rep) { if (i == 0) { v[0] = Math.max(0, Math.min(59, v[0] + dir)); return; } if (rep < 4) v[1] = (v[1] + dir + 60) % 60; else v[1] = ((dir > 0 ? v[1] / 5 + 1 : (v[1] + 4) / 5 - 1) * 5 + 60) % 60; }
}
