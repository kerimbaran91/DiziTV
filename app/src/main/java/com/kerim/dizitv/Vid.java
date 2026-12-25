package com.kerim.dizitv;
import android.content.Context; import android.net.Uri; import android.widget.FrameLayout;
import androidx.media3.common.*; import androidx.media3.common.util.UnstableApi; import androidx.media3.datasource.DefaultHttpDataSource; import androidx.media3.exoplayer.*; import androidx.media3.exoplayer.source.DefaultMediaSourceFactory; import androidx.media3.ui.PlayerView;
import java.util.*;
/** Bildflaeche mit ExoPlayer (wie in TiviTV): laedt und dekodiert im Hintergrund, die Bedienung bleibt frei. */
@UnstableApi class Vid extends FrameLayout {
  interface Cb { void ready(); void picture(); void buffering(boolean on); void error(String m); void ended(); }
  private final ExoPlayer p; private final PlayerView view; private Cb cb; private boolean ready;
  Vid(Context c, String url, Map<String,String> headers, int startMs, Cb callback) {
    super(c); cb = callback; setFocusable(false);
    view = new PlayerView(c); view.setUseController(false); view.setShutterBackgroundColor(0xFF000000); view.setFocusable(false); view.setClickable(false); view.setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS); addView(view, -1, -1);
    Map<String,String> h = new HashMap<String,String>(headers); String ua = h.remove("User-Agent");
    DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(10000).setReadTimeoutMs(15000).setDefaultRequestProperties(h); if (ua != null) http.setUserAgent(ua);
    p = new ExoPlayer.Builder(c, new DefaultRenderersFactory(c).setEnableDecoderFallback(true)).setMediaSourceFactory(new DefaultMediaSourceFactory(http))
      .setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(15000, 50000, 1000, 2500).build()).setReleaseTimeoutMs(1500).build();
    p.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true); view.setPlayer(p);
    p.addListener(new androidx.media3.common.Player.Listener() {
      @Override public void onPlaybackStateChanged(int s) { if (cb == null) return; if (s == androidx.media3.common.Player.STATE_READY) { if (!ready) { ready = true; cb.ready(); } if (cb != null) cb.buffering(false); } else if (s == androidx.media3.common.Player.STATE_BUFFERING && ready) cb.buffering(true); else if (s == androidx.media3.common.Player.STATE_ENDED) cb.ended(); }
      @Override public void onRenderedFirstFrame() { if (cb != null) cb.picture(); }
      @Override public void onPlayerError(PlaybackException e) { if (cb != null) cb.error(e.getErrorCodeName() + (e.getCause() == null ? "" : " / " + e.getCause().getClass().getSimpleName() + " " + e.getCause().getMessage())); }
    });
    MediaItem.Builder b = new MediaItem.Builder().setUri(Uri.parse(url)); if (Hls.kind(url) == 1) b.setMimeType(MimeTypes.APPLICATION_M3U8); p.setMediaItem(b.build(), Math.max(0, startMs)); p.setPlayWhenReady(true); p.prepare();
  }
  boolean isPlaying() { return p.getPlayWhenReady() && p.getPlaybackState() != androidx.media3.common.Player.STATE_ENDED; }
  void pause() { p.setPlayWhenReady(false); } void start() { p.setPlayWhenReady(true); }
  int getCurrentPosition() { return (int) p.getCurrentPosition(); } int getDuration() { long d = p.getDuration(); return d == C.TIME_UNSET ? 0 : (int) d; }
  void seekTo(int ms) { p.seekTo(ms); }
  void stopPlayback() { cb = null; view.setPlayer(null); p.release(); }
}
