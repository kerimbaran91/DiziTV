package com.kerim.dizitv;
import android.content.*; import java.util.*; import java.util.regex.*; import org.json.*;
class Ep { /** Die Kachel nannte eine Dauer: sicher ein Video und keine Uebersicht. */ boolean video; /** Ohne eigenes Bild, img ist nur das Seriencover. */ boolean leer; String url = "", title = "", img = "", dur = "", page = "", src = "", ref = "", ua = "", click = "", text = "", katq = "", head = "", au = "", ahead = ""; int akind; long srcAt; int kind; int season = 1, num;
  int secs() { int s = 0; for (String p : dur.split(":")) try { s = s * 60 + Integer.parseInt(p.trim()); } catch (NumberFormatException e) { return 0; } return s; } }
class Series { String id = "", name = "", img = "", last = "", page = ""; long lastAt, wayAt;
  /** Beim Testen gewaehlte Quelle, z. B. "HLS|1280x720|3". Gilt fuer alle Folgen. */
  String pick = "";
  /** Aus einem Videokatalog geoeffnet. */ boolean kachel; /** Gewaehlte Bildhoehe im Player: 0 = nichts gewaehlt, -1 = automatisch. */ int qual; /** Bildformat im Player, 0 = Original. */ int form; /** Ende des Intros in ms, 0 = nicht eingestellt. */ int intro; /** Folgen gleich hinter dem Intro starten. */ boolean introDirekt; /** Beim Anschauen mithoeren und das Intro selbst erkennen. */ boolean introScan; /** Hinweistafel und Sponsor ueberspringen. */ boolean vorspann; /** Ozet ueberspringen. */ boolean ozet;
  static String name(String pick) { String[] p = pick.split("\\|"); return p[0] + (p.length > 1 && p[1].length() > 0 ? " " + p[1] : ""); }
  /** Hat zuletzt nur der Player der Webseite funktioniert? Dann gleich diesen Weg nehmen; nach drei Tagen wird wieder direkt versucht. */
  boolean viaPage() { return System.currentTimeMillis() - wayAt < 3 * 86400000L; } List<Ep> eps = new ArrayList<Ep>();
  /** Serie von einer beliebigen Webseite (Folgenerkennung des Scanners). */
  boolean web() { return page.length() > 0; }
  boolean video() { return !web() && !eps.isEmpty() && eps.get(0).page.length() > 0; }
  int index(String u) { for (int i = 0; i < eps.size(); i++) if (eps.get(i).url.equals(u)) return i; return -1; }
  List<Integer> seasons() { TreeSet<Integer> t = new TreeSet<Integer>(); for (Ep e : eps) t.add(e.season); return new ArrayList<Integer>(t); } }

class Store {
  private final SharedPreferences p; final List<Series> all = new ArrayList<Series>(); private JSONObject prog = new JSONObject();
  Store(Context c) { p = c.getSharedPreferences("dizi", 0); load(); }
  SharedPreferences prefs() { return p; }
  private void load() {
    try { prog = new JSONObject(p.getString("progress", "{}")); } catch (JSONException e) { }
    try { JSONArray a = new JSONArray(p.getString("series", "[]"));
      for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Series s = new Series(); s.id = o.getString("id"); s.name = o.optString("name"); s.img = o.optString("img"); s.last = o.optString("last"); s.lastAt = o.optLong("at"); s.page = o.optString("pg"); s.wayAt = o.optLong("wy"); s.pick = o.optString("pk"); s.kachel = o.optBoolean("ka"); s.qual = o.optInt("ql"); s.form = o.optInt("fm"); s.intro = o.optInt("in"); s.introDirekt = o.optBoolean("id2"); s.introScan = o.optBoolean("is"); s.vorspann = o.optBoolean("vs"); s.ozet = o.optBoolean("oz");
        JSONArray q = o.getJSONArray("eps"); for (int j = 0; j < q.length(); j++) { JSONObject x = q.getJSONObject(j); Ep e = new Ep(); e.url = x.getString("u"); e.title = x.optString("x"); e.img = x.optString("i"); e.leer = x.optInt("le") == 1; e.dur = x.optString("t"); e.season = x.optInt("s", 1); e.num = x.optInt("n"); e.page = x.optString("pg"); e.src = x.optString("sr"); e.ref = x.optString("rf"); e.ua = x.optString("ua"); e.kind = x.optInt("kd"); e.click = x.optString("ck"); e.text = x.optString("tx"); e.head = x.optString("hd"); e.katq = x.optString("kq"); e.au = x.optString("au"); e.akind = x.optInt("ak"); e.ahead = x.optString("ah"); e.srcAt = x.optLong("sa"); s.eps.add(e); }
        all.add(s); }
    } catch (JSONException e) { }
  }
  void save() {
    try { JSONArray a = new JSONArray(); for (Series s : all) { JSONArray q = new JSONArray(); for (Ep e : s.eps) { JSONObject x = new JSONObject().put("u", e.url).put("x", e.title).put("i", e.img).put("t", e.dur).put("s", e.season).put("n", e.num); if (e.leer) x.put("le", 1); if (e.page.length() > 0) x.put("pg", e.page).put("sr", e.src.startsWith("data:") ? "" : e.src).put("rf", e.ref).put("ua", e.ua).put("kd", e.kind).put("ck", e.click).put("tx", e.text).put("hd", e.head).put("kq", e.katq).put("au", e.au).put("ak", e.akind).put("ah", e.ahead).put("sa", e.srcAt); q.put(x); }
        a.put(new JSONObject().put("id", s.id).put("name", s.name).put("img", s.img).put("last", s.last).put("at", s.lastAt).put("pg", s.page).put("wy", s.wayAt).put("pk", s.pick).put("ka", s.kachel).put("ql", s.qual).put("fm", s.form).put("in", s.intro).put("id2", s.introDirekt).put("is", s.introScan).put("vs", s.vorspann).put("oz", s.ozet).put("eps", q)); }
      p.edit().putString("series", a.toString()).apply(); } catch (JSONException e) { }
  }
  Series get(String id) { for (Series s : all) if (s.id.equals(id)) return s; return null; }
  void put(Series n) { Series o = get(n.id); if (o == null) all.add(0, n); else { n.last = o.last; n.lastAt = o.lastAt; if (n.wayAt == 0) n.wayAt = o.wayAt; if (n.pick.length() == 0) n.pick = o.pick; if (n.qual == 0) n.qual = o.qual; if (n.form == 0) n.form = o.form; if (n.intro == 0 && !n.introScan && !n.vorspann && !n.ozet) { n.vorspann = o.vorspann; n.ozet = o.ozet; n.intro = o.intro; n.introDirekt = o.introDirekt; n.introScan = o.introScan; } all.set(all.indexOf(o), n); } save(); }
  List<Series> history() { List<Series> l = new ArrayList<Series>(); for (Series s : all) if (s.lastAt > 0) l.add(s); Collections.sort(l, new Comparator<Series>() { public int compare(Series a, Series b) { return a.lastAt < b.lastAt ? 1 : a.lastAt > b.lastAt ? -1 : 0; } }); return l; }

  /** Zuletzt gefundene Videoadresse: {Adresse, User-Agent}, hoechstens 12 Stunden alt. */
  String[] stream(Ep e) { try { JSONObject o = new JSONObject(p.getString("streams", "{}")).optJSONObject(e.url); if (o == null || System.currentTimeMillis() - o.optLong("at") > 43200000L) return null; return new String[]{o.getString("u"), o.optString("ua")}; } catch (JSONException x) { return null; } }
  void putStream(Ep e, String u, String ua) { try { JSONObject o = new JSONObject(p.getString("streams", "{}")); long now = System.currentTimeMillis(); for (Iterator<String> i = o.keys(); i.hasNext();) if (now - o.getJSONObject(i.next()).optLong("at") > 43200000L) i.remove(); o.put(e.url, new JSONObject().put("u", u).put("ua", ua).put("at", now)); p.edit().putString("streams", o.toString()).apply(); } catch (JSONException x) { p.edit().remove("streams").apply(); } }
  void dropStream(Ep e) { try { JSONObject o = new JSONObject(p.getString("streams", "{}")); o.remove(e.url); p.edit().putString("streams", o.toString()).apply(); } catch (JSONException x) { } }

  int pos(Ep e) { JSONObject o = prog.optJSONObject(e.url); return o == null ? 0 : o.optInt("p"); }
  int dur(Ep e) { JSONObject o = prog.optJSONObject(e.url); return o == null ? 0 : o.optInt("d"); }
  boolean done(Ep e) { JSONObject o = prog.optJSONObject(e.url); return o != null && o.optBoolean("f"); }
  /** Position in ms sichern; die letzten zwei Minuten zaehlen als fertig gesehen. */
  void setPos(Series s, Ep e, int pos, int dur, boolean ended) {
    if (dur <= 0) return;
    try { boolean f = ended || (dur > 600000 && dur - pos < 120000) || dur - pos < 3000; prog.put(e.url, new JSONObject().put("p", ended ? 0 : pos).put("d", dur).put("f", f)); } catch (JSONException x) { }
    p.edit().putString("progress", prog.toString()).apply(); long now = System.currentTimeMillis(); boolean fresh = !e.url.equals(s.last) || now - s.lastAt > 60000; if (fresh) { s.last = e.url; s.lastAt = now; save(); }
  }
  /** Livestreams haben keine Stelle zum Merken, erscheinen aber im Verlauf. */
  void touch(Series s, Ep e) { long now = System.currentTimeMillis(); if (e.url.equals(s.last) && now - s.lastAt < 60000) return; s.last = e.url; s.lastAt = now; save(); }
  void mark(Ep e, boolean seen) { try { if (seen) prog.put(e.url, new JSONObject().put("p", 0).put("d", 1).put("f", true)); else prog.remove(e.url); } catch (JSONException x) { } p.edit().putString("progress", prog.toString()).apply(); }
  void clearHistory(Series s) { for (Ep e : s.eps) prog.remove(e.url); s.last = ""; s.lastAt = 0; p.edit().putString("progress", prog.toString()).apply(); save(); }
  void delete(Series s) { clearHistory(s); all.remove(s); save(); }
  /** Folge zum Weiterschauen; nach einer fertigen Folge die naechste. -1 = noch nichts angesehen. */
  int resume(Series s) { int i = s.index(s.last); if (i < 0) return -1; return done(s.eps.get(i)) && i + 1 < s.eps.size() ? i + 1 : i; }
  int startPos(Ep e) { return done(e) ? 0 : pos(e); }

  String topic() { String t = p.getString("topic", null); if (t == null) { java.security.SecureRandom r = new java.security.SecureRandom(); StringBuilder b = new StringBuilder("dizitv-"); String c = "abcdefghjkmnpqrstuvwxyz23456789"; for (int i = 0; i < 16; i++) b.append(c.charAt(r.nextInt(c.length()))); t = b.toString(); p.edit().putString("topic", t).apply(); } return t; }

  // ---- reines Java, wird getestet ----
  private static final Pattern NUM = Pattern.compile("(\\d+)\\s*\\.?\\s*B[\u00f6o]l[\u00fcu]m", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
  private static final Pattern LAST = Pattern.compile("(son|final)\\s+b[\u00f6o]l[\u00fcu]m", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
  static int number(String t) { Matcher m = NUM.matcher(t); if (m.find()) return Integer.parseInt(m.group(1)); return LAST.matcher(t).find() ? 100000 : 0; }
  static String prefix(String t) { Matcher m = NUM.matcher(t); int at = m.find() ? m.start() : -1; if (at < 0) { m = LAST.matcher(t); if (m.find()) at = m.start(); } return at <= 0 ? "" : t.substring(0, at).trim(); }
  static boolean clip(String t) { String l = t.toLowerCase(new Locale("tr")); return l.contains("fragman") || l.contains("tan\u0131t\u0131m") || l.contains("\u00f6zet"); }
  /** Serienkennung aus einer Kanal-D-Adresse, sonst null. */
  static String slug(String text) {
    Matcher m = Pattern.compile("(?<![a-z0-9.-])(?:https?://)?(?:[a-z0-9-]+\\.)*kanald\\.com\\.tr/([a-z0-9-]+)(?:/([a-z0-9-]*))?", Pattern.CASE_INSENSITIVE).matcher(text);
    if (!m.find()) return null; String s = m.group(1).toLowerCase(Locale.ROOT);
    if (Arrays.asList("diziler", "programlar", "canli-yayin", "d-shorts-diziler", "embed", "account", "arama", "yayin-akisi", "haberler", "actions").contains(s)) return null; return s;
  }
  static void finish(Series s) {
    int max = 0; Map<String,Integer> names = new LinkedHashMap<String,Integer>();
    for (Ep e : s.eps) { if (e.num < 100000) max = Math.max(max, e.num); String n = prefix(e.title); if (n.length() > 0) names.put(n, names.containsKey(n) ? names.get(n) + 1 : 1); }
    for (Ep e : s.eps) if (e.num >= 100000) e.num = max + 1;
    int best = 0; for (Map.Entry<String,Integer> n : names.entrySet()) if (n.getValue() > best) { best = n.getValue(); s.name = n.getKey(); }
    if (s.name.length() == 0) { StringBuilder b = new StringBuilder(); for (String w : s.id.split("-")) if (w.length() > 0) b.append(b.length() > 0 ? " " : "").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)); s.name = b.toString(); }
    Collections.sort(s.eps, new Comparator<Ep>() { public int compare(Ep a, Ep b) { return a.season != b.season ? a.season - b.season : a.num - b.num; } });
  }
}
