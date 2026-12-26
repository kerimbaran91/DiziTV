package com.kerim.dizitv;
import android.graphics.*; import android.net.Uri; import android.view.TextureView; import android.widget.FrameLayout;
import androidx.media3.common.*; import androidx.media3.common.util.UnstableApi; import androidx.media3.datasource.*; import androidx.media3.exoplayer.*; import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import java.util.*;
/** Holt ein einzelnes Bild aus einem Video: stumm, kleine Aufloesung, bei etwa 10 % der Laufzeit. Schwarze oder einfarbige Stellen werden uebersprungen. */
@UnstableApi class Standbild {
  interface Cb { void on(Bitmap b, String wie); }
  private static final float[] STELLEN = {0.10f, 0.16f, 0.24f, 0.35f, 0.5f};
  private ExoPlayer p; private TextureView v; private final MainActivity act; private Cb cb; private int i = -1; private boolean gesucht, gemalt; private Bitmap beste; private int note;
  Standbild(MainActivity a, String url, int kind, Map<String,String> headers, Cb c) {
    act = a; cb = c; v = new TextureView(a); act.webHost.addView(v, new FrameLayout.LayoutParams(480, 270)); Map<String,String> h = new HashMap<String,String>(headers); String ua = h.remove("User-Agent"); DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(8000).setReadTimeoutMs(10000).setDefaultRequestProperties(h); if (ua != null) http.setUserAgent(ua);
    p = new ExoPlayer.Builder(a, new DefaultRenderersFactory(a).setEnableDecoderFallback(true)).setMediaSourceFactory(new DefaultMediaSourceFactory(Vid.cookies(new DefaultDataSource.Factory(a, http)))).setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(1500, 3000, 200, 200).build()).setReleaseTimeoutMs(1000).build();
    p.setTrackSelectionParameters(p.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).setMaxVideoSize(960, 540).build()); p.setVideoTextureView(v);
    p.addListener(new androidx.media3.common.Player.Listener() {
      @Override public void onVideoSizeChanged(VideoSize s) { if (s.width > 0 && s.height > 0 && v != null) v.setLayoutParams(new FrameLayout.LayoutParams(480, Math.max(2, Math.round(480 * s.height / (s.width * s.pixelWidthHeightRatio))))); }
      @Override public void onPlaybackStateChanged(int s) { if (cb == null || s != androidx.media3.common.Player.STATE_READY) return; if (i < 0) { long d = p.getDuration(); if (p.isCurrentMediaItemLive() && p.isCurrentMediaItemDynamic() || d == C.TIME_UNSET || d < 4000) { ende(null, "Livestream oder ohne Laufzeit"); return; } weiter(); } else { gesucht = true; pruefen(); } }
      @Override public void onRenderedFirstFrame() { if (i >= 0) { gemalt = true; pruefen(); } }
      @Override public void onPlayerError(PlaybackException e) { ende(beste, e.errorCode >= 6000 && e.errorCode < 7000 ? "kopiergeschuetzt" : e.getErrorCodeName()); }
    });
    p.setMediaItem(Vid.item(url, kind)); p.setPlayWhenReady(false); p.prepare(); Net.UI.postDelayed(zeit, 30000);
  }
  private final Runnable zeit = () -> ende(beste, beste != null ? "Standbild" : "Video antwortet nicht"), nimm = this::nehmen, notfalls = this::nehmen;
  private void weiter() { if (cb == null) return; if (++i >= STELLEN.length) { ende(beste, beste != null ? "Standbild" : "nur schwarze Bilder"); return; } gesucht = gemalt = false; p.seekTo((long) (p.getDuration() * STELLEN[i])); Net.UI.removeCallbacks(notfalls); Net.UI.postDelayed(notfalls, 9000); }
  private void pruefen() { if (gesucht && gemalt) { Net.UI.removeCallbacks(nimm); Net.UI.postDelayed(nimm, 250); } }
  private void nehmen() { Net.UI.removeCallbacks(nimm); Net.UI.removeCallbacks(notfalls); if (cb == null || v == null) return; Bitmap b = null; try { b = v.getBitmap(480, Math.max(2, v.getHeight() * 480 / Math.max(1, v.getWidth()))); } catch (Throwable e) { } int n = b == null ? 0 : guete(b); if (n > note) { note = n; beste = b; } if (n >= 30) ende(b, "Standbild bei " + Math.round(STELLEN[i] * 100) + " %"); else weiter(); }
  /** 0 = schwarz, weiss oder einfarbig; sonst je mehr Kontrast, desto hoeher. */
  static int guete(Bitmap b) { Bitmap k = Bitmap.createScaledBitmap(b, 32, 18, true); int[] x = new int[576]; k.getPixels(x, 0, 32, 0, 0, 32, 18); double s = 0, q = 0; for (int c : x) { double l = Color.red(c) * 0.3 + Color.green(c) * 0.59 + Color.blue(c) * 0.11; s += l; q += l * l; } s /= 576; double a = Math.sqrt(Math.max(0, q / 576 - s * s)); return s < 14 || s > 246 || a < 7 ? 0 : (int) (a * 2) + (s > 35 ? 10 : 0); }
  private void ende(Bitmap b, String wie) { Cb c = cb; if (c == null) return; cb = null; c.on(b, wie); }
  void stop() { cb = null; Net.UI.removeCallbacks(zeit); Net.UI.removeCallbacks(nimm); Net.UI.removeCallbacks(notfalls); if (p != null) { p.release(); p = null; } if (v != null) { act.webHost.removeView(v); v = null; } }
}
