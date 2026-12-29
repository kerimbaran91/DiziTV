package com.kerim.dizitv;
import android.app.*; import android.content.*; import android.content.pm.*; import android.net.Uri; import android.os.*; import android.provider.Settings;
import java.io.*; import java.net.*; import org.json.*;
class Updater {
  static final String REPO = "kerimbaran91/DiziTV"; static final int CODE = 27; static final String NAME = "2.12.1", ACTION = "com.kerim.dizitv.INSTALL";
  static class Rel { int code; String name, url, notes; }
  interface Cb { void result(Rel r, String error); } interface Prog { void at(int percent); void error(String m); }
  static void check(final Cb cb) { Net.POOL.execute(new Runnable() { public void run() { Rel r = null; String err = null;
    try { JSONObject o = new JSONObject(Net.text("https://api.github.com/repos/" + REPO + "/releases/latest")); int c = Integer.parseInt(o.getString("tag_name").replaceAll("\\D", "")); JSONArray a = o.getJSONArray("assets");
      for (int i = 0; c > CODE && i < a.length(); i++) if (a.getJSONObject(i).getString("name").endsWith(".apk")) { r = new Rel(); r.code = c; r.name = o.optString("name"); r.notes = o.optString("body"); r.url = a.getJSONObject(i).getString("browser_download_url"); break; }
    } catch (Exception e) { err = String.valueOf(e.getMessage()).contains("404") ? "Es wurde noch keine Update-Version ver\u00f6ffentlicht." : "Update-Pr\u00fcfung nicht m\u00f6glich: " + e.getMessage(); }
    final Rel fr = r; final String fe = err; Net.UI.post(new Runnable() { public void run() { cb.result(fr, fe); } }); } }); }
  static boolean allowed(Activity a) { if (Build.VERSION.SDK_INT < 26) return true; try { return (Boolean) PackageManager.class.getMethod("canRequestPackageInstalls").invoke(a.getPackageManager()); } catch (Exception e) { return true; } }
  static void askPermission(Activity a) { try { a.startActivity(new Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES", Uri.parse("package:" + a.getPackageName()))); } catch (Exception e) { try { a.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS)); } catch (Exception x) { } } }
  static void install(final Activity a, final Rel r, final Prog p) { new Thread() { public void run() { PackageInstaller.Session s = null;
    try { File f = new File(a.getCacheDir(), "update.apk"); HttpURLConnection c = Net.open(r.url); if (c.getResponseCode() >= 400) throw new IOException("HTTP " + c.getResponseCode()); long all = c.getContentLength(), n = 0; int shown = -1; InputStream in = c.getInputStream(); FileOutputStream o = new FileOutputStream(f); byte[] b = new byte[32768]; int k;
      try { while ((k = in.read(b)) > 0) { o.write(b, 0, k); n += k; final int pc = all > 0 ? (int) (n * 100 / all) : 0; if (pc != shown) { shown = pc; Net.UI.post(new Runnable() { public void run() { p.at(pc); } }); } } } finally { o.close(); c.disconnect(); }
      if (all > 0 && n != all) throw new IOException("Download unvollst\u00e4ndig");
      PackageInstaller pi = a.getPackageManager().getPackageInstaller(); PackageInstaller.SessionParams q = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL); q.setAppPackageName(a.getPackageName()); int id = pi.createSession(q); s = pi.openSession(id);
      OutputStream w = s.openWrite("app", 0, f.length()); FileInputStream fi = new FileInputStream(f); try { Net.copy(fi, w); s.fsync(w); } finally { fi.close(); w.close(); }
      Intent i = new Intent(a, MainActivity.class).setAction(ACTION); int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? 0x02000000 : 0); s.commit(PendingIntent.getActivity(a, id, i, fl).getIntentSender());
    } catch (final Exception e) { if (s != null) s.abandon(); Net.UI.post(new Runnable() { public void run() { p.error(String.valueOf(e.getMessage())); } }); } finally { if (s != null) s.close(); } } }.start(); }
}
