package com.kerim.dizitv;
import android.graphics.drawable.GradientDrawable; import android.os.*; import android.view.*; import android.widget.*;
import java.text.SimpleDateFormat; import java.util.*;
/** Vollbildplayer: eine Folge laden, abspielen, Stelle merken, naechste Folge. */
class Player extends FrameLayout {
  final MainActivity act; final Series s; int idx, startAt, retries, wanted = -1; boolean prepared, paused, closed; Web web; Vid video; int lastPos, lastDur;
  final LinearLayout over, buttons; final FrameLayout top, load; final TextView title, time, clock, loadText, loadSub; final SeekBar bar; final ProgressBar spin; final TextView bPlay, bNext, bPrev, bSrc;
  final Handler h = new Handler(Looper.getMainLooper());
  final Runnable hide = new Runnable() { public void run() { if (video != null && video.isPlaying() && wanted < 0) overlay(false); } };
  final Runnable commit = new Runnable() { public void run() { if (wanted >= 0 && video != null && prepared) seek(wanted); wanted = -1; poke(); } };
  final Runnable tick = new Runnable() { public void run() { refresh(); h.postDelayed(this, 500); } };
  final Runnable saver = new Runnable() { public void run() { save(false); if (prepared && lastPos > startAt + 60000) retries = 0; h.postDelayed(this, 5000); } };

  Player(MainActivity a, Series se, int i, int start) {
    super(a); act = a; s = se; setBackgroundColor(0xFF000000); setKeepScreenOn(true);
    top = new FrameLayout(a); top.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xAA000000, 0})); top.setPadding(Ui.dp(32), Ui.dp(18), Ui.dp(32), Ui.dp(30));
    clock = Ui.tv(a, "", 16, Ui.TXT, true, 1); top.addView(clock, new LayoutParams(-2, -2, Gravity.RIGHT)); addView(top, new LayoutParams(-1, -2, Gravity.TOP));
    over = Ui.box(a, true); over.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xF2050709, 0x99050709, 0})); over.setPadding(Ui.dp(40), Ui.dp(50), Ui.dp(40), Ui.dp(16));
    title = Ui.tv(a, "", 18, Ui.TXT, true, 1); over.addView(title);
    bar = new SeekBar(a); bar.setMax(1000); bar.setFocusable(false); bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACC)); bar.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.TXT)); bar.setPadding(Ui.dp(8), Ui.dp(8), Ui.dp(8), Ui.dp(8)); over.addView(bar, Ui.lp(-1, -2, 0, -8, 4, -8, 0));
    bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() { public void onProgressChanged(SeekBar b, int p, boolean user) { if (user && prepared) { h.removeCallbacks(commit); wanted = (int) ((long) video.getDuration() * p / 1000); time.setText(label(wanted)); } } public void onStartTrackingTouch(SeekBar b) { h.removeCallbacks(hide); } public void onStopTrackingTouch(SeekBar b) { h.post(commit); } });
    LinearLayout r = Ui.box(a, false); r.setGravity(Gravity.CENTER_VERTICAL); time = Ui.tv(a, "", 14, Ui.TXT, false, 1); r.addView(time, new LinearLayout.LayoutParams(0, -2, 1)); buttons = Ui.box(a, false); r.addView(buttons);
    bPlay = add("Pause", new Runnable() { public void run() { toggle(); } }); add("Von vorne", new Runnable() { public void run() { if (prepared) { seek(0); resume(); } } }); bPrev = add("Vorherige Folge", () -> go(idx - 1)); bNext = add("N\u00e4chste Folge", new Runnable() { public void run() { go(idx + 1); } }); bSrc = add("Quellen", () -> act.episodePage(s, ep())); bSrc.setVisibility(s.web() ? VISIBLE : GONE);
    over.addView(r, Ui.lp(-1, -2, 0, 0, 2, 0, 0)); addView(over, new LayoutParams(-1, -2, Gravity.BOTTOM));
    load = new FrameLayout(a); load.setBackgroundColor(0xFF000000); LinearLayout c = Ui.box(a, true); c.setGravity(Gravity.CENTER_HORIZONTAL); spin = new ProgressBar(a); spin.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.TXT)); c.addView(spin, Ui.dp(48), Ui.dp(48)); loadText = Ui.tv(a, "", 20, Ui.TXT, true, 1); loadSub = Ui.tv(a, "", 14, Ui.MUT, false, 1); loadText.setPadding(0, Ui.dp(18), 0, Ui.dp(4)); loadText.setGravity(Gravity.CENTER); loadSub.setGravity(Gravity.CENTER); loadSub.setMaxLines(3); c.addView(loadText, new LinearLayout.LayoutParams(-2, -2)); c.addView(loadSub, new LinearLayout.LayoutParams(-2, -2)); load.addView(c, new LayoutParams(-2, -2, Gravity.CENTER)); addView(load, -1, -1);
    setOnClickListener(new OnClickListener() { public void onClick(View v) { if (prepared) { if (over.getVisibility() == VISIBLE) overlay(false); else overlay(true); } } });
    setFocusable(true); setDefaultHighlight(this); overlay(false); start(i, start); h.postDelayed(saver, 5000);
  }
  static void setDefaultHighlight(View v) { if (Build.VERSION.SDK_INT >= 26) try { View.class.getMethod("setDefaultFocusHighlightEnabled", boolean.class).invoke(v, false); } catch (Exception e) { } }
  TextView add(String t, final Runnable r) { TextView b = Ui.button(act, t, new OnClickListener() { public void onClick(View v) { r.run(); poke(); } }); b.setTextSize(14); b.setPadding(Ui.dp(14), Ui.dp(7), Ui.dp(14), Ui.dp(7)); buttons.addView(b, Ui.lp(-2, -2, 0, 8, 0, 0, 0)); return b; }
  Ep ep() { return s.eps.get(idx); }
  void start(int i, int ms) { idx = i; startAt = ms; retries = 0; lastPos = ms; lastDur = act.store.dur(ep()); title.setText(s.video() ? s.name : s.name + "  \u00b7  Staffel " + ep().season + "  \u00b7  Folge " + ep().num); bNext.setVisibility(i + 1 < s.eps.size() ? VISIBLE : GONE); bPrev.setVisibility(i > 0 ? VISIBLE : GONE); find(); }
  boolean open;
  void find() {
    stopVideo(); overlay(false); load.setVisibility(VISIBLE); spin.setVisibility(VISIBLE); loadText.setText(s.video() ? "Video wird geladen \u2026" : "Folge " + ep().num + " wird geladen \u2026"); stepAt = SystemClock.elapsedRealtime(); requestFocus();
    if (web != null) { web.close(); web = null; } if (rescan != null) { rescan.stop(); rescan = null; } final int my = ++search; if (s.video()) { findVideo(my); return; } if (s.web()) { findWeb(my); return; } final String[] c = open || retries > 0 ? null : act.store.stream(ep());
    if (c == null) { search(my); return; } if (act.fresh(ep())) { play(c[0], Web.headers(c[0], c[1])); return; }
    step2("Gemerkte Adresse wird gepr\u00fcft"); act.verify(ep(), c, new MainActivity.Ok() { public void on(boolean ok) { if (closed || search != my) return; search++; if (ok) play(c[0], Web.headers(c[0], c[1])); else { act.store.dropStream(ep()); search(++search); } } });
  }
  int search; Scanner rescan;
  /** Video aus dem universellen Scanner: gemerkte Quelle direkt, bei Fehler die Seite neu scannen. */
  void findVideo(final int my) {
    final Ep e = ep(); if (retries == 0) { play(e.src, Scanner.headers(e.src, e.ua, e.ref), e.kind); return; }
    step2("Quelle wird neu gesucht"); final Scanner[] me = new Scanner[1]; me[0] = rescan = new Scanner(act, act.webHost, e.page, act.blockAds(), () -> { if (!closed && search == my && rescan == me[0]) { Probe.Src x = me[0].same(e.src); if (x != null) use(me[0], x); } }); rescan.start();
    h.postDelayed(() -> { if (closed || search != my || rescan != me[0]) return; List<Probe.Src> l = rescan.list(); if (!l.isEmpty() && l.get(0).ok) { use(rescan, l.get(0)); return; } String m = rescan.pageError.length() > 0 ? rescan.pageError : l.isEmpty() ? "Auf der Seite wurde kein Video mehr gefunden." : l.get(0).error; rescan.stop(); rescan = null; problem("Video nicht erreichbar", lastError + (lastError.length() > 0 ? "\n\n" : "") + m); }, 40000);
  }
  /** Folge einer beliebigen Webseite: gemerkte Quelle, sonst Folgenseite im Hintergrund oeffnen und Video suchen. */
  void findWeb(final int my) {
    final Ep e = ep(); if (retries == 0 && e.src.length() > 0 && System.currentTimeMillis() - e.srcAt < 43200000L) { play(e.src, Scanner.headers(e.src, e.ua, e.ref), e.kind); return; }
    step2("Folgenseite wird ge\u00f6ffnet"); final Scanner sc = rescan = new Scanner(act, act.webHost, e.page, act.blockAds(), null); sc.eps = new Folgen(sc, false, e, () -> { }, null); sc.start(); final long t0 = SystemClock.elapsedRealtime(); final long[] seen = {0};
    h.postDelayed(new Runnable() { public void run() {
      if (closed || search != my || rescan != sc) return; long now = SystemClock.elapsedRealtime(); Probe.Src x = sc.pick(); if (x != null && seen[0] == 0) seen[0] = now; if (now - t0 > 4000 && x == null) step2("Video wird gesucht");
      if (x != null) { boolean shortOne = !x.live && x.secs > 0 && x.secs < 120; if (now - seen[0] > (shortOne ? 12000 : 2500)) { android.util.Log.i("DiziTV", "Folgenquelle: S" + e.season + " F" + e.num + " " + x.url); sc.stop(); rescan = null; keep(sc, x, e); act.store.save(); play(e.src, Scanner.headers(e.src, e.ua, e.ref), e.kind); return; } }
      else if (now - t0 > 45000 || sc.web == null) { List<Probe.Src> l = sc.list(); String m = sc.pageError.length() > 0 ? sc.pageError : sc.eps.target != null ? "Der Knopf f\u00fcr diese Folge wurde auf der Seite nicht mehr gefunden." : sc.encrypted ? "Die Seite spielt verschl\u00fcsseltes Video (DRM). Das kann nur die Seite selbst abspielen." : l.isEmpty() ? "Auf der Folgenseite wurde keine zug\u00e4ngliche Videoquelle gefunden." + (sc.frames.isEmpty() ? "" : " Der eingebettete Player gibt keine frei.") : l.get(0).ad ? "Es wurde nur Werbung gefunden." : l.get(0).error; android.util.Log.w("DiziTV", "Folge ohne Video: " + m); sc.stop(); rescan = null; problem("Kein Video f\u00fcr diese Folge", m); return; }
      h.postDelayed(this, 500); } }, 500);
  }
  static void keep(Scanner sc, Probe.Src x, Ep e) { e.src = x.url; e.ref = x.referer; e.ua = sc.ua; e.kind = Math.max(0, x.kind); e.srcAt = System.currentTimeMillis(); }
  String lastError = "";
  void use(Scanner sc, Probe.Src x) { Ep e = ep(); sc.stop(); rescan = null; e.src = x.url; e.ref = x.referer; e.ua = sc.ua; e.kind = x.kind; act.store.save(); play(e.src, Scanner.headers(e.src, e.ua, e.ref), e.kind); }
  void search(final int my) {
    Web w = open ? null : act.takePre(ep()); boolean run = w != null; if (w == null) w = new Web(act, act.webHost); else stepAt = w.t0; final Web f = w; web = w; w.open = open;
    Web.PlayCb cb = new Web.PlayCb() { public void step(String t) { if (!closed && web == f) step2(t); } public void ready(String u, Map<String,String> hd) { if (closed || web != f) return; web = null; act.store.putStream(ep(), u, hd.get("User-Agent")); play(u, hd); } public void error(String m, String d) { if (closed || web != f) return; web = null; problem(m, d); } };
    if (run) w.adopt(cb); else w.resolve(ep(), cb);
  }
  void play(String u, Map<String,String> hd) { play(u, hd, Hls.kind(u) == 1 ? Probe.HLS : Probe.FILE); }
  void play(String u, Map<String,String> hd, int kind) {
    step2("Player startet"); prepared = false; paused = false; final Vid[] me = new Vid[1];
    final Vid v = new Vid(act, u, kind, hd, startAt, new Vid.Cb() {
      public void ready() { if (video != me[0] || closed) return; prepared = true; lastDur = video.getDuration(); android.util.Log.i("DiziTV", "bereit nach " + (SystemClock.elapsedRealtime() - stepAt) + " ms, Laenge " + lastDur); h.postDelayed(new Runnable() { public void run() { if (video == me[0] && prepared && !closed) load.setVisibility(GONE); } }, 4000); overlay(true); }
      public void picture() { if (video != me[0] || closed) return; android.util.Log.i("DiziTV", "erstes Bild nach " + (SystemClock.elapsedRealtime() - stepAt) + " ms"); load.setVisibility(GONE); }
      public void buffering(boolean on) { if (video == me[0] && !closed) Player.this.buffering(on); }
      public void error(String m) { if (video != me[0] || closed) return; android.util.Log.w("DiziTV", "Player-Fehler " + m); lastError = m; again(m); }
      public void ended() { if (video != me[0] || closed) return; if (!s.video() && lastDur > 0 && lastPos < lastDur - 180000) { again("Verbindung unterbrochen"); return; } act.store.setPos(s, ep(), 0, Math.max(1, lastDur), true); if (idx + 1 < s.eps.size()) { prepared = false; start(idx + 1, 0); } else act.back(); }
    });
    me[0] = v; video = v; addView(v, 0, new LayoutParams(-1, -1)); h.postDelayed(new Runnable() { public void run() { if (video == v && !prepared && !closed) again("Keine Antwort vom Videoserver"); } }, 30000);
  }
  String stepText = ""; long stepAt;
  final Runnable stepTick = new Runnable() { public void run() { if (load.getVisibility() != VISIBLE || spin.getVisibility() != VISIBLE) return; loadSub.setText((startAt > 0 ? "Weiter ab " + Ui.time(startAt) + "  \u00b7  " : "") + stepText + " \u2026 " + (SystemClock.elapsedRealtime() - stepAt) / 1000 + " s"); h.postDelayed(this, 1000); } };
  void step2(String t) { stepText = t; h.removeCallbacks(stepTick); stepTick.run(); }
  void buffering(boolean on) { if (load.getVisibility() == VISIBLE) return; clock.setText(on ? "Puffert \u2026" : now()); if (on) top.setVisibility(VISIBLE); else if (over.getVisibility() != VISIBLE) top.setVisibility(GONE); }
  /** Abgelaufene Adresse oder Netzfehler: Video neu suchen und an derselben Stelle weiter. */
  void again(String why) { save(false); act.store.dropStream(ep()); if (s.web()) { ep().src = ""; act.store.save(); } if (lastPos > 0) startAt = lastPos; if (++retries <= 1) find(); else { stopVideo(); problem(s.video() ? "Video kann nicht abgespielt werden" : "Folge kann nicht abgespielt werden", why); } }
  void problem(String m, String d) { load.setVisibility(VISIBLE); spin.setVisibility(GONE); loadText.setText(m); loadSub.setText(""); Ui.panel(act, m, d, new String[]{"Nochmal versuchen", s.video() ? "Seite neu scannen" : s.web() ? "Quellen und Seite anzeigen" : "Seite anzeigen und dort auf Play tippen", "Zur\u00fcck"}, new Ui.Pick() { public void on(int i) { if (closed) return; if (i == 1 && s.video()) act.scanner(ep().page); else if (i == 1 && s.web()) act.episodePage(s, ep()); else if (i < 2) { retries = 0; open = i == 1; find(); open = false; } else act.back(); } }).setOnCancelListener(new android.content.DialogInterface.OnCancelListener() { public void onCancel(android.content.DialogInterface d2) { if (!closed) act.back(); } }); }
  void seek(int ms) { lastPos = ms; video.seekTo(ms); }
  void resume() { paused = false; video.start(); overlay(true); }
  void toggle() { if (!prepared) return; if (video.isPlaying()) { video.pause(); paused = true; save(false); overlay(true); } else resume(); }
  void go(int i) { if (i < 0 || i >= s.eps.size()) return; save(false); start(i, act.store.startPos(s.eps.get(i))); }
  void save(boolean end) { if (video != null && prepared && load.getVisibility() != VISIBLE) { int p = video.getCurrentPosition(); if (video.isLive()) { act.store.touch(s, ep()); return; } if (p > 0) { lastPos = p; act.store.setPos(s, ep(), p, video.getDuration(), end); } } }
  String now() { return new SimpleDateFormat("EE, d. MMM  HH:mm", Locale.GERMANY).format(new Date()); }
  String label(int p) { return video != null && video.isLive() ? "LIVE" : Ui.time(p) + " / " + Ui.time(video == null ? 0 : video.getDuration()); }
  void refresh() { if (video == null || !prepared) return; int d = video.getDuration(), p = wanted >= 0 ? wanted : video.getCurrentPosition(); bar.setProgress(d > 0 ? (int) ((long) p * 1000 / d) : 0); time.setText(label(p)); bPlay.setText(video.isPlaying() ? "Pause" : "Abspielen"); }
  void overlay(boolean on) { over.setVisibility(on ? VISIBLE : GONE); top.setVisibility(on ? VISIBLE : GONE); h.removeCallbacks(tick); if (on) { clock.setText(now()); h.post(tick); poke(); } else requestFocus(); }
  void poke() { h.removeCallbacks(hide); h.postDelayed(hide, 5000); }
  void step(int dir, int rep) { if (!prepared || video.getDuration() <= 0) return; int st = rep < 3 ? 10000 : rep < 10 ? 30000 : rep < 25 ? 60000 : 300000, from = wanted >= 0 ? wanted : video.getCurrentPosition(); wanted = Math.max(0, Math.min(from + dir * st, video.getDuration() - 5000)); if (over.getVisibility() != VISIBLE) overlay(true); refresh(); h.removeCallbacks(commit); h.postDelayed(commit, 700); poke(); }
  boolean inButtons() { return buttons.hasFocus(); }
  boolean key(KeyEvent e) {
    int k = e.getKeyCode(); boolean dn = e.getAction() == KeyEvent.ACTION_DOWN, first = dn && e.getRepeatCount() == 0; if (k == KeyEvent.KEYCODE_BACK || !prepared) return k == KeyEvent.KEYCODE_DPAD_CENTER; poke();
    switch (k) {
      case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: if (first) toggle(); return true;
      case KeyEvent.KEYCODE_MEDIA_PLAY: if (first && !video.isPlaying()) toggle(); return true;
      case KeyEvent.KEYCODE_MEDIA_PAUSE: if (first && video.isPlaying()) toggle(); return true;
      case KeyEvent.KEYCODE_MEDIA_NEXT: if (first) go(idx + 1); return true;
      case KeyEvent.KEYCODE_MEDIA_PREVIOUS: if (first) go(idx - 1); return true;
      case KeyEvent.KEYCODE_MEDIA_REWIND: if (dn) step(-1, e.getRepeatCount()); return true;
      case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD: if (dn) step(1, e.getRepeatCount()); return true;
      case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_RIGHT: if (inButtons()) return false; if (dn) step(k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1, e.getRepeatCount()); return true;
      case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: if (inButtons()) return false; if (first) { if (wanted >= 0) { h.removeCallbacks(commit); commit.run(); } else toggle(); } return true;
      case KeyEvent.KEYCODE_DPAD_DOWN: if (first) { if (over.getVisibility() != VISIBLE) overlay(true); else buttons.getChildAt(0).requestFocus(); } return true;
      case KeyEvent.KEYCODE_DPAD_UP: if (first) { if (over.getVisibility() != VISIBLE) overlay(true); else requestFocus(); } return true;
    } return false;
  }
  /** true = nur die Einblendung geschlossen */
  boolean back() { if (prepared && over.getVisibility() == VISIBLE && video.isPlaying()) { overlay(false); return true; } return false; }
  void stopVideo() { prepared = false; wanted = -1; h.removeCallbacks(commit); if (video != null) { Vid v = video; video = null; try { v.stopPlayback(); } catch (Exception e) { } removeView(v); } }
  void close() { save(false); closed = true; h.removeCallbacksAndMessages(null); if (web != null) { web.close(); web = null; } if (rescan != null) { rescan.stop(); rescan = null; } stopVideo(); }
}
