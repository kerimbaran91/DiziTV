package com.kerim.dizitv;
import android.graphics.drawable.GradientDrawable; import android.os.*; import android.view.*; import android.widget.*;
import java.text.SimpleDateFormat; import java.util.*;
/** Vollbildplayer: eine Folge laden, abspielen, Stelle merken, naechste Folge. */
class Player extends FrameLayout {
  final MainActivity act; final Series s; int idx, startAt, retries, wanted = -1; boolean prepared, paused, closed; Web web; Bild video; Gesten taps; TextView debug; Trace tr = new Trace(""); LinearLayout line; int lastPos, lastDur;
  final LinearLayout over, buttons; final FrameLayout top, load; final TextView title, time, clock, loadText, loadSub; final SeekBar bar; final ProgressBar spin; final TextView bPlay, bNext, bPrev, bSrc, bQual, tTake, tNext, tList;
  /** Probelauf: Quelle aus der Testseite ansehen, dann nehmen oder weiter testen. */
  boolean test, startedOnce; Scanner tsc; Probe.Src tx; private Ep te;
  final Handler h = new Handler(Looper.getMainLooper());
  final Runnable hide = new Runnable() { public void run() { if (video != null && video.isPlaying() && wanted < 0) overlay(false); } };
  final Runnable commit = new Runnable() { public void run() { if (wanted >= 0 && video != null && prepared) seek(wanted); wanted = -1; poke(); } };
  final Runnable tick = new Runnable() { public void run() { refresh(); h.postDelayed(this, 500); } };
  final Runnable saver = new Runnable() { public void run() { save(false); try { act.bilder.beimSchauen(Player.this); } catch (Throwable e) { } if (prepared && lastPos > startAt + 60000) retries = 0; h.postDelayed(this, 5000); } };

  Player(MainActivity a, Series se, int i, int start) {
    super(a); act = a; s = se; setBackgroundColor(0xFF000000); setKeepScreenOn(true);
    top = new FrameLayout(a); top.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xAA000000, 0})); top.setPadding(Ui.dp(32), Ui.dp(18), Ui.dp(32), Ui.dp(30));
    clock = Ui.tv(a, "", 16, Ui.TXT, true, 1); top.addView(clock, new LayoutParams(-2, -2, Gravity.RIGHT)); addView(top, new LayoutParams(-1, -2, Gravity.TOP));
    over = Ui.box(a, true); over.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xF2050709, 0x99050709, 0})); over.setPadding(Ui.dp(40), Ui.dp(50), Ui.dp(40), Ui.dp(16));
    title = Ui.tv(a, "", 18, Ui.TXT, true, 1); over.addView(title);
    bar = new SeekBar(a); bar.setMax(1000); bar.setFocusable(false); bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACC)); bar.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.TXT)); bar.setPadding(Ui.dp(8), Ui.dp(8), Ui.dp(8), Ui.dp(8)); over.addView(bar, Ui.lp(-1, -2, 0, -8, 4, -8, 0));
    bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() { public void onProgressChanged(SeekBar b, int p, boolean user) { if (user && prepared) { h.removeCallbacks(commit); wanted = (int) ((long) video.getDuration() * p / 1000); time.setText(label(wanted)); } } public void onStartTrackingTouch(SeekBar b) { h.removeCallbacks(hide); } public void onStopTrackingTouch(SeekBar b) { h.post(commit); } });
    LinearLayout r = line = Ui.box(a, false); r.setGravity(Gravity.CENTER_VERTICAL); time = Ui.tv(a, "", 14, Ui.TXT, false, 1); r.addView(time, new LinearLayout.LayoutParams(0, -2, 1)); buttons = Ui.box(a, false); HorizontalScrollView hs = new HorizontalScrollView(a); hs.setHorizontalScrollBarEnabled(false); hs.setFocusable(false); hs.addView(buttons); r.addView(hs, new LinearLayout.LayoutParams(-2, -2));
    bPlay = add("Pause", new Runnable() { public void run() { toggle(); } }); add("Von vorne", new Runnable() { public void run() { if (prepared) { seek(0); resume(); } } }); bPrev = add("Vorherige Folge", () -> go(idx - 1)); bNext = add("N\u00e4chste Folge", new Runnable() { public void run() { go(idx + 1); } }); bSrc = add("Quelle \u00e4ndern", () -> act.episodePage(s, ep(), "")); bSrc.setVisibility(s.web() || s.video() ? VISIBLE : GONE); bQual = add("Qualit\u00e4t", this::qualities); bQual.setVisibility(GONE); add("Bildformat", this::formate); tTake = add("Diese nehmen", this::take); tNext = add("N\u00e4chste testen", this::testNext); tList = add("Zur Liste", () -> act.back()); tTake.setVisibility(GONE); tNext.setVisibility(GONE); tList.setVisibility(GONE);
    over.addView(r, Ui.lp(-1, -2, 0, 0, 2, 0, 0)); addView(over, new LayoutParams(-1, -2, Gravity.BOTTOM)); intro = new Intro(this);
    load = new FrameLayout(a); load.setBackgroundColor(0xFF000000); LinearLayout c = Ui.box(a, true); c.setGravity(Gravity.CENTER_HORIZONTAL); spin = new ProgressBar(a); spin.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.TXT)); c.addView(spin, Ui.dp(48), Ui.dp(48)); loadText = Ui.tv(a, "", 20, Ui.TXT, true, 1); loadSub = Ui.tv(a, "", 14, Ui.MUT, false, 1); loadText.setPadding(0, Ui.dp(18), 0, Ui.dp(4)); loadText.setGravity(Gravity.CENTER); loadSub.setGravity(Gravity.CENTER); loadSub.setMaxLines(3); c.addView(loadText, new LinearLayout.LayoutParams(-2, -2)); c.addView(loadSub, new LinearLayout.LayoutParams(-2, -2)); load.addView(c, new LayoutParams(-2, -2, Gravity.CENTER)); addView(load, -1, -1);
    setOnClickListener(new OnClickListener() { public void onClick(View v) { if (vor != null && vor.offen) { vor.zu(false); return; } if (prepared && !test) { if (over.getVisibility() == VISIBLE) overlay(false); else overlay(true); } } });
    if (act.touch) { taps = new Gesten(this); addView(taps, 0, new LayoutParams(-1, -1)); }
    if (Trace.on) { debug = Ui.tv(a, "", 11, 0xFFB9F6CA, false, 0); debug.setTypeface(android.graphics.Typeface.MONOSPACE); debug.setBackgroundColor(0xB0000000); debug.setPadding(Ui.dp(10), Ui.dp(6), Ui.dp(10), Ui.dp(6)); addView(debug, new LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT)); h.post(new Runnable() { public void run() { if (closed) return; debug.setText(tr.text()); debug.setVisibility(tr.text().length() == 0 || picAt > 0 && SystemClock.elapsedRealtime() - picAt > 20000 ? GONE : VISIBLE); h.postDelayed(this, 400); } }); }
    layout2(); setFocusable(true); setDefaultHighlight(this); overlay(false); start(i, start); h.postDelayed(saver, 5000);
  }
  long picAt; Intro intro;
  // ---- Vorschlaege der Webseite: nur bei Katalog- und Einzelvideos, bei Serien bleibt vor immer leer ----
  Vorschlaege vor;
  /** sc = Seite, auf der das Video gerade gefunden wurde; null = das Video laeuft jetzt. */
  void vorschlag(Scanner sc) { if (test || closed || !s.video()) return; try { if (vor == null) { vor = new Vorschlaege(this); if (sc != null) vor.seite(sc); } if (sc == null) vor.laeuft(); } catch (Throwable e) { android.util.Log.w("DiziTV", "Vorschlaege: " + e); } }
  void knopf() { buttons.post(() -> { if (!closed) buttons.getChildAt(0).requestFocus(); }); }
  @Override public boolean onTouchEvent(MotionEvent e) { if (vor != null && vor.wisch(e)) { if (taps != null) { MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); taps.touch(c); c.recycle(); } return true; } return taps != null && e.getSource() != InputDevice.SOURCE_MOUSE ? taps.touch(e) : super.onTouchEvent(e); }
  /** Hochformat (nur Handy und Tablet): Zeit ueber den Knoepfen, sonst daneben. */
  void layout2() { boolean up = getResources().getConfiguration().orientation == 1; line.setOrientation(up ? 1 : 0); time.setLayoutParams(up ? new LinearLayout.LayoutParams(-1, -2) : new LinearLayout.LayoutParams(0, -2, 1)); time.setPadding(0, 0, 0, up ? Ui.dp(8) : 0); int x = Ui.dp(up ? 18 : 40); over.setPadding(x, Ui.dp(50), x, Ui.dp(up ? 28 : 16)); }
  @Override protected void onConfigurationChanged(android.content.res.Configuration c) { super.onConfigurationChanged(c); layout2(); }
  /** Sprung durch Doppeltippen: erst nach dem letzten Tipp wird wirklich gespult. */
  void jumpTo(int ms) { wanted = ms; h.removeCallbacks(commit); h.postDelayed(commit, 500); if (over.getVisibility() == VISIBLE) refresh(); }
  static void setDefaultHighlight(View v) { if (Build.VERSION.SDK_INT >= 26) try { View.class.getMethod("setDefaultFocusHighlightEnabled", boolean.class).invoke(v, false); } catch (Exception e) { } }
  TextView add(String t, final Runnable r) { TextView b = Ui.button(act, t, new OnClickListener() { public void onClick(View v) { r.run(); poke(); } }); b.setTextSize(14); b.setPadding(Ui.dp(14), Ui.dp(7), Ui.dp(14), Ui.dp(7)); buttons.addView(b, Ui.lp(-2, -2, 0, 8, 0, 0, 0)); return b; }
  Ep ep() { return s.eps.get(idx); }
  void start(int i, int ms) { ms = intro.ab(ms); idx = i; startAt = ms; retries = 0; lastPos = ms; lastDur = act.store.dur(ep()); title.setText(name()); bNext.setVisibility(i + 1 < s.eps.size() ? VISIBLE : GONE); bPrev.setVisibility(i > 0 ? VISIBLE : GONE); find(); }
  boolean open;
  void find() {
    if (vor != null && vor.offen) vor.zu(false); stopVideo(); picAt = 0; overlay(false); load.setVisibility(VISIBLE); spin.setVisibility(VISIBLE); loadText.setText(s.video() ? "Video wird geladen \u2026" : "Folge " + ep().num + " wird geladen \u2026"); stepAt = SystemClock.elapsedRealtime(); requestFocus();
    if (web != null) { web.close(); web = null; } final int my = ++search; if (s.video() || s.web()) { findScan(my); return; } final String[] c = open || retries > 0 ? null : act.store.stream(ep());
    if (c == null) { search(my); return; } if (act.fresh(ep())) { play(c[0], Web.headers(c[0], c[1])); return; }
    step2("Gemerkte Adresse wird gepr\u00fcft"); act.verify(ep(), c, new MainActivity.Ok() { public void on(boolean ok) { if (closed || search != my) return; search++; if (ok) play(c[0], Web.headers(c[0], c[1])); else { act.store.dropStream(ep()); search(++search); } } });
  }
  int search; Scanner rescan;
  long deadline; boolean freed;
  void buttons2() { for (TextView v : new TextView[]{tTake, tNext, tList}) v.setVisibility(test ? VISIBLE : GONE); for (int i = 0; i < buttons.getChildCount(); i++) { View v = buttons.getChildAt(i); if (v != tTake && v != tNext && v != tList) v.setVisibility(test ? GONE : VISIBLE); } qualButton(); if (!test) { bNext.setVisibility(idx + 1 < s.eps.size() ? VISIBLE : GONE); bPrev.setVisibility(idx > 0 ? VISIBLE : GONE); } }
  void startTest(Scanner sc, Probe.Src x) {
    test = true; intro.gesprungen = false; tsc = sc; tx = x; sc.hit = null; sc.lost = null; picAt = 0; stopVideo(); buttons2(); over.bringToFront(); load.setVisibility(VISIBLE); spin.setVisibility(VISIBLE); loadText.setText("Quelle wird getestet \u2026"); stepAt = SystemClock.elapsedRealtime(); startAt = act.testFrom; tr = Trace.start("Test " + x.type() + " " + x.top() + "  " + sc.page); te = new Ep(); android.util.Log.i("DiziTV", "Test: " + x.key() + " " + x.url); overlay(true); status(); act.focus(tNext);
    if (x.kind == Probe.PAGE) { if (sc.web == null) { testFail("Die Seite ist nicht mehr geladen. Bitte neu scannen."); return; } sc.hush(false); playPage(sc); if (video instanceof WebVid) ((WebVid) video).keep = true; return; }
    if (sc.web != null) sc.hush(true); keep(sc, x, te); playEp(te);
  }
  final Runnable statusTick = new Runnable() { public void run() { if (closed || !test) return; status(); h.postDelayed(this, 500); } };
  /** Zeigt, was wirklich ankommt. */
  private long goodAt; void status() { h.removeCallbacks(statusTick); int b0 = video == null ? 0 : video.tracks(); long now = SystemClock.elapsedRealtime();
    // Wer einfach weiterschaut, hat gewaehlt: nach 20 Sekunden mit Bild und Ton gilt die Quelle
    if (!prepared || picAt == 0 || b0 != 3 || !video.isPlaying()) goodAt = 0; else if (goodAt == 0) goodAt = now; else if (now - goodAt > 20000) { goodAt = 0; take(); return; }
    int b = video == null ? 0 : video.tracks(); String r = tx.top(); title.setText("Test:  " + tx.type() + (r.length() > 0 ? " " + r : "") + (prepared || picAt > 0 ? "     Bild " + (picAt > 0 && (b & 1) != 0 ? "\u2713" : "\u2717") + "   Ton " + ((b & 2) != 0 ? "\u2713" : "\u2717") : "")); h.postDelayed(statusTick, 500); }
  void testFail(String why) { tx.tested = "ging nicht: " + why.replace('\n', ' '); android.util.Log.i("DiziTV", "Test fehlgeschlagen: " + why.replace('\n', ' ')); tr.at("Test fehlgeschlagen: " + why.replace('\n', ' ')); stopVideo(); load.setVisibility(VISIBLE); spin.setVisibility(GONE); loadText.setText("Diese Quelle geht nicht"); h.removeCallbacks(stepTick); loadSub.setText(why); overlay(true); status(); act.focus(tNext); }
  void testNext() { List<Probe.Src> l = new ArrayList<Probe.Src>(); for (Probe.Src x : tsc.sichtbar()) if (x.ok || x == tx) l.add(x); int i = l.indexOf(tx); Probe.Src n = null; for (int k = 1; k <= l.size(); k++) { Probe.Src x = l.get((i + k) % l.size()); if (x != tx) { n = x; break; } } if (n == null) { act.toast("Mehr Quellen gibt es auf dieser Seite nicht"); return; } if (tx.tested.length() == 0 && picAt > 0) tx.tested = "getestet"; startTest(tsc, n); }
  // ---- Qualitaet (nur Webseiten): Wahl gilt fuer die ganze Serie ----
  boolean qualSet;
  void qualities() { final List<Integer> l = video == null ? new ArrayList<Integer>() : video.heights(); if (l.size() < 2) return; String[] t = new String[l.size() + 1]; t[0] = "Automatisch" + (s.qual <= 0 ? "   \u2713" : ""); for (int i = 0; i < l.size(); i++) t[i + 1] = l.get(i) + "p" + (l.get(i) == s.qual ? "   \u2713" : ""); Ui.panel(act, "Qualit\u00e4t", null, t, i -> { if (closed || video == null) return; s.qual = i == 0 ? -1 : l.get(i - 1); video.quality(s.qual); if (act.store.get(s.id) != null) act.store.save(); android.util.Log.i("DiziTV", "Qualitaet: " + s.qual); overlay(true); }); }
  // ---- Bildformat: gilt fuer die ganze Serie, bei Katalogvideos fuer alle ----
  static final String[] FORM = {"Original", "Vollbild", "St\u00e4rker vergr\u00f6\u00dfern", "Strecken"};
  int form() { return Math.max(0, Math.min(3, s.kachel ? act.store.prefs().getInt("katform", 0) : s.form)); }
  void format() { if (video != null && !test) video.format(form()); }
  void formate() { int f = form(); String[] t = new String[4]; String[] was = {"mit Balken", "ohne Balken", "", "alles sichtbar"}; for (int i = 0; i < 4; i++) t[i] = FORM[i] + (was[i].length() > 0 ? "  \u00b7  " + was[i] : "") + (i == f ? "   \u2713" : ""); Ui.panel(act, "Bildformat", "Vollbild schneidet am Rand etwas ab. St\u00e4rker vergr\u00f6\u00dfern hilft, wenn die Balken fest im Video sind. Strecken verzerrt das Bild etwas.", t, i -> { if (closed) return; if (s.kachel) act.store.prefs().edit().putInt("katform", i).apply(); else { s.form = i; if (act.store.get(s.id) != null) act.store.save(); } android.util.Log.i("DiziTV", "Bildformat: " + FORM[i]); format(); overlay(true); }); }
  void qualButton() { boolean on = !test && (s.web() || s.video()) && video != null && video.heights().size() > 1; bQual.setVisibility(on ? VISIBLE : GONE); }
  /** Wahl merken und ohne Unterbrechung weiterschauen. */
  void take() {
    if (video == null || !prepared) { act.toast("Diese Quelle spielt noch nicht"); return; } int b = video.tracks(); if (tx.kind != Probe.PAGE && tx.kind != Probe.BOTH && b != 0) tx.bits = b; Ep e = ep(); if (tx.kind == Probe.PAGE) { e.src = ""; e.au = ""; } else keep(tsc, tx, e); s.pick = tx.key(); if (tx.kind != Probe.PAGE && tx.top().length() == 0 && video.size().length() > 0) s.pick = tx.type() + "|" + video.size() + "|" + tx.bits; s.wayAt = 0; test = false; act.chosen(this); if (video instanceof WebVid) ((WebVid) video).keep = false; else tsc.stop();
    android.util.Log.i("DiziTV", "Quelle gewaehlt: " + s.pick); if (form() != 0) format(); act.toast(s.web() ? Series.name(s.pick) + " gilt jetzt f\u00fcr alle Folgen" : Series.name(s.pick) + " gemerkt"); title.setText(name()); buttons2(); overlay(true); requestFocus(); poke(); vorschlag(null); if (s.introDirekt && s.intro > 0 && !s.video() && video.canSeek() && video.getDuration() > s.intro + 1000 && video.getCurrentPosition() < s.intro) { android.util.Log.i("DiziTV", "Intro direkt uebersprungen: ab " + s.intro); seek(s.intro); } else intro.zeigen(15000);
  }
  String name() { return s.video() ? s.name : s.name + "  \u00b7  Staffel " + ep().season + "  \u00b7  Folge " + ep().num; }
  void playEp(Ep e) { au = e.au; akind = e.akind; ahead = e.ahead; play(e.src, Scanner.headers(e), e.kind); }
  private String au = "", ahead = ""; private int akind;
  /** Gewaehlte Quelle fehlt oder geht nicht: Testseite wieder zeigen, die Seite bleibt dabei geladen. */
  void retest(final String why) { final Scanner sc = rescan; rescan = null; final Ep e = ep(); tr.at("Zur\u00fcck zur Testseite: " + why.replace('\n', ' ')); android.util.Log.i("DiziTV", "Testseite wieder: " + why.replace('\n', ' ')); save(false); final int from = Math.max(startAt, lastPos); search++; stopVideo(); h.post(() -> act.retest(sc, s, e, from, Series.name(s.pick) + " geht bei dieser Folge nicht: " + why.replace('\n', ' ') + "  Bitte neu testen.")); }
  /** Scanner an diesen Player binden: Treffer, Ersatzweg und Zeitgrenze. */
  void wire(final Scanner sc, final int my, final Ep e) {
    rescan = sc; sc.tr = tr; if (sc.eps != null) sc.eps.auto = false; deadline = SystemClock.elapsedRealtime() + 45000;
    sc.hit = x -> { if (closed || search != my || rescan != sc) return; Probe.Src y = s.video() && sc.same(e.src) != null && !sc.same(e.src).failed && s.pick.length() == 0 ? sc.same(e.src) : x; android.util.Log.i("DiziTV", "Folgenquelle: S" + e.season + " F" + e.num + " " + y.url); sc.hush(true); keep(sc, y, e); act.store.save(); playEp(e); vorschlag(sc); };
    sc.web2 = () -> { if (!closed && search == my && rescan == sc) { android.util.Log.i("DiziTV", "Webseiten-Player: S" + e.season + " F" + e.num); playPage(sc); } };
    h.postDelayed(new Runnable() { public void run() { if (closed || search != my || rescan != sc || picAt > 0) return; long left = deadline - SystemClock.elapsedRealtime(); if (sc.web == null) left = 0; if (video != null || left > 0) { h.postDelayed(this, video != null ? 2000 : Math.min(left + 50, 3000)); return; } nothing(sc); } }, 3000);
  }
  /** Folge oder Video einer beliebigen Webseite: gemerkte Quelle sofort, sonst Seite im Hintergrund laden. Der Scanner meldet sich, sobald ein klarer Treffer da ist. */
  void findScan(final int my) {
    if (rescan != null) { rescan.stop(); rescan = null; } final Ep e = ep(); tr.save(act); tr = Trace.start(e.page + (s.web() ? "  S" + e.season + " F" + e.num : "")); picAt = 0; freed = false;
    if (act.give != null) { Scanner g = act.give; act.give = null; startTest(g, act.testSrc); return; }
    if (retries == 0 && !s.viaPage() && e.src.length() > 0 && (s.video() || System.currentTimeMillis() - e.srcAt < 43200000L)) { tr.at("Gemerkte Quelle wird benutzt"); playEp(e); return; }
    if (vor != null) vor.k.stop(); step2("Folgenseite wird ge\u00f6ffnet"); final Scanner sc = new Scanner(act, act.webHost, e.page, act.blockAds(), null); sc.quick = true; sc.pageFirst = s.pick.length() > 0 ? s.pick.startsWith("Webseiten-Player") : s.viaPage(); if (s.pick.length() > 0) { sc.want = s.pick; sc.lost = () -> { if (!closed && search == my && rescan == sc) retest(s.pick.startsWith("Webseiten-Player") ? "Der Player der Webseite startet nicht." : "Diese Quelle gibt es hier nicht."); }; } sc.eps = new Folgen(sc, false, e, () -> { }, null); if (s.kachel) { sc.prim = s.pick.length() == 0; sc.katq = e.katq; sc.katx = e.text; serieStatt(sc, my, e); } wire(sc, my, e); sc.start(); step2("Video wird gesucht");
  }
  /** Kachel fuehrt zu einer Serienseite statt zu einem Video: an die bisherige Serienerkennung uebergeben. */
  void serieStatt(final Scanner sc, final int my, final Ep e) { h.postDelayed(new Runnable() { public void run() { if (closed || search != my || rescan != sc || video != null || sc.katq.length() > 0) return; long t = SystemClock.elapsedRealtime() - sc.t0; boolean spielt = sc.pick() != null; for (Scanner.El x : sc.els.values()) if (!x.bg && !x.ad) spielt = true; if (!spielt && sc.eps.serie() && t > (sc.firstTap == 0 ? 4000 : 9000)) { android.util.Log.i("DiziTV", "Kachel ist eine Serie: " + e.page); act.scanner(e.page); return; }
      // Weder Video noch Player, aber viele Kacheln: Die Kachel fuehrt zu einer weiteren Uebersicht
      if (!spielt && !e.video && sc.eps.target == null && sc.frames.isEmpty() && sc.nurVorschau() && t > 5000) { vorschlag(sc); if (t > 7000 && uebersicht()) { android.util.Log.i("DiziTV", "Kachel ist eine Uebersicht: " + e.page); act.toast("Das ist eine \u00dcbersicht mit weiteren Videos"); act.unterKatalog(e.page, true); return; } }
      if (t < 30000) h.postDelayed(this, 500); } }, 2500); }
  /** Zeit abgelaufen, ohne dass etwas Abspielbares da war: genauen Grund nennen. */
  void nothing(Scanner sc) {
    if (s.pick.length() > 0) { retest(sc.pageError.length() > 0 ? sc.pageError : "Auf der Seite kam kein Video."); return; }
    List<Probe.Src> l = sc.list(); String m = sc.pageError.length() > 0 ? sc.pageError : sc.eps.target != null ? "Der Knopf f\u00fcr diese Folge wurde auf der Seite nicht mehr gefunden." : sc.encrypted ? "Die Seite spielt verschl\u00fcsseltes Video (DRM)." : l.isEmpty() ? "Auf der Folgenseite wurde keine zug\u00e4ngliche Videoquelle gefunden." + (sc.frames.isEmpty() ? "" : " Der eingebettete Player gibt keine frei.") : l.get(0).ad ? "Es wurde nur Werbung gefunden." : l.get(0).error.length() > 0 ? l.get(0).error : lastError.length() > 0 ? lastError : "Auf der Seite kam kein abspielbares Video.";
    android.util.Log.w("DiziTV", "Folge ohne Video: " + m); tr.at("Kein Video: " + m); tr.save(act); sc.stop(); rescan = null; problem(s.video() ? "Video nicht erreichbar" : "Kein Video f\u00fcr diese Folge", m);
  }
  static void keep(Scanner sc, Probe.Src x, Ep e) { e.src = x.url; e.ref = x.referer; e.ua = sc.ua; e.kind = Math.max(0, x.kind); e.srcAt = x.url.startsWith("data:") ? 0 : System.currentTimeMillis(); e.head = new org.json.JSONObject(sc.headers(x)).toString(); if (x.kind == Probe.BOTH) { e.kind = x.base; e.au = x.sound.url; e.akind = x.sound.kind; e.ahead = new org.json.JSONObject(sc.headers(x.sound)).toString(); } else e.au = e.ahead = ""; }
  String lastError = "";
  void search(final int my) {
    Web w = open ? null : act.takePre(ep()); boolean run = w != null; if (w == null) w = new Web(act, act.webHost); else stepAt = w.t0; final Web f = w; web = w; w.open = open;
    Web.PlayCb cb = new Web.PlayCb() { public void step(String t) { if (!closed && web == f) step2(t); } public void ready(String u, Map<String,String> hd) { if (closed || web != f) return; web = null; act.store.putStream(ep(), u, hd.get("User-Agent")); play(u, hd); } public void error(String m, String d) { if (closed || web != f) return; web = null; problem(m, d); } };
    if (run) w.adopt(cb); else w.resolve(ep(), cb);
  }
  void play(String u, Map<String,String> hd) { play(u, hd, Hls.kind(u) == 1 ? Probe.HLS : Probe.FILE); }
  void play(String u, Map<String,String> hd, int kind) {
    step2("Player startet"); prepared = false; paused = false; final Bild[] me = new Bild[1];
    boolean site = s.web() || s.video(); if (site) tr.at("\u00dcbergabe an ExoPlayer"); final Bild v = new Vid(act, u, kind, hd, startAt, site, !test && s.pick.endsWith("|3") ? 3 : 0, site ? au : "", akind, au.length() > 0 ? Scanner.map(ahead) : hd, !test && s.pick.contains("|") ? s.pick.split("\\|", -1)[1] : "", events(me)); if (site && !test && s.qual > 0) ((Vid) v).vorab(s.qual); attach(me, v);
  }
  /** Seite zeigt das Video selbst (keine direkte Quelle). */
  void playPage(Scanner sc) { step2("Player der Webseite startet"); prepared = false; paused = false; final Bild[] me = new Bild[1]; rescan = null; attach(me, new WebVid(act, sc, startAt, events(me))); }
  Bild.Cb events(final Bild[] me) { return new Bild.Cb() {
      public void ready() { if (video != me[0] || closed) return; prepared = true; if (test) act.focus(tTake); if (s.qual > 0 && !test) video.quality(s.qual); qualButton(); tr.once("Player bereit"); lastDur = video.getDuration(); intro.zuKurz(); android.util.Log.i("DiziTV", "bereit nach " + (SystemClock.elapsedRealtime() - stepAt) + " ms, Laenge " + lastDur); h.postDelayed(new Runnable() { public void run() { if (video == me[0] && prepared && !closed) load.setVisibility(GONE); } }, 4000); overlay(true); }
      public void picture() { if (video != me[0] || closed) return; if (picAt == 0 && form() != 0) format(); if (picAt == 0) android.util.Log.i("DiziTV", "erstes Bild nach " + (SystemClock.elapsedRealtime() - stepAt) + " ms, Stelle " + video.getCurrentPosition()); load.setVisibility(GONE); if (picAt == 0) { picAt = SystemClock.elapsedRealtime(); intro.zeigen(15000); boolean page = me[0] instanceof WebVid; if (!test && s.pick.length() == 0 && (s.web() || s.video()) && page != s.viaPage()) { s.wayAt = page ? System.currentTimeMillis() : 0; act.store.save(); } } tr.once("Erstes Bild"); tr.save(act); if (s.kachel && act.store.get(s.id) == null) act.store.put(s); vorschlag(null); if (rescan != null) { rescan.stop(); rescan = null; } }
      public void buffering(boolean on) { if (video == me[0] && !closed) Player.this.buffering(on); }
      public void error(String m) { if (video != me[0] || closed) return; android.util.Log.w("DiziTV", "Player-Fehler " + m); lastError = m; tr.at("Fehler: " + m.replace('\n', ' ')); again(m); }
      public void ended() { if (video != me[0] || closed || test || intro.zuKurz()) return; if (!s.video() && lastDur > 0 && lastPos < lastDur - 180000) { again("Verbindung unterbrochen"); return; } act.store.setPos(s, ep(), 0, Math.max(1, lastDur), true); if (idx + 1 < s.eps.size()) { prepared = false; start(idx + 1, 0); } else if (vor != null && vor.offen) vor.ende = true; else act.fertig(); }
    }; }
  void attach(Bild[] me, final Bild v) {
    me[0] = v; video = v; addView(v, 0, new LayoutParams(-1, -1)); if (form() != 0) format(); h.postDelayed(new Runnable() { public void run() { if (video == v && !prepared && !closed) again("Keine Antwort vom Videoserver"); } }, 30000);
    // Kommen gar keine Daten, nicht weiter warten. Solange Daten fliessen, darf es dauern.
    if (v instanceof Vid && (s.web() || s.video())) h.postDelayed(new Runnable() { public void run() { if (video != v || prepared || closed) return; if (((Vid) v).silent() > 6000) { tr.at("Server schickt der App seit 6 s keine Daten"); lastError = "Der Server schickt der App keine Daten."; again(lastError); return; } h.postDelayed(this, 500); } }, 3000);
  }
  String stepText = ""; long stepAt;
  final Runnable stepTick = new Runnable() { public void run() { if (load.getVisibility() != VISIBLE || spin.getVisibility() != VISIBLE) return; loadSub.setText((startAt > 0 ? "Weiter ab " + Ui.time(startAt) + "  \u00b7  " : "") + stepText + " \u2026 " + (SystemClock.elapsedRealtime() - stepAt) / 1000 + " s"); h.postDelayed(this, 1000); } };
  void step2(String t) { stepText = t; h.removeCallbacks(stepTick); stepTick.run(); }
  void buffering(boolean on) { if (load.getVisibility() == VISIBLE) return; clock.setText(on ? "Puffert \u2026" : now()); if (on) top.setVisibility(VISIBLE); else if (over.getVisibility() != VISIBLE) top.setVisibility(GONE); }
  /** Abgelaufene Adresse oder Netzfehler: Video neu suchen und an derselben Stelle weiter. */
  void again(String why) { if (test) { testFail(why); return; } if (s.pick.length() > 0 && (rescan != null || video instanceof WebVid || retries > 0)) { retest(why); return; } save(false); if (lastPos > 0) startAt = Math.max(startAt, lastPos);
    // Seite ist noch geladen: Decoder freigeben oder die naechste Quelle nehmen, ohne neu zu laden
    if (video instanceof WebVid) { Scanner sc = ((WebVid) video).sc; Probe.Src x = sc.pick(); if (x != null && picAt == 0) { x.failed = true; Ep e = ep(); keep(sc, x, e); stopVideo(); step2("Direkte Quelle wird versucht"); play(e.src, Scanner.headers(e), e.kind); return; } s.wayAt = 0; }
    if (rescan != null && video instanceof Vid) { final Ep e = ep(); if (why.contains("DECODER_INIT") && !freed) { freed = true; rescan.stop(); rescan = null; stopVideo(); play(e.src, Scanner.headers(e), e.kind); return; } if (rescan.next(e.src)) { stopVideo(); step2("Anderer Weg wird versucht"); deadline = SystemClock.elapsedRealtime() + 20000; return; } } act.store.dropStream(ep()); if (s.web()) { ep().src = ""; act.store.save(); } if (lastPos > 0) startAt = lastPos; if (++retries <= 1) find(); else { stopVideo(); problem(s.video() ? "Video kann nicht abgespielt werden" : "Folge kann nicht abgespielt werden", why); } }
  private boolean uebersicht() { return vor != null && vor.k.list.size() >= 5; }
  void problem(String m, String d) { if (!uebersicht()) { problem2(m, d); return; } load.setVisibility(VISIBLE); spin.setVisibility(GONE); loadText.setText(m); loadSub.setText(""); Ui.panel(act, m, d, new String[]{"Nochmal versuchen", "Videos dieser Seite zeigen (" + vor.k.list.size() + ")", "Seite neu scannen", "Zur\u00fcck"}, i -> { if (closed) return; if (i == 0) { retries = 0; find(); } else if (i == 1) act.unterKatalog(ep().page, true); else if (i == 2) act.scanner(ep().page, act.blockAds(), false); else act.back(); }).setOnCancelListener(x -> { if (!closed) act.back(); }); }
  private void problem2(String m, String d) { load.setVisibility(VISIBLE); spin.setVisibility(GONE); loadText.setText(m); loadSub.setText(""); Ui.panel(act, m, d, new String[]{"Nochmal versuchen", s.video() ? "Seite neu scannen" : s.web() ? "Quelle \u00e4ndern" : "Seite anzeigen und dort auf Play tippen", "Zur\u00fcck"}, new Ui.Pick() { public void on(int i) { if (closed) return; if (i == 1 && s.video()) act.scanner(ep().page, act.blockAds(), false); else if (i == 1 && s.web()) act.episodePage(s, ep(), ""); else if (i < 2) { retries = 0; open = i == 1; find(); open = false; } else act.back(); } }).setOnCancelListener(new android.content.DialogInterface.OnCancelListener() { public void onCancel(android.content.DialogInterface d2) { if (!closed) act.back(); } }); }
  void seek(int ms) { lastPos = ms; video.seekTo(ms); }
  void resume() { paused = false; video.start(); overlay(true); }
  void toggle() { if (!prepared) return; if (video.isPlaying()) { video.pause(); paused = true; save(false); overlay(true); } else resume(); }
  void go(int i) { if (i < 0 || i >= s.eps.size()) return; save(false); start(i, act.store.startPos(s.eps.get(i))); }
  void save(boolean end) { if (test) return; if (video != null && prepared && load.getVisibility() != VISIBLE) { int p = video.getCurrentPosition(); if (video.isLive()) { act.store.touch(s, ep()); return; } if (p > 0) { lastPos = p; act.store.setPos(s, ep(), p, video.getDuration(), end); } } }
  String now() { return new SimpleDateFormat("EE, d. MMM  HH:mm", Locale.GERMANY).format(new Date()); }
  String label(int p) { return video != null && video.isLive() ? "LIVE" : Ui.time(p) + " / " + Ui.time(video == null ? 0 : video.getDuration()); }
  void refresh() { if (video == null || !prepared) return; int d = video.getDuration(), p = wanted >= 0 ? wanted : video.getCurrentPosition(); bar.setProgress(d > 0 ? (int) ((long) p * 1000 / d) : 0); time.setText(label(p)); bPlay.setText(video.isPlaying() ? "Pause" : "Abspielen"); }
  void overlay(boolean on) { if (vor != null && vor.offen) return; over.setVisibility(on ? VISIBLE : GONE); top.setVisibility(on ? VISIBLE : GONE); h.removeCallbacks(tick); if (on) { clock.setText(now()); h.post(tick); poke(); intro.zeigen(8000); } else requestFocus(); }
  void poke() { h.removeCallbacks(hide); if (test) return; h.postDelayed(hide, 5000); }
  void step(int dir, int rep) { if (!prepared || video.getDuration() <= 0 || !video.canSeek()) return; int st = rep < 3 ? 10000 : rep < 10 ? 30000 : rep < 25 ? 60000 : 300000, from = wanted >= 0 ? wanted : video.getCurrentPosition(); wanted = Math.max(0, Math.min(from + dir * st, video.getDuration() - 5000)); if (over.getVisibility() != VISIBLE) overlay(true); refresh(); h.removeCallbacks(commit); h.postDelayed(commit, 700); poke(); }
  boolean inButtons() { return buttons.hasFocus(); }
  boolean key(KeyEvent e) {
    if (test) return false; // hier zaehlen nur die drei Knoepfe
    int k = e.getKeyCode(); boolean dn = e.getAction() == KeyEvent.ACTION_DOWN, first = dn && e.getRepeatCount() == 0; if (k == KeyEvent.KEYCODE_BACK || !prepared) return k == KeyEvent.KEYCODE_DPAD_CENTER; poke(); if (vor != null && vor.offen && k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_CENTER || vor != null && vor.offen && k == KeyEvent.KEYCODE_ENTER) return vor.key(k, dn);
    switch (k) {
      case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: if (first) toggle(); return true;
      case KeyEvent.KEYCODE_MEDIA_PLAY: if (first && !video.isPlaying()) toggle(); return true;
      case KeyEvent.KEYCODE_MEDIA_PAUSE: if (first && video.isPlaying()) toggle(); return true;
      case KeyEvent.KEYCODE_MEDIA_NEXT: if (first) go(idx + 1); return true;
      case KeyEvent.KEYCODE_MEDIA_PREVIOUS: if (first) go(idx - 1); return true;
      case KeyEvent.KEYCODE_MEDIA_REWIND: if (dn) step(-1, e.getRepeatCount()); return true;
      case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD: if (dn) step(1, e.getRepeatCount()); return true;
      case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_RIGHT: if (inButtons()) return false; if (dn) step(k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1, e.getRepeatCount()); return true;
      case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: if (inButtons()) return false; if (first) { if (wanted >= 0) { h.removeCallbacks(commit); commit.run(); } else if (!intro.weiter()) toggle(); } return true;
      case KeyEvent.KEYCODE_DPAD_DOWN: if (first && vor != null && vor.da()) { if (inButtons()) vor.auf(); else { overlay(true); knopf(); } } else if (first) { if (over.getVisibility() != VISIBLE) overlay(true); else buttons.getChildAt(0).requestFocus(); } return true;
      case KeyEvent.KEYCODE_DPAD_UP: if (first) { if (over.getVisibility() != VISIBLE) overlay(true); else requestFocus(); } return true;
    } return false;
  }
  /** true = nur die Einblendung geschlossen */
  boolean back() { if (test) return false; if (vor != null && vor.offen) { vor.zu(false); return true; } if (prepared && over.getVisibility() == VISIBLE && video.isPlaying()) { overlay(false); return true; } return false; }
  void stopVideo() { intro.stop(); if (taps != null) taps.stop(); prepared = false; wanted = -1; h.removeCallbacks(commit); if (video != null) { Bild v = video; video = null; try { v.stopPlayback(); } catch (Exception e) { } removeView(v); } }
  void close() { save(false); closed = true; h.removeCallbacksAndMessages(null); if (picAt == 0 && tr.name.length() > 0) tr.at("Abgebrochen"); tr.save(act); if (vor != null) vor.stop(); if (web != null) { web.close(); web = null; } if (rescan != null) { rescan.stop(); rescan = null; } stopVideo(); }
}
