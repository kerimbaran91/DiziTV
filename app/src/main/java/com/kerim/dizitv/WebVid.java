package com.kerim.dizitv;
import android.content.Context; import android.view.*; import android.webkit.WebView; import androidx.webkit.JavaScriptReplyProxy; import org.json.JSONObject;
/** Ersatz, wenn die App keine direkte Quelle abspielen kann: das Video laeuft im Player der Webseite, gross gestellt und ferngesteuert. DRM behandelt dabei allein die Webseite. */
class WebVid extends Bild {
  final Scanner sc; private Cb cb; private final JavaScriptReplyProxy to; private int pos, dur, start; boolean keep; private int bits; private boolean paused, ended, seek, ready, seen, wait, live;
  WebVid(MainActivity a, Scanner s, int startMs, Cb c) {
    super(a); sc = s; cb = c; start = startMs; Scanner.El m = s.main(); to = m == null ? null : s.to.get(m.id); s.page2 = this; s.fired = true; s.hit = null; setFocusable(false); setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS); setBackgroundColor(0xFF000000);
    WebView w = s.web; if (w == null || to == null) { Net.UI.post(() -> { if (cb != null) cb.error("Der Player der Webseite l\u00e4sst sich nicht steuern."); }); return; }
    if (w.getParent() != null) ((ViewGroup) w.getParent()).removeView(w); w.setFocusable(false); w.setFocusableInTouchMode(false); addView(w, -1, -1); Web.quiet(a, false); post("full", 0); post("play", 0); Net.UI.postDelayed(() -> { if (cb != null && !ready) cb.error("Der Player der Webseite startet nicht."); }, 12000);
  }
  private void post(String c, long v) { if (to != null) Scanner.post(to, c, v); }
  void state(JSONObject o) {
    if (o.optInt("vi") == 1) bits |= 1; if (o.optInt("au") == 1) bits |= 2; if (cb == null) return; pos = o.optInt("ps"); int d = o.optInt("du"); live = d < 0; dur = Math.max(0, d); paused = o.optInt("pa") == 1; seek = o.optInt("sk") == 1; boolean w = o.optInt("wa") == 1;
    if (!ready && (dur > 0 || live) && !w) { ready = true; if (start > 0 && seek && start < dur) { pos = start; post("seek", start); } cb.ready(); }
    if (ready && !seen && !paused && !w) { seen = true; cb.picture(); } if (ready && w != wait && !paused) { wait = w; cb.buffering(w); } boolean e = o.optInt("en") == 1; if (e && !ended) { ended = true; if (cb != null) cb.ended(); } else if (!e) ended = false;
  }
  boolean isLive() { return live; } boolean isPlaying() { return !paused && !ended; } void pause() { paused = true; post("pause", 0); } void start() { paused = false; post("play", 0); }
  int getCurrentPosition() { return pos; } int getDuration() { return dur; } boolean canSeek() { return ready && seek && dur > 0; } void seekTo(int ms) { if (!seek) return; pos = ms; post("seek", ms); }
  int tracks() { return bits; }
  @Override void format(int f) { post("fit", f); }
  /** keep = beim Testen: Seite geladen lassen und zurueck in den Hintergrund legen. */
  void stopPlayback() { cb = null; sc.page2 = null; if (!keep) { sc.stop(); return; } post("pause", 0); if (sc.web != null) { removeView(sc.web); sc.show(false); } }
  // Beruehrungen gehoeren dem Player der App, nicht der Webseite
  @Override public boolean onInterceptTouchEvent(MotionEvent e) { return true; } @Override public boolean onTouchEvent(MotionEvent e) { return false; }
}
