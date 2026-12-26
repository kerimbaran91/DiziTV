package com.kerim.dizitv;
import android.graphics.drawable.GradientDrawable; import android.util.Log; import android.view.*; import android.widget.*;
/**
 * Vorschlaege der Webseite unter dem laufenden Video (nur Katalog- und Einzelvideos, nie bei Serien).
 * Startet erst nach dem ersten Bild, liest nur Titel, Bild und Dauer (Katalog, js/kat.js) und oeffnet eine Videoseite erst nach der Auswahl.
 * Findet sich nichts oder geht etwas schief, bleibt der Player wie er ist.
 */
class Vorschlaege {
  final Player p; final Katalog k; boolean offen, ende; private LinearLayout panel; private TextView hint;
  Vorschlaege(Player pl) { p = pl; k = new Katalog(p.act, p.ep().page, this); }
  private boolean an;
  /** Das Hauptvideo laeuft. */
  void laeuft() { if (an) return; an = true; if (p.video instanceof WebVid) seite(((WebVid) p.video).sc); else { boolean voll = da() && gelesen != null && gelesen.fertig() && !k.luecken(); k.frei(); if (!voll) kalt(); } gelesen = null; }
  private Scanner gelesen;
  /** Mitlesen, solange die Seite vom Suchen noch geladen ist oder das Video in ihrem Player laeuft. */
  void seite(Scanner sc) { gelesen = sc; k.mitlesen(sc); }
  /** Keine Seite geladen oder dort noch nichts zu sehen: spaeter leise laden, wenn das Video sicher laeuft. */
  private void kalt() { p.h.postDelayed(new Runnable() { public void run() { if (p.closed || p.vor != Vorschlaege.this) return; if (p.video == null || !p.prepared || !p.video.isPlaying()) { p.h.postDelayed(this, 1000); return; } k.leise(); } }, 2500); }
  boolean da() { return !k.list.isEmpty(); }
  /** Vom Katalog bei jeder Aenderung. */
  void neu() {
    if (p.closed) return; if (hint == null && da()) { hint = Ui.tv(p.act, "", 13, Ui.MUT, false, 1); hint.setGravity(Gravity.CENTER); hint.setPadding(0, Ui.dp(8), 0, 0); hint.setOnClickListener(v -> auf()); hint.setFocusable(false); p.over.addView(hint, -1, -2); Log.i("DiziTV", "Vorschlaege: " + k.list.size()); }
    if (hint != null) hint.setText("\u25be  Vorschl\u00e4ge");
  }
  void auf() {
    if (offen || !da() || p.closed || p.test) return; if (panel == null) bauen(); p.overlay(false); p.h.removeCallbacks(p.hide); offen = true; k.breite();
    int g = p.getHeight(); panel.setLayoutParams(new FrameLayout.LayoutParams(-1, Math.max(Math.min(g, Ui.dp(236)), g * 56 / 100), Gravity.BOTTOM)); panel.setVisibility(View.VISIBLE); panel.bringToFront(); p.act.focus(k.grid); Log.i("DiziTV", "Vorschlaege offen: " + k.list.size());
  }
  void zu(boolean knoepfe) {
    if (!offen) return; offen = false; panel.setVisibility(View.GONE); Log.i("DiziTV", "Vorschlaege zu"); if (ende) { p.act.fertig(); return; } if (knoepfe) { p.overlay(true); p.knopf(); } else p.requestFocus();
  }
  private void bauen() {
    panel = Ui.box(p.act, true); panel.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xFA0B0D0F, 0xF20B0D0F, 0xD90B0D0F})); panel.setPadding(Ui.dp(36), Ui.dp(10), Ui.dp(24), 0); panel.setClickable(true); panel.setVisibility(View.GONE);
    TextView t = Ui.tv(p.act, "Vorschl\u00e4ge", 17, Ui.TXT, true, 1); t.setPadding(Ui.dp(6), 0, 0, Ui.dp(4)); if (p.act.touch) { t.setText("Vorschl\u00e4ge   \u25be"); t.setPadding(Ui.dp(6), Ui.dp(6), 0, Ui.dp(8)); t.setOnClickListener(v -> zu(false)); t.setFocusable(false); } panel.addView(t, -1, -2); panel.addView(k.grid, new LinearLayout.LayoutParams(-1, 0, 1)); p.addView(panel, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
  }
  /** Tasten bei offener Leiste: Hoch in der ersten Reihe geht zurueck zu den Knoepfen, alles andere macht das Raster. */
  boolean key(int c, boolean dn) { if (c != KeyEvent.KEYCODE_DPAD_UP || k.grid.getSelectedItemPosition() >= k.cols) { if (dn && !k.grid.hasFocus()) k.grid.requestFocus(); return false; } if (dn) zu(true); return true; }
  // Handy: nach oben wischen oeffnet, nach unten wischen schliesst
  private float x0, y0;
  boolean wisch(MotionEvent e) {
    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { x0 = e.getX(); y0 = e.getY(); } if (e.getActionMasked() != MotionEvent.ACTION_UP) return false; float dx = Math.abs(e.getX() - x0), dy = e.getY() - y0;
    if (Math.abs(dy) < Ui.dp(50) || Math.abs(dy) < dx * 1.5f) return false; if (dy < 0 && !offen && da()) { auf(); return true; } if (dy > 0 && offen) { zu(false); return true; } return false;
  }
  void stop() { offen = false; k.stop(); }
}
