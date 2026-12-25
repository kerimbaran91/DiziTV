package com.kerim.dizitv;
import java.io.*; import java.net.*; import java.util.*;
/** Prueft eine gefundene Adresse. Reines Java, ohne Android testbar. */
class Hls {
  boolean ok, drm, live; double seconds; int variants; String note = "";
  static int kind(String url) {
    String u = url.toLowerCase(Locale.ROOT); int q = u.indexOf('?'); String p = q < 0 ? u : u.substring(0, q);
    if (p.contains(".m3u8")) return 1;
    if (p.endsWith(".mp4")) return 2;
    if (p.endsWith(".mpd")) return 3;
    if (u.contains("widevine") || u.contains("playready")) return 4;
    return 0;
  }
  static Hls check(String url, Map<String,String> h) {
    Hls r = new Hls();
    try {
      String[] base = {url}; String t = get(base, h);
      if (!t.contains("#EXTM3U")) { r.note = "keine gueltige Playlist"; return r; }
      if (t.contains("#EXT-X-STREAM-INF")) {
        String next = null; boolean want = false;
        for (String l : t.split("\r?\n")) { l = l.trim();
          if (l.startsWith("#EXT-X-STREAM-INF")) { r.variants++; want = true; }
          else if (want && l.length() > 0 && !l.startsWith("#")) { if (next == null) next = l; want = false; } }
        scanKeys(t, r);
        if (next == null) { r.note = "leere Playlist"; return r; }
        base[0] = new URL(new URL(base[0]), next).toString(); t = get(base, h);
      }
      scanKeys(t, r);
      for (String l : t.split("\r?\n")) if (l.startsWith("#EXTINF:")) {
        String s = l.substring(8); int c = s.indexOf(','); if (c >= 0) s = s.substring(0, c);
        try { r.seconds += Double.parseDouble(s.trim()); } catch (NumberFormatException e) { } }
      r.live = !t.contains("#EXT-X-ENDLIST");
      r.ok = r.seconds > 0 && !r.drm;
    } catch (Exception e) { r.note = e.getClass().getSimpleName() + ": " + e.getMessage(); }
    return r;
  }
  private static void scanKeys(String t, Hls r) {
    for (String l : t.split("\r?\n")) if (l.startsWith("#EXT-X-KEY") || l.startsWith("#EXT-X-SESSION-KEY"))
      if (l.contains("SAMPLE-AES") || l.contains("urn:uuid") || l.contains("skd://")) r.drm = true;
  }
  private static String get(String[] url, Map<String,String> h) throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL(url[0]).openConnection();
    c.setConnectTimeout(10000); c.setReadTimeout(15000);
    for (Map.Entry<String,String> e : h.entrySet()) c.setRequestProperty(e.getKey(), e.getValue());
    try {
      int code = c.getResponseCode(); if (code >= 400) throw new IOException("HTTP " + code);
      InputStream in = c.getInputStream(); url[0] = c.getURL().toString();
      ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n;
      while ((n = in.read(b)) > 0 && o.size() < 8000000) o.write(b, 0, n);
      return o.toString("UTF-8");
    } finally { c.disconnect(); }
  }
}
