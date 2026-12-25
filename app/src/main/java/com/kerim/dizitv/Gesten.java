package com.kerim.dizitv;
import android.graphics.*; import android.view.*;
/** Doppeltippen zum Spulen mit Rueckmeldung wie bei YouTube. Wird nur auf Geraeten mit Touchscreen angelegt. */
class Gesten extends View {
  private static final int MORE = 650; // so lange zaehlt jeder weitere Tipp dazu
  private final Player p; private final GestureDetector g; private final Paint c = new Paint(1), t = new Paint(1); private final Path half = new Path(), tri = new Path(); private int dir, sum, from, goal; private long last; private float tx, ty, wave = 1, show; private long t0; private boolean mine, single; private long up; private float ux, uy;
  Gesten(Player pl) {
    super(pl.getContext()); p = pl; t.setColor(0xFFFFFFFF); t.setTextAlign(Paint.Align.CENTER); t.setTypeface(Typeface.DEFAULT_BOLD); t.setTextSize(Ui.dp(15)); setVisibility(GONE);
    g = new GestureDetector(pl.getContext(), new GestureDetector.SimpleOnGestureListener() {
      @Override public boolean onDown(MotionEvent e) { return true; }
      @Override public boolean onSingleTapConfirmed(MotionEvent e) { single = true; p.performClick(); return true; }
      @Override public boolean onDoubleTap(MotionEvent e) { add(e.getX(), e.getY(), true); return true; } }, Net.UI);
    g.setIsLongpressEnabled(false);
  }
  /** Vom Player bei jeder Beruehrung neben den Knoepfen. */
  boolean touch(MotionEvent e) {
    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { if (Trace.on) android.util.Log.i("DiziTV", "Tipp bei " + e.getEventTime()); mine = dir != 0 && e.getEventTime() - last < MORE; if (mine) { add(e.getX(), e.getY(), false); return true; }
      // War das Geraet kurz beschaeftigt, gilt der erste Tipp schon als einfacher Tipp. Es zaehlt aber, wann wirklich getippt wurde.
      if (single && e.getEventTime() - up < ViewConfiguration.getDoubleTapTimeout() && Math.hypot(e.getX() - ux, e.getY() - uy) < Ui.dp(100)) { single = false; mine = true; p.performClick(); add(e.getX(), e.getY(), true); return true; } single = false; }
    if (e.getActionMasked() == MotionEvent.ACTION_UP) { up = e.getEventTime(); ux = e.getX(); uy = e.getY(); }
    if (mine) return true; return g.onTouchEvent(e);
  }
  private void add(float x, float y, boolean first) {
    if (!p.prepared || p.video == null || !p.video.canSeek()) return; int d = x < p.getWidth() / 2f ? -1 : 1, step = p.act.jump() * 1000; last = android.os.SystemClock.uptimeMillis(); if (first || d != dir) { from = first || p.wanted < 0 ? p.wanted >= 0 ? p.wanted : p.video.getCurrentPosition() : p.wanted; sum = 0; dir = d; goal = from; }
    // nicht ueber Anfang oder Ende hinaus
    int end = Math.max(0, p.video.getDuration() - 1000), n = Math.max(0, Math.min(end, goal + d * step)); if (d > 0 && goal > end) n = goal; if (n == goal && sum == 0) return; if (n != goal) sum = Math.min(sum + step, Math.max(1000, Math.abs(n - from) + 999)); goal = n; p.jumpTo(goal); android.util.Log.i("DiziTV", "Doppeltipp " + label() + " -> " + goal + " ms von " + p.video.getDuration()); tx = x; ty = y; animate2();
  }
  private String label() { return (dir > 0 ? "+" : "\u2212") + sum / 1000 + " Sekunden"; }
  // Eigene Uhr statt ValueAnimator: funktioniert auch, wenn Animationen im System abgeschaltet sind
  private void animate2() { t0 = android.os.SystemClock.uptimeMillis(); setVisibility(VISIBLE); removeCallbacks(frame); frame.run(); }
  private final Runnable frame = new Runnable() { public void run() { float f = (android.os.SystemClock.uptimeMillis() - t0) / (float) (MORE + 250); wave = Math.min(1, f); show = f < 0.75f ? 1 : Math.max(0, (1 - f) * 4); if (f >= 1) { dir = 0; setVisibility(GONE); return; } invalidate(); postOnAnimation(this); } };
  @Override protected void onDraw(Canvas k) {
    if (dir == 0) return; int w = getWidth(), h = getHeight(); boolean r = dir > 0; float in = w * 0.5f, bow = w * 0.09f; half.reset(); if (r) { half.moveTo(w, 0); half.lineTo(in + bow, 0); half.quadTo(in - bow, h / 2f, in + bow, h); half.lineTo(w, h); } else { half.moveTo(0, 0); half.lineTo(in - bow, 0); half.quadTo(in + bow, h / 2f, in - bow, h); half.lineTo(0, h); } half.close();
    c.setColor(0xFFFFFFFF); c.setAlpha((int) (38 * show)); k.drawPath(half, c); k.save(); k.clipPath(half); float q = Math.min(1, wave * 2.2f); c.setAlpha((int) (52 * show * (1 - q * 0.6f))); k.drawCircle(tx, ty, Ui.dp(30) + q * w * 0.45f, c); k.restore();
    float cx = r ? w * 0.77f : w * 0.23f, cy = h / 2f - Ui.dp(10), s = Ui.dp(8); for (int i = 0; i < 3; i++) { float at = (wave * 3.2f + 3 - i * 0.33f) % 1f; c.setAlpha((int) (255 * show * (0.3f + 0.7f * (float) Math.max(0, Math.sin(at * Math.PI))))); float x = cx + dir * (i - 1) * s * 2.1f; tri.reset(); tri.moveTo(x - dir * s, cy - s * 1.1f); tri.lineTo(x + dir * s, cy); tri.lineTo(x - dir * s, cy + s * 1.1f); tri.close(); k.drawPath(tri, c); }
    t.setAlpha((int) (255 * show)); k.drawText(label(), cx, cy + Ui.dp(34), t);
  }
  void stop() { removeCallbacks(frame); dir = 0; setVisibility(GONE); }
}
