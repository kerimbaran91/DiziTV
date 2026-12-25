package com.kerim.dizitv;
import android.content.Context; import android.net.Uri; import android.widget.FrameLayout;
import androidx.media3.common.*; import androidx.media3.common.util.UnstableApi; import androidx.media3.datasource.*; import androidx.media3.exoplayer.*; import androidx.media3.exoplayer.source.DefaultMediaSourceFactory; import androidx.media3.ui.PlayerView;
import java.util.*;
/** Bildflaeche mit ExoPlayer (wie in TiviTV): laedt und dekodiert im Hintergrund, die Bedienung bleibt frei. */
@UnstableApi class Vid extends Bild {
  static String text(int c) { return (c == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED || c == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED || c == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ? "Dieses Ger\u00e4t kann das Videoformat nicht wiedergeben.\n" : c == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ? "Die Aufl\u00f6sung ist f\u00fcr dieses Ger\u00e4t zu hoch.\n" : c == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ? "Der Server gibt das Video nicht (mehr) frei.\n" : c >= 6000 && c < 7000 ? "Das Video ist kopiergesch\u00fctzt (DRM).\n" : c >= 2000 && c < 3000 ? "Verbindungsproblem.\n" : ""); }
  private volatile long moved = android.os.SystemClock.elapsedRealtime(); private volatile boolean started;
  /** So lange kam vom Server nichts mehr (ms). */
  long silent() { return android.os.SystemClock.elapsedRealtime() - moved; }
  private final ExoPlayer p; private final PlayerView view; private Cb cb; private boolean ready;
  Vid(Context c, String url, int kind, Map<String,String> headers, int startMs, boolean site, Cb callback) {
    super(c); cb = callback; setFocusable(false);
    view = new PlayerView(c); view.setUseController(false); view.setShutterBackgroundColor(0xFF000000); view.setFocusable(false); view.setClickable(false); view.setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS); addView(view, -1, -1);
    Map<String,String> h = new HashMap<String,String>(headers); String ua = h.remove("User-Agent");
    DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(10000).setReadTimeoutMs(15000).setDefaultRequestProperties(h); if (ua != null) http.setUserAgent(ua);
    DataSource.Factory src = http; if (site) src = new ResolvingDataSource.Factory(http, d -> { String k = d.uri.toString(); String v = k.startsWith("http") ? android.webkit.CookieManager.getInstance().getCookie(k) : null; return v == null ? d : d.withAdditionalHeaders(Collections.singletonMap("Cookie", v)); }); // Cookies je Adresse, wie im Browser
    if (site) http.setConnectTimeoutMs(8000).setTransferListener(new TransferListener() { public void onTransferInitializing(DataSource s, DataSpec d, boolean n) { } public void onTransferStart(DataSource s, DataSpec d, boolean n) { moved = android.os.SystemClock.elapsedRealtime(); } public void onBytesTransferred(DataSource s, DataSpec d, boolean n, int b) { moved = android.os.SystemClock.elapsedRealtime(); } public void onTransferEnd(DataSource s, DataSpec d, boolean n) { } });
    DefaultMediaSourceFactory msf = new DefaultMediaSourceFactory(src);
    // Abgelehnte Anfragen (4xx) nicht wiederholen, vor dem Start hoechstens ein zweiter Versuch: danach uebernimmt der Player der Webseite
    if (site) msf.setLoadErrorHandlingPolicy(new androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy() { @Override public long getRetryDelayMsFor(LoadErrorInfo i) { if (i.exception instanceof HttpDataSource.InvalidResponseCodeException && ((HttpDataSource.InvalidResponseCodeException) i.exception).responseCode / 100 == 4) return C.TIME_UNSET; return started ? super.getRetryDelayMsFor(i) : i.errorCount > 1 ? C.TIME_UNSET : 200; } @Override public int getMinimumLoadableRetryCount(int t) { return started ? 6 : 1; } });
    p = new ExoPlayer.Builder(c, new DefaultRenderersFactory(c).setEnableDecoderFallback(true)).setMediaSourceFactory(msf)
      .setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(15000, 50000, site ? 600 : 1000, 2500).build()).setReleaseTimeoutMs(1500).build();
    p.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true); view.setPlayer(p);
    p.addListener(new androidx.media3.common.Player.Listener() {
      @Override public void onPlaybackStateChanged(int s) { if (cb == null) return; if (s == androidx.media3.common.Player.STATE_READY) { if (!ready) { ready = started = true; cb.ready(); } if (cb != null) cb.buffering(false); } else if (s == androidx.media3.common.Player.STATE_BUFFERING && ready) cb.buffering(true); else if (s == androidx.media3.common.Player.STATE_ENDED) cb.ended(); }
      @Override public void onTracksChanged(Tracks t) { if (site && cb != null && t.containsType(C.TRACK_TYPE_VIDEO) && !t.isTypeSupported(C.TRACK_TYPE_VIDEO, true)) cb.error("Dieses Ger\u00e4t kann das Videoformat nicht wiedergeben."); }
      @Override public void onRenderedFirstFrame() { if (cb != null) cb.picture(); }
      @Override public void onPlayerError(PlaybackException e) { if (cb != null) { android.util.Log.w("DiziTV", "Player: " + e.getErrorCodeName(), e); String m = text(e.errorCode); cb.error((m.length() > 0 ? m : "Fehler beim Abspielen.\n") + "Technisch: " + e.getErrorCodeName().replace("ERROR_CODE_", "") + code(e)); } }
    });
    MediaItem.Builder b = new MediaItem.Builder().setUri(Uri.parse(url)); if (kind == Probe.HLS) b.setMimeType(MimeTypes.APPLICATION_M3U8); else if (kind == Probe.DASH) b.setMimeType(MimeTypes.APPLICATION_MPD); if (startMs > 0) p.setMediaItem(b.build(), startMs); else p.setMediaItem(b.build()); p.setPlayWhenReady(true); p.prepare();
  }
  private static String code(Throwable e) { for (Throwable t = e; t != null; t = t.getCause()) if (t instanceof HttpDataSource.InvalidResponseCodeException) return " HTTP " + ((HttpDataSource.InvalidResponseCodeException) t).responseCode; return ""; }
  boolean canSeek() { return p.isCurrentMediaItemSeekable() && getDuration() > 0; }
  boolean isLive() { return p.isCurrentMediaItemLive(); }
  boolean isPlaying() { return p.getPlayWhenReady() && p.getPlaybackState() != androidx.media3.common.Player.STATE_ENDED; }
  void pause() { p.setPlayWhenReady(false); } void start() { p.setPlayWhenReady(true); }
  int getCurrentPosition() { return (int) p.getCurrentPosition(); } int getDuration() { long d = p.getDuration(); return d == C.TIME_UNSET ? 0 : (int) d; }
  void seekTo(int ms) { p.seekTo(ms); }
  void stopPlayback() { cb = null; view.setPlayer(null); p.release(); }
}
