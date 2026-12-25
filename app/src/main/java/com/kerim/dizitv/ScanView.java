package com.kerim.dizitv;
import android.net.Uri; import android.os.*; import android.view.*; import android.widget.*; import java.util.*;
/** Quellenliste des universellen Scanners. */
class ScanView extends LinearLayout {
  final MainActivity act; final Scanner sc; final LinearLayout rows; final TextView title, state, show, without; private String focus = ""; private boolean moved; View good;
  ScanView(MainActivity a, Scanner s) {
    super(a); act = a; sc = s; setOrientation(VERTICAL); setPadding(Ui.dp(42), Ui.dp(20), Ui.dp(42), 0); title = Ui.tv(a, "", 24, Ui.TXT, true, 1); addView(title); state = Ui.tv(a, "", 14, Ui.MUT, false, 3); state.setPadding(0, Ui.dp(4), 0, 0); addView(state);
    LinearLayout b = Ui.box(a, false); show = Ui.button(a, "Seite anzeigen", v -> act.openPage()); b.addView(show, Ui.lp(-2, -2, 0, 0, 0, 10, 0)); b.addView(Ui.button(a, "Neu scannen", v -> act.again(sc, act.blockAds())), Ui.lp(-2, -2, 0, 0, 0, 10, 0)); b.addView(Ui.button(a, sc.block ? "Werbeblocker: An" : "Werbeblocker: Aus", v -> act.toggleAds(sc))); without = Ui.button(a, "Ohne Werbeblocker neu scannen", v -> act.again(sc, false)); without.setVisibility(GONE); b.addView(without, Ui.lp(-2, -2, 0, 10, 0, 0, 0)); addView(b, Ui.lp(-1, -2, 0, 0, 12, 0, 10));
    ScrollView v = new ScrollView(a); v.setFocusable(false); v.setVerticalScrollBarEnabled(false); rows = Ui.box(a, true); rows.setPadding(0, 0, 0, Ui.dp(24)); v.addView(rows); addView(v, new LayoutParams(-1, 0, 1)); update(); post(tick);
  }
  final Runnable tick = new Runnable() { public void run() { if (act.screen != MainActivity.SCANNER || act.scanView != ScanView.this) return; head(); if (!sc.closed) postDelayed(this, 1000); } };
  void head() {
    int n = 0, ok = 0, run = 0; for (Probe.Src s : sc.list()) { n++; if (s.ok) ok++; } for (Probe.Src s : sc.all.values()) if (s.checking) run++; long t = (SystemClock.elapsedRealtime() - sc.t0) / 1000; title.setText(sc.title.length() > 0 && sc.pageError.length() == 0 ? sc.title : String.valueOf(Uri.parse(sc.page).getHost()));
    StringBuilder b = new StringBuilder(sc.closed ? "Scan beendet" : "Scan l\u00e4uft \u2026 " + t + " s").append("  \u00b7  ").append(ok).append(" abspielbar von ").append(n).append(n == 1 ? " Quelle" : " Quellen"); if (run > 0) b.append("  \u00b7  ").append(run).append(" in Pr\u00fcfung"); if (!sc.frames.isEmpty()) b.append("  \u00b7  ").append(sc.frames.size()).append(" iFrame(s)"); if (sc.parts > 0) b.append("  \u00b7  ").append(sc.parts).append(" Streamteile"); int no = sc.ads.get() + sc.popups + sc.over; if (no > 0) b.append("  \u00b7  ").append(no).append("x Werbung blockiert"); without.setVisibility(sc.block && ok == 0 && (t > 15 || sc.closed) ? VISIBLE : GONE); if (sc.encrypted) b.append("  \u00b7  Seite spielt verschl\u00fcsseltes Video (DRM)");
    if (sc.pageError.length() > 0) b.append("\n").append(sc.pageError); else if (sc.eps != null && sc.eps.note.length() > 0) b.append("\n").append(sc.eps.note); else if (n == 0 && t > 12 && (sc.eps == null || sc.eps.offer() == null)) b.append("\nNoch kein Video. Manche Seiten laden es erst nach einem Klick: \u201eSeite anzeigen\u201c w\u00e4hlen und dort starten."); state.setText(b); show.setVisibility(sc.closed ? GONE : VISIBLE);
  }
  void update() {
    head(); View f = findFocus(); String old = f != null && f.getTag() instanceof String ? (String) f.getTag() : ""; if (old.length() > 0) moved = true; rows.removeAllViews(); View again = null, first = null; final Folgen fo = sc.eps;
    if (fo != null && sc.forE == null && !sc.closed) { String[] t = fo.offer(); if (t != null) { first = row("eps", t[0], t[1], fo.running ? fo::finish : () -> fo.start("")); if (old.equals("eps")) again = first; } }
    for (final Probe.Src s : sc.list()) {
      LinearLayout r = Ui.box(act, true); r.setBackground(Ui.bg(Ui.SEL, Ui.NAV, 8)); r.setPadding(Ui.dp(16), Ui.dp(9), Ui.dp(16), Ui.dp(9)); r.setTag(s.url); String d = s.live ? "LIVE" : s.secs > 0 ? Ui.time((int) (s.secs * 1000)) : "", res = s.res(), z = s.kind == Probe.FILE ? Probe.size(s.size) : "";
      TextView t = Ui.tv(act, (s.ad ? "Werbung  \u00b7  " : "") + s.type() + (res.length() > 0 ? "  \u00b7  " + res : "") + (d.length() > 0 ? "  \u00b7  " + d : "") + (z.length() > 0 ? "  \u00b7  " + z : ""), 16, Ui.TXT, true, 1), u = Ui.tv(act, s.checking ? "Wird gepr\u00fcft \u2026" : s.ok ? address(s) + (s.mime.length() > 0 ? "  \u00b7  " + s.mime : "") + "  \u00b7  " + s.how : s.error, 13, Ui.MUT, false, 2); t.setTextColor(Ui.col(s.ok ? Ui.TXT : Ui.MUT, false)); u.setTextColor(Ui.col(s.ok || s.checking ? Ui.MUT : 0xFFF0A03C, false)); t.setDuplicateParentStateEnabled(true); u.setDuplicateParentStateEnabled(true); r.addView(t); r.addView(u);
      act.click(r, () -> { if (s.ok) act.playSource(sc, s); else details(s); }, () -> details(s)); rows.addView(r, Ui.lp(-1, -2, 0, 0, 0, 0, 6)); if (s.url.equals(old)) again = r; if (first == null && s.ok && !s.ad) first = r;
    }
    if (fo != null && sc.forE == null && !sc.closed && !fo.running) for (final String[] g : fo.maybe()) { View r = row("g:" + g[0], g[1], g[2], () -> fo.start(g[0])); if (old.equals("g:" + g[0])) again = r; }
    good = first; if (again != null) again.requestFocus(); else if (old.length() > 0) show.requestFocus(); else if (first != null && !moved && show.isFocused()) { moved = true; first.requestFocus(); }
  }
  private View row(String tag, String a, String b, Runnable go) { LinearLayout r = Ui.box(act, true); r.setBackground(Ui.bg(Ui.SEL, Ui.NAV, 8)); r.setPadding(Ui.dp(16), Ui.dp(9), Ui.dp(16), Ui.dp(9)); r.setTag(tag); TextView t = Ui.tv(act, a, 16, Ui.TXT, true, 1), u = Ui.tv(act, b, 13, Ui.MUT, false, 2); t.setTextColor(Ui.col(Ui.TXT, false)); u.setTextColor(Ui.col(Ui.MUT, false)); t.setDuplicateParentStateEnabled(true); u.setDuplicateParentStateEnabled(true); r.addView(t); r.addView(u); act.click(r, go, null); rows.addView(r, Ui.lp(-1, -2, 0, 0, 0, 0, 6)); return r; }
  static String address(Probe.Src s) { Uri x = Uri.parse(s.url); String p = String.valueOf(x.getPath()); if (p.length() > 46) p = "\u2026" + p.substring(p.length() - 46); return x.getHost() + p; }
  void details(final Probe.Src s) {
    String i = "Art: " + s.type() + "\nMIME-Typ: " + or(s.mime) + "\nAufl\u00f6sungen: " + or(s.res()) + "\nDauer: " + (s.live ? "Livestream" : s.secs > 0 ? Ui.time((int) (s.secs * 1000)) : "unbekannt") + "\nGr\u00f6\u00dfe: " + (s.kind == Probe.FILE ? or(Probe.size(s.size)) : "Stream") + "\nGefunden durch: " + s.how + (s.frame.length() > 0 ? "\nIn: " + s.frame : "") + (s.error.length() > 0 ? "\n\n" + s.error : "") + "\n\n" + s.url;
    final boolean can = s.kind != Probe.BLOB && !s.drm; Ui.panel(act, s.ok ? "Quelle" : "Nicht abspielbar", i, can ? new String[]{s.ok ? "Abspielen" : "Trotzdem versuchen", "Zur\u00fcck"} : new String[]{"Zur\u00fcck"}, n -> { if (can && n == 0) act.playSource(sc, s); });
  }
  private static String or(String s) { return s.length() > 0 ? s : "unbekannt"; }
}
