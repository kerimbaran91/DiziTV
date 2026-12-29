package com.kerim.dizitv;
import android.graphics.*; import android.os.*; import android.view.*; import com.google.mlkit.vision.common.InputImage; import com.google.mlkit.vision.text.*; import com.google.mlkit.vision.text.latin.TextRecognizerOptions; import java.util.regex.Pattern;
/** Liest Schrift im laufenden Bild, nur auf dem Geraet: "Genel Izleyici" als Vollbild und "Ozet". */
class Bildtext {
  static final int FEHLER = -1, NICHTS = 0, KARTE = 1, OZET = 2; interface Da { void was(int w); }
  private static final Pattern OZ = Pattern.compile("(^|[^a-z])ozeti?([^a-z]|$)|onceki bolum|gecen bolum"), KA = Pattern.compile("genel ?i[zs]ley|siddet|korku|olumsuz ornek|yas ve uzeri");
  private TextRecognizer r; private final Handler h = new Handler(Looper.getMainLooper()); private boolean zu;
  static boolean geht(Vid v) { return Build.VERSION.SDK_INT >= 24 && v.flaeche() != null; }
  void lies(Vid v, final Da da) {
    try {
      SurfaceView f = v.flaeche(); if (zu || Build.VERSION.SDK_INT < 24 || f == null || !f.getHolder().getSurface().isValid()) { da.was(FEHLER); return; }       final Bitmap b = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888);
      PixelCopy.request(f, b, e -> { if (zu || e != PixelCopy.SUCCESS) { b.recycle(); da.was(FEHLER); return; } lies(b, da); }, h);
    } catch (Throwable x) { android.util.Log.w("DiziTV", "Schrift: " + x); da.was(FEHLER); }
  }
  /** Liest ein fertiges Bild und gibt es danach frei. */
  void lies(final Bitmap b, final Da da) {
    if (zu) { b.recycle(); da.was(FEHLER); return; } try { if (r == null) r = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS); r.process(InputImage.fromBitmap(b, 0)).addOnSuccessListener(t -> { b.recycle(); da.was(zu ? FEHLER : deute(t)); }).addOnFailureListener(x -> { b.recycle(); android.util.Log.w("DiziTV", "Schrift: " + x); da.was(FEHLER); }); } catch (Throwable x) { android.util.Log.w("DiziTV", "Schrift: " + x); da.was(FEHLER); }
  }
  static String glatt(String s) { StringBuilder o = new StringBuilder(); for (char c : java.text.Normalizer.normalize(s.replace('\u0131', 'i').replace('\u0130', 'I'), java.text.Normalizer.Form.NFD).toCharArray()) if (Character.getType(c) != Character.NON_SPACING_MARK) o.append(c == '0' ? 'o' : Character.toLowerCase(c)); return o.toString(); }
  private static int deute(Text t) {
    boolean karte = false; for (Text.TextBlock k : t.getTextBlocks()) { String s = glatt(k.getText()).replace('\n', ' '); if (OZ.matcher(s).find()) { android.util.Log.i("DiziTV", "Schrift: Ozet"); return OZET; } if (!KA.matcher(s).find()) continue;
      // Nur als Vollbild: gross und in der Mitte, nicht das kleine Zeichen in der Ecke
      for (Text.Line l : k.getLines()) { Rect q = l.getBoundingBox(); if (q != null && KA.matcher(glatt(l.getText())).find() | s.startsWith("genel") && q.height() >= 20 && q.centerX() > 240 && q.centerX() < 720) karte = true; } }
    if (karte) android.util.Log.i("DiziTV", "Schrift: Hinweistafel"); return karte ? KARTE : NICHTS;
  }
  void zu() { zu = true; if (r != null) { try { r.close(); } catch (Throwable x) { } r = null; } }
}
