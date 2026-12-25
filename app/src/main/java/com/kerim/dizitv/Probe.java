package com.kerim.dizitv;
import java.io.*; import java.net.*; import java.util.*; import java.util.regex.*;
/** Prueft eine Medienquelle rein technisch: Inhalt, Aufloesungen, Dauer, Zugriff. Kennt keine Anbieter. Reines Java, ohne Android testbar. */
class Probe {
  static final int UNKNOWN = -1, FILE = 0, HLS = 1, DASH = 2, BLOB = 3, PAGE = 4, BOTH = 5;
  /** Eine gefundene Quelle. */
  static class Src {
    String url = "", mime = "", how = "", frame = "", referer = "", error = "", container = ""; String fid = "", poster = ""; double area = -1; boolean el, playing, bg, adlike, ended, script, net, pv, mu, lo, failed, small; long born; Map<String,String> head; int kind = UNKNOWN, w, h, tries; double secs; long size; boolean checked, checking, ok, drm, live, ad, media = true; final TreeSet<String> sizes = new TreeSet<String>(new Comparator<String>() { public int compare(String a, String b) { int x = hgt(b) - hgt(a); return x != 0 ? x : a.compareTo(b); } });
    static int hgt(String s) { int i = s.indexOf('x'); try { return Integer.parseInt(s.substring(i + 1).trim()); } catch (NumberFormatException e) { return 0; } }
    int gr, bits; boolean looked, looking, taken; String tested = ""; Src sound; Map<String,Object[]> kids; // bits: 1 = Bild, 2 = Ton, 0 = noch unbekannt
    /** Groesste Aufloesung, etwa 1280x720. */
    String top() { return kind == BOTH || !sizes.isEmpty() ? (sizes.isEmpty() ? w > 0 ? w + "x" + h : "" : sizes.first()) : w > 0 && h > 0 ? w + "x" + h : ""; }
    /** Kennzeichen einer Wahl: Art, Aufloesung, Inhalt. Danach wird bei den anderen Folgen gesucht. */
    String key() { return type() + "|" + top() + "|" + (kind == BOTH || kind == PAGE ? 3 : bits); }
    String parts() { return bits == 3 ? "Bild und Ton" : bits == 1 ? "nur Bild" : bits == 2 ? "nur Ton" : ""; }
    String type() { return kind == PAGE ? "Webseiten-Player" : kind == BOTH ? kindName() + " + Ton" : kindName(); }
    int base = UNKNOWN; private String kindName() { int kind = this.kind == BOTH ? base : this.kind; return kind == HLS ? "HLS" : kind == DASH ? "DASH" : kind == BLOB ? "Blob" : container.length() > 0 ? container : "Video"; }
    String res() { if (sizes.isEmpty()) return w > 0 && h > 0 ? w + "x" + h : ""; StringBuilder b = new StringBuilder(); for (String s : sizes) b.append(b.length() > 0 ? ", " : "").append(s); return b.toString(); }
    int best() { int m = h; for (String s : sizes) m = Math.max(m, hgt(s)); return m; }
  }
  private static final Pattern EXT = Pattern.compile("\\.([a-z0-9]{2,5})$");
  static String ext(String url) { String u = url; int i = u.indexOf('#'); if (i >= 0) u = u.substring(0, i); i = u.indexOf('?'); if (i >= 0) u = u.substring(0, i); Matcher m = EXT.matcher(u.toLowerCase(Locale.ROOT)); return m.find() ? m.group(1) : ""; }
  static final Set<String> FILES = new HashSet<String>(Arrays.asList("mp4", "m4v", "webm", "mkv", "mov", "ogv", "avi", "flv", "3gp", "wmv", "mpg", "mpeg")), PARTS = new HashSet<String>(Arrays.asList("ts", "m4s", "cmfv", "m2ts"));
  static int kind(String url, String mime) {
    String m = mime.toLowerCase(Locale.ROOT), e = ext(url); if (url.startsWith("blob:")) return BLOB; if (m.contains("mpegurl") || e.equals("m3u8") || e.equals("m3u")) return HLS; if (m.contains("dash+xml") || e.equals("mpd")) return DASH; if (m.startsWith("video/") || FILES.contains(e)) return FILE; return UNKNOWN;
  }
  static boolean part(String url, String mime) { String m = mime.toLowerCase(Locale.ROOT); return PARTS.contains(ext(url)) || m.contains("mp2t") || m.contains("iso.segment"); }

  /** Text einer Liste, den die Seite selbst schon geladen hat: keine weitere Anfrage noetig. */
  static void text(Src s, String body, String base) {
    s.error = ""; s.ok = false; s.drm = false; try { Res r = new Res(); r.url = base; r.data = body.getBytes("UTF-8"); int k = sniff(r.data, s); s.kind = k; if (k == HLS) hls(s, r, null); else if (k == DASH) dash(s, r, null); else s.error = "Liste nicht lesbar"; } catch (Exception e) { s.error = net(e); }
    drm(s); s.checked = true;
  }
  private static void drm(Src s) { if (s.drm) { s.ok = false; s.error = "Kopierschutz (DRM): Die Quelle ist verschl\u00fcsselt und wird nicht abgespielt."; } }
  static void check(Src s, Map<String,String> h) { check(s, h, false); }
  /** quick = nur feststellen, ob es ein abspielbares Medium ist; die Laenge liefert spaeter der Player. */
  static void check(Src s, Map<String,String> h, boolean quick) {
    s.error = ""; s.ok = false; s.drm = false;
    if (s.kind == BLOB) { s.error = "Blob-Adresse: gilt nur innerhalb der Webseite. Abspielbar ist die Quelle dahinter, falls sie in der Liste steht."; s.checked = true; return; }
    try {
      Res r = get(s.url, h, true); if (r.code >= 400) { s.error = http(r.code); s.checked = true; return; }
      if (r.type.length() > 0) s.mime = r.type; int k = sniff(r.data, s); boolean page = r.type.equals("text/html") || r.type.equals("application/xhtml+xml") || r.type.startsWith("image/"); if (k == UNKNOWN && !page) { k = kind(r.url, r.type); if (k == UNKNOWN && s.kind != UNKNOWN && !r.type.startsWith("text/")) k = s.kind; }
      if (k == UNKNOWN) { s.media = false; s.error = page ? "Unter dieser Adresse liegt eine Webseite, kein Video" : "Kein Video (" + (r.type.length() > 0 ? r.type : "unbekannter Inhalt") + ")"; s.checked = true; return; }
      s.kind = k; s.size = r.total; if (k == HLS) hls(s, r, quick ? null : h); else if (k == DASH) dash(s, r, h); else { s.ok = true; if (s.container.length() == 0) { String e = ext(r.url); s.container = e.length() > 0 && FILES.contains(e) ? e.toUpperCase(Locale.ROOT) : s.mime.startsWith("video/") ? s.mime.substring(6).toUpperCase(Locale.ROOT) : ""; } }
    } catch (Exception e) { s.error = net(e); }
    drm(s); s.checked = true;
  }
  static String http(int c) { return c == 401 ? "Zugriff verweigert (HTTP 401): Anmeldung n\u00f6tig" : c == 403 ? "Zugriff verweigert (HTTP 403): Der Server gibt die Datei nicht frei" : c == 404 || c == 410 ? "Nicht mehr vorhanden (HTTP " + c + ")" : c == 451 ? "Aus rechtlichen Gr\u00fcnden gesperrt (HTTP 451)" : "Server antwortet mit HTTP " + c; }
  static String net(Exception e) { String n = e.getClass().getSimpleName(); return e instanceof UnknownHostException ? "Server nicht gefunden" : e instanceof SocketTimeoutException ? "Server antwortet nicht" : n.startsWith("SSL") || n.startsWith("Cert") ? "Unsichere Verbindung: Zertifikat ung\u00fcltig" : "Verbindungsfehler: " + n + (e.getMessage() == null ? "" : " " + e.getMessage()); }

  static class Res { int code; String url, type = ""; byte[] data = new byte[0]; long total; }
  /** head = nur der Anfang, ausser es ist eine Textliste (HLS/DASH), die ganz gebraucht wird. */
  static Res get(String url, Map<String,String> h, boolean head) throws IOException {
    Res r = new Res(); HttpURLConnection c = null; String u = url;
    for (int hop = 0; ; hop++) { c = (HttpURLConnection) new URL(u).openConnection(); c.setInstanceFollowRedirects(false); c.setConnectTimeout(12000); c.setReadTimeout(20000); for (Map.Entry<String,String> e : h.entrySet()) c.setRequestProperty(e.getKey(), e.getValue()); if (head) c.setRequestProperty("Range", "bytes=0-"); r.code = c.getResponseCode(); if (r.code == 416 && head) { c.disconnect(); return get(url, h, false); } String l = c.getHeaderField("Location"); if (r.code / 100 == 3 && l != null && hop < 20) { u = new URL(new URL(u), l).toString(); c.disconnect(); continue; } break; }
    try { r.url = u; if (c.getContentType() != null) r.type = c.getContentType().split(";")[0].trim(); String cr = c.getHeaderField("Content-Range"); long len = c.getContentLength(); try { r.total = cr != null && cr.contains("/") ? Long.parseLong(cr.substring(cr.indexOf('/') + 1).trim()) : Long.parseLong(String.valueOf(c.getHeaderField("Content-Length"))); } catch (NumberFormatException e) { r.total = Math.max(0, len); }
      if (r.code >= 400) return r; InputStream in = c.getInputStream(); ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n; boolean text = false; while ((n = in.read(b)) > 0) { o.write(b, 0, n); if (o.size() >= 4096 && !text) { String t = new String(o.toByteArray(), 0, 4096, "ISO-8859-1"); text = t.contains("#EXTM3U") || t.contains("<MPD"); if (!text) break; } } r.data = o.toByteArray(); return r;
    } finally { c.disconnect(); }
  }
  static int sniff(byte[] d, Src s) {
    String t; try { t = new String(d, 0, Math.min(d.length, 1200), "ISO-8859-1"); } catch (UnsupportedEncodingException e) { return UNKNOWN; }
    if (t.replace("\u00ef\u00bb\u00bf", "").trim().startsWith("#EXTM3U")) return HLS; if (t.contains("<MPD")) return DASH; if (t.length() > 12 && t.startsWith("ftyp", 4)) { s.container = t.startsWith("qt", 8) ? "MOV" : "MP4"; return FILE; }
    if (t.startsWith("\u001aE\u00df\u00a3")) { s.container = t.contains("webm") ? "WebM" : "MKV"; return FILE; } if (t.startsWith("FLV")) { s.container = "FLV"; return FILE; } if (t.startsWith("OggS")) { s.container = "OGG"; return FILE; } if (d.length > 376 && d[0] == 0x47 && d[188] == 0x47 && d[376] == 0x47 || t.startsWith("styp", 4) || t.startsWith("moof", 4) || t.startsWith("sidx", 4)) s.mime = "video/iso.segment"; return UNKNOWN;
  }
  private static String attr(String l, String n) { Matcher m = Pattern.compile("(?:^|[,:\\s])" + n + "=(\"[^\"]*\"|[^,\\s>]*)").matcher(l); return m.find() ? m.group(1).replace("\"", "") : ""; }
  static void hls(Src s, Res r, Map<String,String> h) throws IOException {
    String t = new String(r.data, "UTF-8"), next = null; boolean want = false; keys(t, s); if (t.contains("#EXT-X-STREAM-INF")) kids(s, t, r.url);
    if (t.contains("#EXT-X-STREAM-INF")) { for (String l : t.split("\r?\n")) { l = l.trim(); if (l.startsWith("#EXT-X-STREAM-INF")) { String x = attr(l, "RESOLUTION"); if (x.length() > 0) s.sizes.add(x); want = true; } else if (want && l.length() > 0 && !l.startsWith("#")) { if (next == null) next = l; want = false; } }
      if (next == null) { s.error = "Leere HLS-Liste"; return; } if (h == null) { s.ok = true; return; } Res q = get(new URL(new URL(r.url), next).toString(), h, false); if (q.code >= 400) { s.error = http(q.code); return; } t = new String(q.data, "UTF-8"); keys(t, s); }
    double d = 0; int parts = 0; for (String l : t.split("\r?\n")) if (l.startsWith("#EXTINF:")) { parts++; String x = l.substring(8); int c = x.indexOf(','); try { d += Double.parseDouble((c >= 0 ? x.substring(0, c) : x).trim()); } catch (NumberFormatException e) { } }
    // Fehlt nur die Endmarke, ist es noch kein Livestream: der laeuft mit steigender Nummer, mit Uhrzeit oder in einem kurzen Fenster
    s.live = !t.contains("#EXT-X-ENDLIST") && !t.contains("PLAYLIST-TYPE:VOD") && (d < 180 || t.contains("#EXT-X-PROGRAM-DATE-TIME") || Pattern.compile("#EXT-X-MEDIA-SEQUENCE:\\s*0*[2-9]|#EXT-X-MEDIA-SEQUENCE:\\s*0*1\\d").matcher(t).find()); s.secs = s.live ? 0 : d; s.ok = parts > 0 || s.live && t.contains("#EXT-X-PART"); if (!s.ok) s.error = "HLS-Liste enth\u00e4lt keine Videoteile";
  }
  /** Hauptliste: sagt fuer jede Unterliste, welche Aufloesung sie hat und ob sie Bild, Ton oder beides liefert. */
  static void kids(Src s, String t, String base) throws IOException {
    s.kids = new HashMap<String,Object[]>(); Set<String> apart = new HashSet<String>(); boolean anyV = false, anyA = false, unsure = false; for (String l : t.split("\r?\n")) if (l.startsWith("#EXT-X-MEDIA:") && attr(l, "TYPE").equals("AUDIO")) { anyA = true; String u = attr(l, "URI"); if (u.length() > 0) { apart.add(attr(l, "GROUP-ID")); s.kids.put(new URL(new URL(base), u).toString(), new Object[]{"", 2}); } }
    String inf = null; for (String l : t.split("\r?\n")) { l = l.trim(); if (l.startsWith("#EXT-X-STREAM-INF")) inf = l; else if (inf != null && l.length() > 0 && !l.startsWith("#")) { String c = attr(inf, "CODECS").toLowerCase(Locale.ROOT), z = attr(inf, "RESOLUTION"), g = attr(inf, "AUDIO"); boolean v = z.length() > 0 || c.matches(".*(avc|hvc|hev|vp0?9|av01|dvh).*"), a = c.matches(".*(mp4a|ac-3|ec-3|opus|flac).*"); int b = v && apart.contains(g) ? 1 : c.length() == 0 ? 0 : (v ? 1 : 0) | (a ? 2 : 0); if (c.length() == 0 && !apart.contains(g)) unsure = true; anyV |= v; anyA |= a; s.kids.put(new URL(new URL(base), l).toString(), new Object[]{z, b}); inf = null; } }
    s.bits = anyV && anyA ? 3 : unsure ? 0 : (anyV ? 1 : 0) | (anyA ? 2 : 0);
  }
  private static void keys(String t, Src s) { for (String l : t.split("\r?\n")) if (l.startsWith("#EXT-X-KEY") || l.startsWith("#EXT-X-SESSION-KEY")) { String f = attr(l, "KEYFORMAT"), m = attr(l, "METHOD"); if (m.startsWith("SAMPLE-AES") || f.startsWith("urn:uuid") || f.contains("com.apple.streamingkeydelivery") || f.contains("com.microsoft") || l.contains("skd://")) s.drm = true; } }
  static void dash(Src s, Res r, Map<String,String> h) throws IOException {
    String t = new String(r.data, "UTF-8"); s.drm = t.contains("<ContentProtection"); s.live = attr(t, "type").equals("dynamic"); Matcher m = Pattern.compile("<Representation\\b[^>]*>").matcher(t); int n = 0; while (m.find()) { n++; String w = attr(m.group(), "width"), g = attr(m.group(), "height"); if (w.length() > 0 && g.length() > 0) s.sizes.add(w + "x" + g); }
    if (s.sizes.isEmpty()) { m = Pattern.compile("<AdaptationSet\\b[^>]*>").matcher(t); while (m.find()) { String w = attr(m.group(), "width"), g = attr(m.group(), "height"); if (w.length() > 0 && g.length() > 0) s.sizes.add(w + "x" + g); } }
    if (!s.live) s.secs = iso(attr(t, "mediaPresentationDuration")); s.ok = n > 0; if (!s.ok) s.error = "DASH-Liste enth\u00e4lt keine Videospuren";
  }
  static double iso(String d) { Matcher m = Pattern.compile("P(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:([\\d.]+)S)?)?").matcher(d); if (!m.matches()) return 0; double r = 0; double[] f = {86400, 3600, 60, 1}; for (int i = 0; i < 4; i++) if (m.group(i + 1) != null) r += Double.parseDouble(m.group(i + 1)) * f[i]; return r; }
  /** Erste HTTP(S)-Adresse aus einem Text; ohne Protokoll wird https ergaenzt. Keine Pruefung auf Anbieter. */
  static String link(String text) {
    if (text == null) return null; Matcher m = Pattern.compile("https?://[^\\s\"<>]+", Pattern.CASE_INSENSITIVE).matcher(text); if (m.find()) return ok(m.group());
    m = Pattern.compile("(?<![\\w@.])(?:[\\p{L}0-9](?:[\\p{L}0-9-]*[\\p{L}0-9])?\\.)+[\\p{L}]{2,}(?::\\d+)?(?:/[^\\s\"<>]*)?|(?<![\\w.])(?:\\d{1,3}\\.){3}\\d{1,3}(?::\\d+)?(?:/[^\\s\"<>]*)?").matcher(text); return m.find() ? ok((Character.isDigit(m.group().charAt(0)) && m.group().matches("[\\d.]+(:\\d+)?(/.*)?") ? "http://" : "https://") + m.group()) : null;
  }
  private static String ok(String u) { try { return new URL(u).getHost().length() > 0 ? u : null; } catch (MalformedURLException e) { return null; } }
  static String size(long b) { return b <= 0 ? "" : b < 1048576 ? (b + 1023) / 1024 + " KB" : b < 1073741824L ? b / 1048576 + " MB" : String.format(Locale.GERMANY, "%.1f GB", b / 1073741824.0); }
}
