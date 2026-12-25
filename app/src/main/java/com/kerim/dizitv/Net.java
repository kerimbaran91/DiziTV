package com.kerim.dizitv;
import android.graphics.*; import android.os.*; import android.util.LruCache; import android.widget.ImageView;
import java.io.*; import java.net.*; import java.security.MessageDigest; import java.util.concurrent.*;
class Net {
  static final Handler UI = new Handler(Looper.getMainLooper()); static final ExecutorService POOL = Executors.newFixedThreadPool(3), CHECK = Executors.newFixedThreadPool(2); static File dir;
  private static final LruCache<String,Bitmap> MEM = new LruCache<String,Bitmap>(24 << 20) { @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); } };
  static HttpURLConnection open(String u) throws IOException { HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection(); c.setConnectTimeout(12000); c.setReadTimeout(20000); c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) DiziTV"); return c; }
  static String text(String u) throws IOException { HttpURLConnection c = open(u); try { int k = c.getResponseCode(); if (k >= 400) throw new IOException("HTTP " + k); ByteArrayOutputStream o = new ByteArrayOutputStream(); copy(c.getInputStream(), o); return o.toString("UTF-8"); } finally { c.disconnect(); } }
  static void copy(InputStream in, OutputStream o) throws IOException { byte[] b = new byte[32768]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); }
  static void image(final ImageView v, final String url) {
    if (url.equals(v.getTag())) return; v.setTag(url); v.setImageDrawable(null); if (url.length() == 0) return;
    Bitmap m = MEM.get(url); if (m != null) { v.setImageBitmap(m); return; }
    POOL.execute(new Runnable() { public void run() { final Bitmap b = load(url); if (b != null) UI.post(new Runnable() { public void run() { MEM.put(url, b); if (url.equals(v.getTag())) v.setImageBitmap(b); } }); } });
  }
  private static Bitmap load(String url) {
    try { StringBuilder h = new StringBuilder(); for (byte x : MessageDigest.getInstance("MD5").digest(url.getBytes("UTF-8"))) h.append(String.format("%02x", x));
      File f = new File(dir, h.toString());
      if (!f.exists()) { File t = File.createTempFile("img", null, dir); HttpURLConnection c = open(url); try { if (c.getResponseCode() >= 400) { t.delete(); return null; } FileOutputStream o = new FileOutputStream(t); try { copy(c.getInputStream(), o); } finally { o.close(); } } finally { c.disconnect(); } t.renameTo(f); }
      BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeFile(f.getPath(), o); if (o.outWidth <= 0) { f.delete(); return null; }
      int s = 1; while (o.outWidth / (s * 2) >= 480) s *= 2; o = new BitmapFactory.Options(); o.inSampleSize = s; o.inPreferredConfig = Bitmap.Config.RGB_565; return BitmapFactory.decodeFile(f.getPath(), o);
    } catch (Exception e) { return null; } catch (OutOfMemoryError e) { MEM.evictAll(); return null; }
  }
}
