package com.kerim.dizitv;
import android.app.*; import android.content.*; import android.graphics.drawable.*; import android.os.*; import android.text.InputType; import android.view.*; import android.view.inputmethod.EditorInfo; import android.widget.*;
import java.io.*; import java.util.*; import org.json.*;

public class MainActivity extends Activity {
  static final int HOME = 0, DETAIL = 1, ADD = 2, SCAN = 3, PLAY = 4, SCANNER = 5, KATALOG = 6;
  Store store; FrameLayout root, ui; Host webHost; int screen = HOME, season, gridPos; Series cur; Player player; Web scan; boolean polling, visible, fromHistory; TextView status; String focusId; Updater.Rel update;
  final Handler h = new Handler(Looper.getMainLooper());

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b); touch = getPackageManager().hasSystemFeature("android.hardware.touchscreen"); Ui.D = getResources().getDisplayMetrics().density; Net.dir = new File(getCacheDir(), "img"); Net.dir.mkdirs(); store = new Store(this); bilder = new Bilder(this); Trace.on = store.prefs().getBoolean("debug", false); if (blockAds()) Lists.start(this); Web.quiet(this, false); crashLog();
    root = new FrameLayout(this); root.setBackgroundColor(Ui.BG); webHost = new Host(this); ui = new FrameLayout(this); ui.setBackgroundColor(Ui.BG); ui.setClickable(true); root.addView(ui, -1, -1); root.addView(webHost, -1, -1); setContentView(root); immersive();
    if (leer()) add(); else home(); handle(getIntent());
    Updater.check(new Updater.Cb() { public void result(Updater.Rel r, String e) { if (r != null && visible && screen == HOME) offer(r); else update = r; } });
  }
  Bilder bilder;
  boolean touch;
  /** Sprungweite beim Doppeltippen in Sekunden. */
  int jump() { return store.prefs().getInt("jump", 10); }
  void settings() {
    List<String> l = new ArrayList<String>(); final List<Runnable> r = new ArrayList<Runnable>(); final SharedPreferences p = store.prefs();
    if (touch) { l.add("Doppeltippen springt: " + jump() + " Sekunden"); r.add(this::jumps); }
    l.add("Werbeblocker: " + (blockAds() ? "An" : "Aus")); r.add(() -> { p.edit().putBoolean("ads", !blockAds()).apply(); if (blockAds()) Lists.start(this); settings(); });
    l.add("Debug-Modus: " + (Trace.on ? "An" : "Aus")); r.add(() -> { Trace.on = !Trace.on; p.edit().putBoolean("debug", Trace.on).apply(); settings(); });
    l.add("Letzte Messungen ansehen"); r.add(() -> { String t = Trace.read(this); Ui.wide(this, "Letzte Messungen", t.length() == 0 ? "Noch keine Messung. Debug-Modus einschalten und eine Folge starten." : t, () -> { Trace.file(this).delete(); toast("Messungen gel\u00f6scht"); }); });
    Ui.panel(this, "Einstellungen", null, l.toArray(new String[0]), i -> r.get(i).run());
  }
  void jumps() { final int[] v = {5, 10, 15, 20, 30}; String[] t = new String[v.length]; for (int i = 0; i < v.length; i++) t[i] = v[i] + " Sekunden" + (v[i] == 10 ? " (Standard)" : "") + (v[i] == jump() ? "   \u2713" : ""); Ui.panel(this, "Doppeltippen springt", null, t, i -> { store.prefs().edit().putInt("jump", v[i]).apply(); settings(); }); }
  void immersive() { getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION); }
  @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) immersive(); }
  void crashLog() {
    final Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
    Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() { public void uncaughtException(Thread t, Throwable e) { StringWriter w = new StringWriter(); e.printStackTrace(new PrintWriter(w)); String x = w.toString(); store.prefs().edit().putString("crash", x.length() > 1500 ? x.substring(0, 1500) : x).commit(); if (old != null) old.uncaughtException(t, e); } });
    final String c = store.prefs().getString("crash", null); if (c != null) { store.prefs().edit().remove("crash").apply(); h.postDelayed(new Runnable() { public void run() { if (!isFinishing()) Ui.panel(MainActivity.this, "Die App war abgest\u00fcrzt", "Bitte dieses Bild fotografieren (Version " + Updater.NAME + ")\n\n" + c, new String[]{"OK"}, new Ui.Pick() { public void on(int i) { } }); } }, 800); }
  }
  void show(View v, int s) { screen = s; ui.removeAllViews(); ui.addView(v, -1, -1); }
  void focus(final View v) { if (v != null) v.post(new Runnable() { public void run() { v.requestFocus(); } }); }
  TextView head(String t) { TextView v = Ui.tv(this, t, 17, Ui.TXT, true, 1); v.setPadding(Ui.dp(6), Ui.dp(14), 0, Ui.dp(6)); return v; }
  void toast(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

  // ---------------- Startseite ----------------
  // ---------------- Videokatalog ----------------
  Katalog kat; TextView katKnopf;
  /** Videos, aus denen ein Vorschlag gewaehlt wurde: Zurueck fuehrt der Reihe nach dorthin. */
  final ArrayDeque<Series> davor = new ArrayDeque<Series>();
  void empfohlen(Series s) { if (player != null) { player.save(false); davor.push(player.s); while (davor.size() > 30) davor.removeLast(); } launch(s, 0, store.startPos(s.eps.get(0))); }
  /** Video zu Ende: zur Uebersicht, nicht in ein frueheres Video. */
  void fertig() { davor.clear(); back(); }
  /** Kataloge, aus denen eine Uebersichtskachel geoeffnet wurde. */
  private final ArrayDeque<Katalog> katDavor = new ArrayDeque<Katalog>();
  void unterKatalog(String url, boolean neu) { davor.clear(); cancelPre(); closePlayer(); stopScanner(); scanner = null; cur = null; if (kat != null) { kat.stop(); if (neu) katDavor.push(kat); } kat = new Katalog(this, url); kat.unter = true; kat.start(); }
  void katalog(String url) { katDavor.clear(); davor.clear(); lastUrl = url; cancelPre(); cancelScan(); closePlayer(); stopScanner(); scanner = null; cur = null; if (kat != null) kat.stop(); kat = new Katalog(this, url); kat.start(); }
  /** Aus einem Video oder einer Serie zurueck: in den Katalog, wenn man von dort kam, sonst wie bisher. */
  void heim() { davor.clear(); if (kat != null) { stopScanner(); scanner = null; cur = null; kat.zeigen(); } else home(); }
  /** Noch nichts da, was die Startseite zeigen koennte. */
  boolean leer() { if (!Katalog.alle(store.prefs()).isEmpty()) return false; for (Series x : store.all) if (!x.kachel) return false; return true; }
  void home() {
    davor.clear();
    katDavor.clear(); if (kat != null) { kat.stop(); kat = null; }
    cancelPre(); stopScanner(); scanner = null; cur = null; ScrollView sv = new ScrollView(this); sv.setFocusable(false); sv.setVerticalScrollBarEnabled(false); LinearLayout b = Ui.box(this, true); b.setPadding(Ui.dp(42), Ui.dp(20), 0, Ui.dp(24)); sv.addView(b);
    LinearLayout t = Ui.box(this, false); t.setGravity(Gravity.CENTER_VERTICAL); t.addView(Ui.tv(this, "Dizi TV", 26, Ui.TXT, true, 1), Ui.lp(0, -2, 1, 6, 0, 0, 0)); t.addView(Ui.button(this, "Einstellungen", v -> settings()), Ui.lp(-2, -2, 0, 0, 0, 10, 0)); t.addView(Ui.button(this, "Version " + Updater.NAME + "  \u00b7  Update suchen", new View.OnClickListener() { public void onClick(View v) { searchUpdate(); } }), Ui.lp(-2, -2, 0, 0, 0, 42, 0)); b.addView(t);
    View first = null, wish = null; List<Series> hist = new ArrayList<Series>(); for (Series x : store.history()) if (!x.kachel) hist.add(x); /* Katalogvideos stehen nur im Katalog */ List<Series> vids = new ArrayList<Series>(); for (Series x : store.all) if (x.video() && !x.kachel) vids.add(x);
    if (!hist.isEmpty()) { b.addView(head("Verlauf")); LinearLayout r = row(b);
      for (final Series s : hist) { int i = Math.max(0, store.resume(s)); Ep e = s.eps.get(i); Ui.Card c = tile(r, s, e.img.length() > 0 ? e.img : s.img, (s.video() ? host(e.page) : "S" + e.season + " F" + e.num) + (store.startPos(e) > 0 ? "  \u00b7  " + Ui.time(store.pos(e)) : ""), true); progress(c, e, true); if (first == null) first = c.root; if (fromHistory && s.id.equals(focusId)) wish = c.root; } }
    b.addView(head("Serien")); LinearLayout r = row(b);
    for (final Series s : store.all) if (!s.video()) { Ui.Card c = tile(r, s, s.img, s.eps.size() + " Folgen  \u00b7  " + s.seasons().size() + (s.seasons().size() == 1 ? " Staffel" : " Staffeln"), false); if (first == null) first = c.root; if (!fromHistory && s.id.equals(focusId)) wish = c.root; }
    Ui.Card p = Ui.card(this, Ui.dp(212), Ui.dp(119), false); p.bar.setVisibility(View.GONE); p.check.setVisibility(View.GONE); p.title.setText("Seite hinzuf\u00fcgen"); p.sub.setText("Serie oder beliebige Webseite"); TextView plus = Ui.tv(this, "+", 44, Ui.MUT, false, 1); plus.setGravity(Gravity.CENTER); ((FrameLayout) p.root.getChildAt(0)).addView(plus, -1, -1); click(p.root, new Runnable() { public void run() { add(); } }, null); r.addView(p.root, Ui.lp(-2, -2, 0, 0, 0, 8, 0)); if (first == null) first = p.root;
    if (!vids.isEmpty()) { b.addView(head("Videos")); LinearLayout q = row(b); for (final Series s : vids) { Ep e = s.eps.get(0); Ui.Card c = tile(q, s, s.img, host(e.page) + (e.dur.length() > 0 ? "  \u00b7  " + e.dur : ""), false); progress(c, e, false); if (!fromHistory && s.id.equals(focusId)) wish = c.root; } }
    List<JSONObject> ks = Katalog.alle(store.prefs()); if (!ks.isEmpty()) { b.addView(head("Kataloge")); LinearLayout q = row(b); for (final JSONObject o : ks) { final String u = o.optString("u"), n = o.optString("n"); Ui.Card c = Ui.card(this, Ui.dp(212), Ui.dp(119), false); Net.image(c.img, o.optString("i")); c.title.setText(n); c.sub.setText(host(u)); c.bar.setVisibility(View.GONE); c.check.setVisibility(View.GONE); click(c.root, () -> katalog(u), () -> Ui.panel(this, n, host(u), new String[]{"\u00d6ffnen", "Katalog l\u00f6schen"}, i -> { if (i == 0) katalog(u); else { Katalog.loeschen(store.prefs(), u); home(); } })); q.addView(c.root, Ui.lp(-2, -2, 0, 0, 0, 8, 0)); } }
    show(sv, HOME); h.removeCallbacks(poller); h.postDelayed(poller, 1500); focus(wish != null ? wish : first); if (update != null) { Updater.Rel u = update; update = null; offer(u); }
  }
  LinearLayout row(LinearLayout b) { HorizontalScrollView s = new HorizontalScrollView(this); s.setHorizontalScrollBarEnabled(false); s.setFocusable(false); LinearLayout r = Ui.box(this, false); r.setPadding(0, 0, Ui.dp(42), 0); s.addView(r); b.addView(s, -1, -2); return r; }
  void click(View v, final Runnable r, final Runnable lng) { v.setFocusable(true); v.setClickable(true); Player.setDefaultHighlight(v); v.setOnClickListener(new View.OnClickListener() { public void onClick(View x) { r.run(); } }); if (lng != null) v.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View x) { lng.run(); return true; } }); }
  Ui.Card tile(LinearLayout r, final Series s, String img, String sub, final boolean hist) { Ui.Card c = Ui.card(this, Ui.dp(212), Ui.dp(119), false); if (s.video()) Net.image(c.img, img); else bilder.zeige(c.img, s, hist ? s.eps.get(Math.max(0, store.resume(s))) : null, !hist); c.title.setText(s.name); c.sub.setText(sub); c.bar.setVisibility(View.GONE); c.check.setVisibility(View.GONE);
    click(c.root, new Runnable() { public void run() { focusId = s.id; fromHistory = hist; season = 0; if (s.video()) menu(s); else detail(s); } }, new Runnable() { public void run() { focusId = s.id; fromHistory = hist; menu(s); } }); r.addView(c.root, Ui.lp(-2, -2, 0, 0, 0, 8, 0)); return c; }
  void progress(Ui.Card c, Ep e, boolean onlyBar) { boolean f = store.done(e); int p = store.pos(e), d = store.dur(e); c.check.setVisibility(f && !onlyBar ? View.VISIBLE : View.GONE); c.bar.setVisibility(!f && p > 0 && d > 0 ? View.VISIBLE : View.GONE); if (d > 0) c.bar.setProgress((int) ((long) p * 1000 / d)); }
  static String host(String u) { return String.valueOf(android.net.Uri.parse(u).getHost()).replaceFirst("^www\\.", ""); }
  void menu(final Series s) { if (s.video()) { final Ep e = s.eps.get(0); final int at = store.startPos(e); Ui.panel(this, s.name, host(e.page), new String[]{at > 0 ? "Fortsetzen  \u00b7  " + Ui.time(at) : "Abspielen", "Von vorne", "Seite neu scannen", "Verlauf l\u00f6schen", "Video l\u00f6schen"}, i -> { if (i == 0) play(s, 0, at); else if (i == 1) play(s, 0, 0); else if (i == 2) scanner(e.page); else ask(s, i == 4); }); return; }
    Ui.panel(this, s.name, null, new String[]{"\u00d6ffnen", "Folgen aktualisieren", "Verlauf l\u00f6schen", "Serie l\u00f6schen"}, new Ui.Pick() { public void on(int i) { if (i == 0) { season = 0; detail(s); } else if (i == 1) refresh(s); else if (i == 2) ask(s, false); else ask(s, true); } }); }
  void ask(final Series s, final boolean all) { Ui.panel(this, all ? "Wirklich l\u00f6schen?" : "Verlauf l\u00f6schen?", all ? "\u201e" + s.name + "\u201c wird mit Adresse, Folgen und allen gemerkten Stellen gel\u00f6scht." : "Alle gemerkten Stellen von \u201e" + s.name + "\u201c werden gel\u00f6scht. Der Eintrag bleibt.", new String[]{"Abbrechen", "L\u00f6schen"}, new Ui.Pick() { public void on(int i) { if (i == 0) return; if (all) { if (!s.video()) bilder.weg(s); store.delete(s); } else store.clearHistory(s); fromHistory = false; if (all || screen == HOME || s.video()) home(); else detail(s); } }); }

  // ---------------- Serienseite ----------------
  void detail(final Series s) {
    cur = s; final int at = store.resume(s); if (season == 0 || !s.seasons().contains(season)) { season = s.eps.get(Math.max(0, at)).season; }
    FrameLayout f = new FrameLayout(this); ImageView back = new ImageView(this); back.setScaleType(ImageView.ScaleType.CENTER_CROP); bilder.zeige(back, s, null, false); f.addView(back, new FrameLayout.LayoutParams(-1, -1));
    View dark = new View(this); dark.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xB0131619, 0xF2131619, 0xFF131619})); f.addView(dark, -1, -1);
    LinearLayout b = Ui.box(this, true); b.setPadding(Ui.dp(42), Ui.dp(20), Ui.dp(24), 0); f.addView(b, -1, -1);
    b.addView(Ui.tv(this, s.name, 28, Ui.TXT, true, 1)); int n = s.seasons().size(); b.addView(Ui.tv(this, s.eps.size() + " Folgen  \u2022  " + n + (n == 1 ? " Staffel" : " Staffeln"), 14, Ui.MUT, false, 1));
    HorizontalScrollView hs = new HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false); hs.setFocusable(false); LinearLayout r = Ui.box(this, false); hs.addView(r); b.addView(hs, Ui.lp(-1, -2, 0, 0, 12, 0, 12));
    final Ep e = s.eps.get(Math.max(0, at)); String l = at < 0 ? "Abspielen" : store.startPos(e) > 0 ? "Fortsetzen" : "N\u00e4chste Folge"; if (at >= 0 && store.done(e)) l = "Nochmal ansehen";
    TextView main = Ui.button(this, "\u25b6   " + l + "  \u00b7  S" + e.season + " F" + e.num + (store.startPos(e) > 0 ? "  \u00b7  " + Ui.time(store.pos(e)) : ""), new View.OnClickListener() { public void onClick(View v) { play(s, Math.max(0, at), store.startPos(e)); } }); r.addView(main, Ui.lp(-2, -2, 0, 0, 0, 10, 0));
    if (at >= 0) r.addView(Ui.button(this, "Folge von vorne", new View.OnClickListener() { public void onClick(View v) { play(s, at, 0); } }), Ui.lp(-2, -2, 0, 0, 0, 10, 0));
    r.addView(Ui.button(this, "Folgen aktualisieren", new View.OnClickListener() { public void onClick(View v) { refresh(s); } }), Ui.lp(-2, -2, 0, 0, 0, 10, 0)); if (s.web() && s.pick.length() > 0) r.addView(Ui.button(this, "Quelle \u00e4ndern: " + Series.name(s.pick), v -> episodePage(s, e, "")), Ui.lp(-2, -2, 0, 0, 0, 10, 0)); if (s.web()) r.addView(Ui.button(this, "Videos der Seite", v -> scanner(s.page, blockAds(), false)), Ui.lp(-2, -2, 0, 0, 0, 10, 0));
    if (at >= 0) r.addView(Ui.button(this, "Verlauf l\u00f6schen", new View.OnClickListener() { public void onClick(View v) { ask(s, false); } }), Ui.lp(-2, -2, 0, 0, 0, 10, 0));
    r.addView(Ui.button(this, "Serie l\u00f6schen", new View.OnClickListener() { public void onClick(View v) { ask(s, true); } }));
    LinearLayout low = Ui.box(this, false); b.addView(low, new LinearLayout.LayoutParams(-1, 0, 1)); ScrollView ss = new ScrollView(this); ss.setFocusable(false); ss.setVerticalScrollBarEnabled(false); final LinearLayout tabs = Ui.box(this, true); ss.addView(tabs); low.addView(ss, Ui.lp(Ui.dp(130), -1, 0, 0, 0, 14, 0));
    final GridView g = new GridView(this); g.setSelector(new ColorDrawable(0)); g.setVerticalScrollBarEnabled(false); g.setClipToPadding(false); g.setPadding(0, 0, 0, Ui.dp(24)); g.setVerticalSpacing(Ui.dp(4)); g.setHorizontalSpacing(Ui.dp(6)); Player.setDefaultHighlight(g); g.setId(View.generateViewId()); for (int i = 0; i < r.getChildCount(); i++) r.getChildAt(i).setNextFocusDownId(g.getId()); low.addView(g, new LinearLayout.LayoutParams(0, -1, 1));
    int avail = Math.max(root.getWidth(), getResources().getDisplayMetrics().widthPixels) - Ui.dp(42 + 24 + 144); final int cols = Math.max(2, avail / Ui.dp(196)), cw = (avail - (cols - 1) * Ui.dp(6)) / cols; g.setNumColumns(cols); g.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
    final List<Ep> list = new ArrayList<Ep>(); final BaseAdapter ad = new BaseAdapter() {
      public int getCount() { return list.size(); } public Object getItem(int i) { return list.get(i); } public long getItemId(int i) { return i; }
      public View getView(int i, View v, ViewGroup p) { Ui.Card c = v == null ? Ui.card(MainActivity.this, -1, (cw - Ui.dp(12)) * 9 / 16, true) : (Ui.Card) v.getTag(); Ep x = list.get(i); bilder.zeige(c.img, s, x, false); c.title.setText("Folge " + x.num); int ps = store.startPos(x), d = store.dur(x); c.sub.setText(ps > 0 ? "noch " + Ui.time(Math.max(0, d - ps)) : s.web() ? x.title : x.dur); progress(c, x, false); return c.root; } };
    g.setAdapter(ad);
    final Runnable fill = new Runnable() { public void run() { list.clear(); for (Ep x : s.eps) if (x.season == season) list.add(x); ad.notifyDataSetChanged(); int k = at >= 0 ? list.indexOf(e) : 0; g.setSelection(Math.max(0, k)); for (int i = 0; i < tabs.getChildCount(); i++) tabs.getChildAt(i).setSelected((Integer) tabs.getChildAt(i).getTag() == season); } };
    for (final int k : s.seasons()) { final TextView t = Ui.button(this, "Staffel " + k, null); t.setTag((Integer) k); t.setBackground(Ui.bg(0, Ui.NAV, 6)); t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (season != k) { season = k; fill.run(); } g.requestFocus(); } }); t.setOnFocusChangeListener(new View.OnFocusChangeListener() { public void onFocusChange(View v, boolean on) { if (on && season != k) { season = k; fill.run(); } } }); tabs.addView(t, Ui.lp(-1, -2, 0, 0, 0, 0, 4)); }
    // Links am Rand der Folgen: zur gewaehlten Staffel, nicht zu einer anderen
    g.setOnKeyListener(new View.OnKeyListener() { public boolean onKey(View v, int k, KeyEvent ev) { if (k == KeyEvent.KEYCODE_DPAD_LEFT && ev.getAction() == KeyEvent.ACTION_DOWN && g.getSelectedItemPosition() % cols == 0) { for (int i = 0; i < tabs.getChildCount(); i++) if (tabs.getChildAt(i).isSelected()) tabs.getChildAt(i).requestFocus(); return true; } return false; } });
    g.setOnFocusChangeListener(new View.OnFocusChangeListener() { public void onFocusChange(View v, boolean on) { g.invalidateViews(); } });
    g.setOnItemClickListener(new AdapterView.OnItemClickListener() { public void onItemClick(AdapterView<?> p, View v, int i, long id) { Ep x = list.get(i); play(s, s.eps.indexOf(x), store.startPos(x)); } });
    g.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() { public boolean onItemLongClick(AdapterView<?> p, View v, int i, long id) { final Ep x = list.get(i); final boolean seen = store.done(x); Ui.panel(MainActivity.this, "Staffel " + x.season + "  \u00b7  Folge " + x.num, null, new String[]{"Von vorne abspielen", seen ? "Als nicht gesehen markieren" : "Als gesehen markieren"}, new Ui.Pick() { public void on(int w) { if (w == 0) play(s, s.eps.indexOf(x), 0); else { store.mark(x, !seen); ad.notifyDataSetChanged(); } } }); return true; } });
    fill.run(); show(f, DETAIL); focus(main); prepare(e);
  }
  // ---------------- Vorbereiten: Video der naechsten Folge schon auf der Serienseite suchen ----------------
  interface Ok { void on(boolean ok); }
  Web pre; Ep preEp; String freshUrl = ""; long freshAt; int preRun;
  boolean fresh(Ep e) { return e.url.equals(freshUrl) && SystemClock.elapsedRealtime() - freshAt < 180000; }
  void setFresh(Ep e) { freshUrl = e.url; freshAt = SystemClock.elapsedRealtime(); }
  /** Gemerkte Adresse kurz pruefen (hoechstens 4 s), ohne die Seite zu laden. */
  void verify(final Ep e, final String[] c, final Ok cb) {
    final boolean[] done = {false}; final Map<String,String> hd = Web.headers(c[0], c[1]); h.postDelayed(new Runnable() { public void run() { if (!done[0]) { done[0] = true; cb.on(false); } } }, 4000);
    Net.CHECK.execute(new Runnable() { public void run() { final boolean ok; if (Hls.kind(c[0]) == 1) { Hls r = Hls.check(c[0], hd); ok = r.ok && !r.live && Web.fits(r.seconds, e.secs()); } else ok = Web.fits(Web.length(c[0], hd), e.secs()); h.post(new Runnable() { public void run() { if (!done[0]) { done[0] = true; if (ok) setFresh(e); cb.on(ok); } } }); } });
  }
  void prepare(final Ep e) {
    cancelPre(); final int my = ++preRun; if (e.page.length() > 0) return; // andere Webseiten: Video erst suchen, wenn die Folge gewaehlt ist
    h.postDelayed(new Runnable() { public void run() { if (my != preRun || screen != DETAIL || !visible || fresh(e)) return; String[] c = store.stream(e); if (c == null) { preSearch(e); return; } verify(e, c, new Ok() { public void on(boolean ok) { if (!ok) { store.dropStream(e); if (my == preRun && screen == DETAIL && visible) preSearch(e); } } }); } }, 700);
  }
  void preSearch(final Ep e) { final Web w = new Web(this, webHost); pre = w; preEp = e; w.resolve(e, new Web.PlayCb() { public void step(String t) { } public void ready(String u, Map<String,String> hd) { if (pre == w) pre = null; store.putStream(e, u, hd.get("User-Agent")); setFresh(e); android.util.Log.i("DiziTV", "vorbereitet: Folge " + e.num); } public void error(String m, String d) { if (pre == w) pre = null; } }); }
  Web takePre(Ep e) { Web w = pre; if (w == null || preEp != e) { cancelPre(); return null; } pre = null; return w; }
  void cancelPre() { bilder.halt(); preRun++; if (pre != null) { Web w = pre; pre = null; w.close(); } }
  /** Serie von einer Webseite: beim ersten Mal kommt die Testseite, danach startet jede Folge mit der gewaehlten Quelle. */
  void play(Series s, int i, int ms) { if (s.web() && s.pick.length() == 0) { Ep e = s.eps.get(i); episodePage(s, e, "Welche Quelle soll diese Serie benutzen? Mit OK zur Probe abspielen."); testFrom = ms; return; } launch(s, i, ms); }
  void launch(Series s, int i, int ms) { bilder.halt(); cur = s; if (preEp != s.eps.get(i)) cancelPre(); preRun++; closePlayer(); if (touch) setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR); player = new Player(this, s, i, ms); show(player, PLAY); focus(player); }
  void closePlayer() { if (player != null) { player.close(); player = null; if (touch) setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE); } }

  // ---------------- Serie hinzufuegen ----------------
  void add() {
    ScrollView sv = new ScrollView(this); sv.setFillViewport(true); sv.setFocusable(false); LinearLayout b = Ui.box(this, false); b.setPadding(Ui.dp(42), Ui.dp(26), Ui.dp(42), Ui.dp(26)); sv.addView(b);
    LinearLayout l = card(), r = card(); b.addView(l, Ui.lp(0, -1, 1, 0, 0, 20, 0)); b.addView(r, Ui.lp(0, -1, 1, 0, 0, 0, 0));
    l.addView(Ui.tv(this, "Seite hinzuf\u00fcgen", 24, Ui.TXT, true, 1)); TextView t = Ui.tv(this, "Adresse einer beliebigen Webseite eingeben. Bei Kanal-D-Serien liest die App alle Folgen ein, auf anderen Seiten sucht sie Folgenlisten und Videos.", 14, Ui.MUT, false, 0); t.setPadding(0, Ui.dp(6), 0, Ui.dp(14)); l.addView(t);
    final EditText in = new EditText(this); in.setHint("https://\u2026"); in.setTextColor(Ui.TXT); in.setHintTextColor(Ui.MUT); in.setTextSize(16); in.setSingleLine(true); in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI); in.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI); StateListDrawable bg = new StateListDrawable(); GradientDrawable on = Ui.round(Ui.PANEL2, 6); on.setStroke(Ui.dp(2), Ui.FOCUS); bg.addState(new int[]{Ui.F}, on); bg.addState(new int[]{}, Ui.round(Ui.PANEL2, 6)); in.setBackground(bg); in.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12)); l.addView(in, -1, -2);
    final Runnable go = new Runnable() { public void run() { submit(in.getText().toString()); } }; in.setOnEditorActionListener(new TextView.OnEditorActionListener() { public boolean onEditorAction(TextView v, int a, KeyEvent e) { if (a == EditorInfo.IME_ACTION_DONE || e != null && e.getAction() == KeyEvent.ACTION_DOWN && e.getKeyCode() == KeyEvent.KEYCODE_ENTER) { go.run(); return true; } return false; } });
    TextView ok = Ui.button(this, "Suchen", new View.OnClickListener() { public void onClick(View v) { go.run(); } }); ok.setGravity(Gravity.CENTER); l.addView(ok, Ui.lp(-1, -2, 0, 0, 12, 0, 8)); TextView raw = Ui.button(this, "Nur nach Videos scannen", v -> { String u = Probe.link(in.getText().toString()); if (u == null) status.setText(NOLINK); else { hideKeyboard(); scanner(u, blockAds(), false); } }); raw.setGravity(Gravity.CENTER); l.addView(raw, Ui.lp(-1, -2, 0, 0, 0, 0, 8)); katKnopf = Ui.button(this, "Als Videokatalog \u00f6ffnen", v -> { String u = Probe.link(in.getText().toString()); if (u == null) status.setText(NOLINK); else { hideKeyboard(); katalog(u); } }); katKnopf.setGravity(Gravity.CENTER); l.addView(katKnopf, Ui.lp(-1, -2, 0, 0, 0, 0, 8)); if (lastUrl.length() > 0) in.setText(lastUrl); status = Ui.tv(this, "", 14, 0xFFF0A03C, false, 0); l.addView(status);
    r.addView(Ui.tv(this, "Mit dem Handy senden", 18, Ui.TXT, true, 1)); TextView x = Ui.tv(this, "1. QR-Code scannen\n2. Adresse unten in das Nachrichtenfeld einf\u00fcgen und senden", 14, Ui.MUT, false, 0); x.setPadding(0, Ui.dp(6), 0, Ui.dp(12)); r.addView(x);
    String u = "https://ntfy.sh/" + store.topic(); ImageView q = new ImageView(this); q.setImageBitmap(Ui.qr(u, 480)); r.addView(q, Ui.dp(170), Ui.dp(170)); TextView uu = Ui.tv(this, u + "\nWarte auf Adresse \u2026", 13, Ui.MUT, false, 0); uu.setPadding(0, Ui.dp(8), 0, 0); r.addView(uu);
    show(sv, ADD); focus(ok); poll();
  }
  LinearLayout card() { LinearLayout l = Ui.box(this, true); l.setBackground(Ui.round(Ui.PANEL, 14)); l.setPadding(Ui.dp(22), Ui.dp(20), Ui.dp(22), Ui.dp(20)); return l; }
  static final String NOLINK = "Das ist keine Webadresse. Beispiel: https://www.beispiel.de/video";
  // ---------------- Universeller Scanner: jede HTTP(S)-Adresse ----------------
  Scanner scanner; ScanView scanView; String lastUrl = "";
  boolean blockAds() { return store.prefs().getBoolean("ads", true); }
  void toggleAds(Scanner sc) { boolean on = !sc.block; store.prefs().edit().putBoolean("ads", on).apply(); toast(on ? "Werbeblocker ist an" : "Werbeblocker ist aus"); again(sc, on); }
  void askOpen(String u, Runnable yes) { Ui.panel(this, "Andere Webseite \u00f6ffnen?", "Die Seite m\u00f6chte zu " + host(u) + " wechseln. Oft ist das Werbung.\n\n" + (u.length() > 200 ? u.substring(0, 200) + "\u2026" : u), new String[]{"Hier bleiben", "\u00d6ffnen"}, i -> { if (i == 1) yes.run(); }); }
  void scanner(String url) { scanner(url, blockAds(), true); }
  void scanner(String url, boolean block, boolean auto) { scanner(url, block, auto, null, null); }
  /** Denselben Scan noch einmal, auch fuer eine einzelne Folge. */
  void again(Scanner sc, boolean block) { scanner(sc.page, block, sc.eps != null && sc.eps.auto, sc.forS, sc.forE); }
  /** Folgen einer Webseitenserie neu einlesen; Kanal D behaelt seinen eigenen Weg. */
  void refresh(Series s) { bilder.neu(s); if (!s.web()) { scan(s.id); return; } scanner(s.page); if (scanner != null && scanner.eps != null) scanner.eps.force = true; }
  /** Quellen und Seite einer einzelnen Folge zeigen. */
  void episodePage(Series s, Ep e, String note) { testFrom = store.startPos(e); int f = testFrom; scanner(e.page, blockAds(), false, s, e); testFrom = f; scanner.note = note; if (scanView != null) scanView.update(); }
  void scanner(String url, boolean block, boolean auto, Series fs, Ep fe) { davor.clear(); cancelPre(); cancelScan(); closePlayer(); stopScanner(); cur = null; final Scanner[] me = new Scanner[1]; me[0] = scanner = new Scanner(this, webHost, url, block, () -> { if (scanner == me[0] && screen == SCANNER && scanView != null) scanView.update(); }); scanner.ask = this::askOpen; scanner.forS = fs; scanner.forE = fe; scanner.eps = new Folgen(scanner, auto, fe, () -> { if (scanner == me[0] && screen == SCANNER && scanView != null) scanView.update(); }, x -> { if (scanner == me[0] && screen == SCANNER) episodes(x); }); final Scanner sc = me[0]; sc.tr = Trace.start(url); sc.testing = true; showScanner(); scanner.start(); }
  void showScanner() { scanView = new ScanView(this, scanner); show(scanView, SCANNER); focus(scanView.good != null ? scanView.good : scanner.closed && scanView.rows.getChildCount() > 0 ? scanView.rows.getChildAt(0) : scanView.show); }
  void stopScanner() { if (scanner != null) scanner.stop(); }
  void openPage() { if (scanner == null || scanner.web == null) return; android.util.Log.i("DiziTV", "Seite wird angezeigt"); scanner.show(true); toast("Pfeile bewegen den Zeiger, OK klickt, Zur\u00fcck zeigt die Quellen"); }
  /** Folgenliste fertig: speichern und wie eine Serie anzeigen. Schon bekannte Folgen bleiben erhalten. */
  void episodes(Series s) {
    Series o = store.get(s.id); int neu = s.eps.size(); if (o != null) { Bilder.behalten(s, o); Map<String,Ep> k = new HashMap<String,Ep>(); for (Ep e : s.eps) k.put(e.season + "x" + e.num, e); for (Ep e : o.eps) { Ep n = k.get(e.season + "x" + e.num); if (n == null) s.eps.add(e); else if (n.url.equals(e.url)) { n.src = e.src; n.ref = e.ref; n.ua = e.ua; n.kind = e.kind; n.srcAt = e.srcAt; n.head = e.head; } } Folgen.sort(s); neu = s.eps.size() - o.eps.size(); }
    stopScanner(); scanner = null; store.put(s); toast(o == null ? neu + " Folgen hinzugef\u00fcgt" : neu > 0 ? neu + " neue Folgen" : "Alles aktuell"); focusId = s.id; fromHistory = false; season = 0; detail(s);
  }
  /** Quelle zur Probe abspielen. Die Seite bleibt dabei geladen, damit weiter getestet werden kann. */
  long keyAt; Scanner give; Probe.Src testSrc; int testFrom;
  void test(Scanner sc, Probe.Src x) {
    Series s = sc.forS; Ep e = sc.forE; if (e == null) { s = new Series(); s.id = "v" + Integer.toHexString(sc.page.hashCode()); Series o = store.get(s.id); s.name = sc.title.length() > 0 ? sc.title : host(sc.page); s.img = sc.img; e = new Ep(); e.url = s.id; e.page = sc.page; e.title = s.name; e.img = sc.img; e.num = 1; e.dur = x.live ? "LIVE" : x.secs > 0 ? Ui.time((int) (x.secs * 1000)) : ""; s.eps.add(e); testFrom = o == null ? 0 : store.startPos(e); }
    if (sc.open) sc.show(false); give = sc; testSrc = x; launch(s, s.eps.indexOf(e), testFrom);
  }
  /** Auf der Testseite gewaehlt: speichern. */
  void chosen(Player p) { if (p.s.video()) store.put(p.s); else store.save(); focusId = p.s.id; fromHistory = false; scanner = null; cur = p.s; testFrom = 0; }
  /** Gewaehlte Quelle ging nicht: Testseite mit der noch geladenen Seite, sonst neu laden. */
  void retest(Scanner sc, Series s, Ep e, int from, String note) { closePlayer(); testFrom = from; if (sc == null || sc.web == null) { episodePage(s, e, note); testFrom = from; return; } stopScanner(); scanner = sc; sc.forS = s; sc.forE = e; sc.hit = null; sc.want = null; sc.lost = null; sc.web2 = null; sc.fired = false; sc.quick = false; sc.testing = true; sc.note = note; final Scanner me = sc; sc.cb = () -> { if (scanner == me && screen == SCANNER && scanView != null) scanView.update(); }; for (Probe.Src x : sc.all.values()) sc.look(x); sc.hush(false); showScanner(); }
  void submit(String t) { String id = Store.slug(t); String u = Probe.link(t); if (u != null) lastUrl = u; if (id == null && u != null) { hideKeyboard(); scanner(u); return; } if (id == null) { String m = NOLINK; if (screen == ADD && status != null) status.setText(m); else toast(m); return; } hideKeyboard(); scan(id); }
  void hideKeyboard() { View v = getCurrentFocus(); if (v != null) ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(v.getWindowToken(), 0); }
  /** Holt Adressen, die vom Handy geschickt wurden (bleiben 12 Stunden liegen). */
  void poll() {
    if (polling || !visible || screen != HOME && screen != ADD) return; polling = true; final String since = store.prefs().getString("since", "12h"), topic = store.topic();
    Net.POOL.execute(new Runnable() { public void run() { String id = null, link = null, any = null;
      try { for (String line : Net.text("https://ntfy.sh/" + topic + "/json?poll=1&since=" + since).split("\n")) { if (line.trim().length() == 0) continue; JSONObject o = new JSONObject(line); if (!"message".equals(o.optString("event"))) continue; id = o.optString("id"); any = o.optString("message"); if (Probe.link(any) != null) link = any; } } catch (Exception e) { }
      final String fi = id, fl = link, fa = any; Net.UI.post(new Runnable() { public void run() { polling = false; if (isFinishing()) return; if (fi != null && (screen == HOME || screen == ADD)) { store.prefs().edit().putString("since", fi).apply(); if (fl != null) { if (screen == ADD && katKnopf != null && katKnopf.isFocused()) { lastUrl = Probe.link(fl); katalog(lastUrl); return; } submit(fl); return; } submit(fa); } h.removeCallbacks(poller); h.postDelayed(poller, screen == ADD ? 4000 : 30000); } }); } });
  }
  final Runnable poller = new Runnable() { public void run() { poll(); } };
  void scan(final String id) {
    stopScanner(); scanner = null; cancelPre(); cancelScan(); LinearLayout b = Ui.box(this, true); b.setGravity(Gravity.CENTER); ProgressBar p = new ProgressBar(this); p.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.TXT)); b.addView(p, Ui.dp(48), Ui.dp(48)); final TextView t = Ui.tv(this, "Folgen werden gesucht \u2026", 22, Ui.TXT, true, 1), u = Ui.tv(this, "kanald.com.tr/" + id, 14, Ui.MUT, false, 1); t.setPadding(0, Ui.dp(18), 0, Ui.dp(4)); t.setGravity(Gravity.CENTER); u.setGravity(Gravity.CENTER); b.addView(t); b.addView(u); show(b, SCAN);
    final Web w = new Web(this, webHost); scan = w; w.scan(id, new Web.ScanCb() {
      public void progress(int n) { t.setText(n + " Folgen gefunden \u2026"); }
      public void done(Series s) { if (scan != w) return; scan = null; Series o = store.get(s.id); int neu = o == null ? 0 : s.eps.size() - o.eps.size(); if (o != null) Bilder.behalten(s, o); store.put(s); toast(o == null ? s.eps.size() + " Folgen hinzugef\u00fcgt" : neu > 0 ? neu + " neue Folgen" : "Alles aktuell"); focusId = s.id; fromHistory = false; season = 0; detail(s); }
      public void error(String m) { if (scan != w) return; scan = null; w.close(); Ui.panel(MainActivity.this, "Nicht geklappt", m, new String[]{"Nochmal versuchen", "Seite nach Videos scannen", "Zur\u00fcck"}, new Ui.Pick() { public void on(int i) { if (i == 0) scan(id); else if (i == 1) scanner(Store.slug(lastUrl) != null && id.equals(Store.slug(lastUrl)) ? lastUrl : Web.BASE + id); else after(); } }).setOnCancelListener(new DialogInterface.OnCancelListener() { public void onCancel(DialogInterface d) { after(); } }); } });
  }
  void after() { if (leer()) add(); else home(); }
  void cancelScan() { if (scan != null) { scan.close(); scan = null; } }

  // ---------------- Update ----------------
  void searchUpdate() { toast("Suche nach Update \u2026"); Updater.check(new Updater.Cb() { public void result(Updater.Rel r, String e) { if (isFinishing()) return; if (r != null) offer(r); else toast(e != null ? e : "Dizi TV ist aktuell (Version " + Updater.NAME + ")"); } }); }
  void offer(final Updater.Rel r) { Ui.panel(this, "Update verf\u00fcgbar", r.name + (r.notes.length() > 0 && !"null".equals(r.notes) ? "\n\n" + r.notes : ""), new String[]{"Jetzt installieren", "Sp\u00e4ter"}, new Ui.Pick() { public void on(int i) { if (i == 0) install(r); } }); }
  void install(Updater.Rel r) {
    if (!Updater.allowed(this)) { toast("Bitte \u201eDizi TV\u201c das Installieren erlauben und danach das Update nochmal starten."); Updater.askPermission(this); return; }
    final Dialog d = Ui.panel(this, "Update wird geladen", "0 %", new String[0], null); d.setCancelable(false); final ProgressBar b = Ui.bar(this); LinearLayout l = (LinearLayout) ((ScrollView) ((ViewGroup) ((ViewGroup) d.findViewById(android.R.id.content)).getChildAt(0)).getChildAt(1)).getChildAt(0); final TextView t = (TextView) l.getChildAt(0); l.addView(b, Ui.lp(-1, Ui.dp(5), 0, 14, 0, 14, 0));
    Updater.install(this, r, new Updater.Prog() { public void at(int p) { b.setProgress(p * 10); t.setText(p >= 100 ? "Installation wird vorbereitet \u2026" : p + " %"); if (p >= 100) h.postDelayed(new Runnable() { public void run() { if (d.isShowing() && !isFinishing()) d.dismiss(); } }, 2500); } public void error(String m) { if (d.isShowing()) d.dismiss(); toast("Update fehlgeschlagen: " + m); } });
  }
  void handle(Intent i) {
    if (i == null) return; if (Intent.ACTION_SEND.equals(i.getAction())) { String t = i.getStringExtra(Intent.EXTRA_TEXT); i.setAction(Intent.ACTION_MAIN); if (t != null) { closePlayer(); submit(t); } }
    else if (Updater.ACTION.equals(i.getAction()) && i.getExtras() != null) { int st = i.getIntExtra("android.content.pm.extra.STATUS", 1); if (st == -1) { Intent c = i.getParcelableExtra(Intent.EXTRA_INTENT); if (c != null) try { startActivity(c); } catch (Exception e) { toast("Installation nicht m\u00f6glich"); } } else if (st != 0 && st != 3) toast("Update fehlgeschlagen: " + i.getStringExtra("android.content.pm.extra.STATUS_MESSAGE")); }
  }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); handle(i); }

  // ---------------- Tasten und Lebenslauf ----------------
  void back() { if (screen == SCANNER) { if (scanner.hideCustom()) return; if (scanner.open) { scanner.show(false); scanView.update(); focus(scanView.good != null ? scanView.good : scanView.show); return; } Series fs = scanner.forS; stopScanner(); scanner = null; if (fs != null && fs.web()) { season = 0; detail(fs); } else if (kat != null) heim(); else after(); return; } if (screen == PLAY && player != null && player.test) { Scanner sc = player.tsc; closePlayer(); if (sc.web != null) sc.hush(false); scanner = sc; showScanner(); return; } if (screen == PLAY && cur != null && cur.video()) { closePlayer(); if (!davor.isEmpty()) { Series v = davor.pop(); android.util.Log.i("DiziTV", "Zurueck zum vorigen Video: " + v.name); launch(v, 0, store.startPos(v.eps.get(0))); return; } if (kat != null) { heim(); return; } if (scanner != null && scanner.page.equals(cur.eps.get(0).page)) showScanner(); else heim(); return; } if (screen == PLAY) { closePlayer(); season = 0; detail(cur); } else if (screen == DETAIL) heim(); else if (screen == SCAN) { cancelScan(); if (kat != null) heim(); else after(); } else if (screen == KATALOG) { if (kat.close()) { } else if (!katDavor.isEmpty()) { kat.stop(); kat = katDavor.pop(); kat.zeigen(); } else home(); } else if (screen == ADD && !leer()) home(); else finish(); }
  @Override public void onBackPressed() { if (screen == PLAY && player != null && player.back()) return; back(); }
  @Override public boolean dispatchKeyEvent(KeyEvent e) { if (e.getAction() == KeyEvent.ACTION_DOWN) keyAt = SystemClock.elapsedRealtime(); if (screen == SCANNER && scanner != null && scanner.key(e)) return true; if (screen == KATALOG && kat != null && kat.sc != null && kat.sc.key(e)) return true; if (screen == PLAY && player != null && player.key(e)) return true; return super.dispatchKeyEvent(e); }
  @Override protected void onResume() { super.onResume(); visible = true; h.removeCallbacks(poller); h.postDelayed(poller, 500); }
  @Override protected void onPause() { super.onPause(); visible = false; h.removeCallbacks(poller); bilder.halt(); if (player != null) player.save(false); }
  @Override protected void onStop() { super.onStop(); cancelPre(); davor.clear(); if (screen == PLAY) back(); if (screen == SCANNER) { stopScanner(); scanView.update(); } if (kat != null) kat.stop(); }
  @Override protected void onDestroy() { bilder.stop(); if (kat != null) kat.stop(); stopScanner(); cancelPre(); cancelScan(); closePlayer(); h.removeCallbacksAndMessages(null); super.onDestroy(); }
}
