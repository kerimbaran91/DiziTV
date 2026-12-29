package com.kerim.dizitv;
import android.graphics.Bitmap; import android.os.*; import android.view.TextureView; import android.widget.FrameLayout;
import androidx.media3.common.*; import androidx.media3.common.util.UnstableApi; import androidx.media3.datasource.*; import androidx.media3.exoplayer.*; import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import java.util.*;
/** Findet das Ende vom Ozet im Hintergrund: eigener stummer Leser ohne Ton, das laufende Video wird nicht angefasst. Jeder Fehler beendet nur die Suche. */
@UnstableApi class OzetSuche {
  interface Cb { void gefunden(int von, int bis); void nichts(boolean fehler, String grund); }
  private final MainActivity act; private final Bildtext bt; private Cb cb; private ExoPlayer p; private TextureView v; private final Handler h = new Handler(Looper.getMainLooper()); private final int ab; private final long t0 = SystemClock.elapsedRealtime();
  private int lo = -1, hi = -1, ziel, probe, schritt = 30000, runde, blick; private boolean gesucht, gemalt, zweite, liest; private long dauer;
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
    android.util.Log.i("DiziTV", "Ozet-Suche ab " + ab + (sicher ? "" : ", erst nachsehen")); ziel = sicher ? ab + schritt : ab + 3000; probe = ziel; p.setMediaItem(Vid.item(url, kind), ziel); p.setPlayWhenReady(false); p.prepare(); h.postDelayed(zeit, 15000);
  }
  private final Runnable zeit = () -> aus(true, "zu langsam"), nimm = this::nehmen;
  private void pruefen() { if (gesucht && gemalt && !liest) { h.removeCallbacks(nimm); h.postDelayed(nimm, 120); } }
  private void geh(int ms, boolean genau) { if (cb == null) return; if (SystemClock.elapsedRealtime() - t0 > 90000) { aus(true, "zu langsam"); return; } dauer = p.getDuration(); if (dauer > 0 && ms > dauer - 10000) { aus(false, "bis zum Ende der Folge"); return; } ziel = ms; gesucht = gemalt = false; p.setSeekParameters(genau ? SeekParameters.EXACT : SeekParameters.CLOSEST_SYNC); h.removeCallbacks(zeit); h.postDelayed(zeit, 12000); p.seekTo(ms); }
  private void nehmen() {
    if (cb == null || v == null || liest) return; Bitmap b = null; try { b = v.getBitmap(960, 540); } catch (Throwable e) { } if (b == null) { aus(true, "kein Bild"); return; } h.removeCallbacks(zeit); liest = true; runde++; final int hier = (int) p.getCurrentPosition();
    bt.lies(b, w -> { liest = false; if (cb == null) return; if (w == Bildtext.FEHLER) { aus(true, "Schrift nicht lesbar"); return; } boolean da = w == Bildtext.OZET;
      if (lo < 0) { if (da) { lo = hier; weiter(); } else if (++blick < 3) geh(ab + (blick == 1 ? 6500 : 11000), true); else aus(false, "kein Ozet"); return; }
      if (da) { if (hier > lo) lo = hier; if (hi >= 0 && lo >= hi) hi = -1; weiter(); } else if (!zweite) { zweite = true; geh(probe + 1100, true); } else { hi = Math.max(lo + 1, probe); weiter(); } });
  }
  private void weiter() {
    zweite = false; if (hi >= 0 && hi - lo <= 1200) { Cb c = cb; int von = ab, bis = lo + 200; android.util.Log.i("DiziTV", "Ozet-Suche: bis " + bis + ", " + runde + " Bilder in " + (SystemClock.elapsedRealtime() - t0) + " ms"); stop(); c.gefunden(von, bis); return; }
    if (hi < 0) { probe = lo + schritt; schritt = 60000; if (probe > ab + 25 * 60000) { aus(false, "Schriftzug hoert nicht auf"); return; } geh(probe, true); } else { probe = (lo + hi) / 2; geh(probe, true); }
  }
  private void aus(boolean fehler, String grund) { Cb c = cb; if (c == null) return; android.util.Log.i("DiziTV", "Ozet-Suche ohne Ergebnis: " + grund + ", " + runde + " Bilder in " + (SystemClock.elapsedRealtime() - t0) + " ms"); stop(); c.nichts(fehler, grund); }
  void stop() { cb = null; h.removeCallbacksAndMessages(null); if (p != null) { final ExoPlayer x = p; p = null; x.release(); } if (v != null) { act.webHost.removeView(v); v = null; } }
}
