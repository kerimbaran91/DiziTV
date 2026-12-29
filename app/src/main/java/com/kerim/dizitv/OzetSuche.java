package com.kerim.dizitv;
import android.graphics.Bitmap; import android.os.*; import android.view.TextureView; import android.widget.FrameLayout;
import androidx.media3.common.*; import androidx.media3.common.util.UnstableApi; import androidx.media3.datasource.*; import androidx.media3.exoplayer.*; import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import java.util.*;
/** Findet das Ende vom Ozet im Hintergrund: eigener stummer Leser ohne Ton, das laufende Video wird nicht angefasst. Jeder Fehler beendet nur die Suche. */
@UnstableApi class OzetSuche {
  interface Cb { void gefunden(int von, int bis); void nichts(boolean fehler, String grund); }
  private final MainActivity act; private final Bildtext bt; private Cb cb; private ExoPlayer p; private TextureView v; private final Handler h = new Handler(Looper.getMainLooper()); private final int ab; private final long t0 = SystemClock.elapsedRealtime();
  private int lo = -1, hi = -1, ziel, probe, schritt = 30000, runde, blick; private boolean gesucht, gemalt, liest, kontrolle, genau; private long tp; private long dauer;
  /** sicher: der Schriftzug wurde bei ab schon gelesen. Sonst wird erst nachgesehen, ob dort ueberhaupt ein Ozet beginnt. */
  OzetSuche(MainActivity a, Bildtext b, String url, int kind, Map<String,String> headers, int ab, boolean sicher, Cb c) {
    act = a; bt = b; cb = c; this.ab = ab; if (sicher) lo = ab; v = new TextureView(a); act.webHost.addView(v, new FrameLayout.LayoutParams(960, 540));
    Map<String,String> k = new HashMap<String,String>(headers); String ua = k.remove("User-Agent"); DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(8000).setReadTimeoutMs(10000).setDefaultRequestProperties(k); if (ua != null) http.setUserAgent(ua);
    p = new ExoPlayer.Builder(a, new DefaultRenderersFactory(a).setEnableDecoderFallback(true)).setMediaSourceFactory(new DefaultMediaSourceFactory(Vid.cookies(new DefaultDataSource.Factory(a, http)))).setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(1500, 2500, 100, 100).build()).setReleaseTimeoutMs(1000).build();
    p.setTrackSelectionParameters(p.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).setMaxVideoSize(1280, 720).build()); p.setVideoTextureView(v);
    p.addListener(new androidx.media3.common.Player.Listener() {
      @Override public void onPlaybackStateChanged(int s) { if (s == androidx.media3.common.Player.STATE_READY) { gesucht = true; pruefen(); } else if (s == androidx.media3.common.Player.STATE_ENDED) aus(true, "Ende erreicht"); }
      @Override public void onRenderedFirstFrame() { gemalt = true; pruefen(); }
      @Override public void onPlayerError(PlaybackException e) { aus(true, e.getErrorCodeName()); }
    });
    android.util.Log.i("DiziTV", "Ozet-Suche ab " + ab + (sicher ? "" : ", erst nachsehen")); ziel = sicher ? ab + schritt : ab + 3000; probe = ziel; genau = true; tp = t0; p.setMediaItem(Vid.item(url, kind), ziel); p.setPlayWhenReady(false); p.prepare(); h.postDelayed(zeit, 15000);
  }
  private final Runnable zeit = () -> aus(true, "zu langsam"), nimm = this::nehmen;
  private void pruefen() { if (gesucht && gemalt && !liest) { h.removeCallbacks(nimm); h.postDelayed(nimm, 120); } }
  private void geh(int ms, boolean genau) { if (cb == null) return; if (SystemClock.elapsedRealtime() - t0 > 90000) { aus(true, "zu langsam"); return; } dauer = p.getDuration(); if (dauer > 0 && ms > dauer - 10000) { aus(false, "bis zum Ende der Folge"); return; } ziel = ms; this.genau = genau; tp = SystemClock.elapsedRealtime(); gesucht = gemalt = false; p.setSeekParameters(genau ? SeekParameters.EXACT : SeekParameters.CLOSEST_SYNC); h.removeCallbacks(zeit); h.postDelayed(zeit, 12000); p.seekTo(ms); }
  private void nehmen() {
    if (cb == null || v == null || liest) return; Bitmap b = null; try { b = v.getBitmap(960, 540); } catch (Throwable e) { } if (b == null) { aus(true, "kein Bild"); return; } h.removeCallbacks(zeit); liest = true; runde++; final int hier = (int) p.getCurrentPosition();
    final long ms = SystemClock.elapsedRealtime() - tp; bt.lies(b, w -> { liest = false; if (cb == null) return; if (w == Bildtext.FEHLER) { aus(true, "Schrift nicht lesbar"); return; } boolean da = w == Bildtext.OZET; android.util.Log.i("DiziTV", "Ozet-Suche: " + hier + (da ? " ja" : " nein") + ", " + ms + " + " + (SystemClock.elapsedRealtime() - tp - ms) + " ms");
      if (lo < 0) { if (da) { lo = hier; weiter(); } else if (++blick < 3) geh(ab + (blick == 1 ? 6500 : 11000), true); else aus(false, "kein Ozet"); return; }
      if (kontrolle) { kontrolle = false; if (da) { lo = hier; hi = -1; schritt = 30000; weiter(); } else fertig(); return; }
      if (!genau && (hier <= lo || hi >= 0 && hier >= hi)) { geh(probe, true); return; } if (da) lo = Math.max(lo, hier); else hi = Math.max(lo + 1, hier); weiter(); });
  }
  private void fertig() { Cb c = cb; int bis = lo + 200; android.util.Log.i("DiziTV", "Ozet-Suche: bis " + bis + ", " + runde + " Bilder in " + (SystemClock.elapsedRealtime() - t0) + " ms"); stop(); c.gefunden(ab, bis); }
  /** Grob an schnell erreichbaren Stellen, erst zum Schluss auf die Sekunde. Am Ende ein Kontrollblick dahinter, falls der Schriftzug nur kurz nicht lesbar war. */
  private void weiter() {
    if (hi >= 0 && hi - lo <= 1200) { kontrolle = true; geh(schnell(hi + 9000, hi + 2500, Integer.MAX_VALUE), true); return; }
    if (hi < 0) { probe = lo + schritt; schritt = 60000; if (probe > ab + 25 * 60000) { aus(false, "Schriftzug hoert nicht auf"); return; } } else probe = (lo + hi) / 2;
    int z = schnell(probe, lo + 1000, hi < 0 ? Integer.MAX_VALUE : hi - 500); geh(z, z != probe || hi >= 0 && hi - lo < 12000);
  }
  /** Bei HLS beginnt jedes Stueck mit einem vollen Bild: dort ist das Bild sofort da. */
  private int schnell(int ms, int min, int max) {
    try { Object m = p.getCurrentManifest(); if (m instanceof androidx.media3.exoplayer.hls.HlsManifest) { int best = ms; long d = Long.MAX_VALUE; for (androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist.Segment s : ((androidx.media3.exoplayer.hls.HlsManifest) m).mediaPlaylist.segments) { int x = (int) (s.relativeStartTimeUs / 1000) + 40; if (x > min && x < max && Math.abs(x - ms) < d) { d = Math.abs(x - ms); best = x; } } if (d < 20000) return best; } } catch (Throwable e) { } return ms;
  }
  private void aus(boolean fehler, String grund) { Cb c = cb; if (c == null) return; android.util.Log.i("DiziTV", "Ozet-Suche ohne Ergebnis: " + grund + ", " + runde + " Bilder in " + (SystemClock.elapsedRealtime() - t0) + " ms"); stop(); c.nichts(fehler, grund); }
  void stop() { cb = null; h.removeCallbacksAndMessages(null); if (p != null) { final ExoPlayer x = p; p = null; x.release(); } if (v != null) { act.webHost.removeView(v); v = null; } }
}
