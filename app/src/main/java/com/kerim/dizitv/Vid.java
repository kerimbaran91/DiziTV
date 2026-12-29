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
  Vid(Context c, String url, int kind, Map<String,String> headers, int startMs, boolean site, final int need, String au, int akind, Map<String,String> ahead, String cap, IntroScan hoerer, Cb callback) {
    super(c); web = site; cb = callback; setFocusable(false); bildUrl = url; bildArt = kind; bildKopf = new HashMap<String,String>(headers); if (hoerer != null) { boolean g = au.length() > 0; tonUrl = g ? au : url; tonArt = g ? akind : kind; tonKopf = new HashMap<String,String>(g ? ahead : headers); }
    view = new PlayerView(c); view.setUseController(false); view.setShutterBackgroundColor(0xFF000000); view.setFocusable(false); view.setClickable(false); view.setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS); addView(view, -1, -1);
    Map<String,String> h = new HashMap<String,String>(headers); String ua = h.remove("User-Agent");
    TransferListener flow = new TransferListener() { public void onTransferInitializing(DataSource s, DataSpec d, boolean n) { } public void onTransferStart(DataSource s, DataSpec d, boolean n) { moved = android.os.SystemClock.elapsedRealtime(); } public void onBytesTransferred(DataSource s, DataSpec d, boolean n, int b) { moved = android.os.SystemClock.elapsedRealtime(); } public void onTransferEnd(DataSource s, DataSpec d, boolean n) { } };
    DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(10000).setReadTimeoutMs(15000).setDefaultRequestProperties(h); if (ua != null) http.setUserAgent(ua);
    DataSource.Factory src = http; if (site) src = cookies(new DefaultDataSource.Factory(c, http));
    if (site) http.setConnectTimeoutMs(8000).setTransferListener(flow);
    DefaultMediaSourceFactory msf = new DefaultMediaSourceFactory(src);
    // Abgelehnte Anfragen (4xx) nicht wiederholen, vor dem Start hoechstens ein zweiter Versuch: danach uebernimmt der Player der Webseite
    if (site) msf.setLoadErrorHandlingPolicy(new androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy() { @Override public long getRetryDelayMsFor(LoadErrorInfo i) { if (i.exception instanceof HttpDataSource.InvalidResponseCodeException && ((HttpDataSource.InvalidResponseCodeException) i.exception).responseCode / 100 == 4) return C.TIME_UNSET; return started ? super.getRetryDelayMsFor(i) : i.errorCount > 1 ? C.TIME_UNSET : 200; } @Override public int getMinimumLoadableRetryCount(int t) { return started ? 6 : 1; } });
    p = new ExoPlayer.Builder(c, (hoerer == null ? new DefaultRenderersFactory(c) : hoerer.renderer(c)).setEnableDecoderFallback(true)).setMediaSourceFactory(msf)
      .setBandwidthMeter(site ? new androidx.media3.exoplayer.upstream.DefaultBandwidthMeter.Builder(c).setInitialBitrateEstimate(8000000).build() : androidx.media3.exoplayer.upstream.DefaultBandwidthMeter.getSingletonInstance(c)).setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(15000, 50000, site ? 600 : 1000, 2500).build()).setReleaseTimeoutMs(1500).build();
    // Gewaehlte Aufloesung ist die Obergrenze; darunter wird nur bei langsamem Internet geschaltet
    if (site && cap.matches("\\d+x\\d+")) { int w = Integer.parseInt(cap.split("x")[0]), g = Integer.parseInt(cap.split("x")[1]); p.setTrackSelectionParameters(p.getTrackSelectionParameters().buildUpon().setMaxVideoSize(w + 16, Math.max(g, w) + 16).build()); }
    p.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true); view.setPlayer(p);
    p.addListener(new androidx.media3.common.Player.Listener() {
      @Override public void onPlaybackStateChanged(int s) { if (cb == null) return; if (s == androidx.media3.common.Player.STATE_READY) { if (need == 3 && (tracks() & 2) == 0) { cb.error("Es kommt nur Bild, kein Ton."); return; } if (need == 3 && (tracks() & 1) == 0) { cb.error("Es kommt nur Ton, kein Bild."); return; } if (!ready) { ready = started = true; cb.ready(); } if (cb != null) cb.buffering(false); } else if (s == androidx.media3.common.Player.STATE_BUFFERING && ready) cb.buffering(true); else if (s == androidx.media3.common.Player.STATE_ENDED) cb.ended(); }
      // Liste ohne Endmarke, aber kein Livestream: vorne beginnen statt am Ende
      private boolean front; @Override public void onTimelineChanged(Timeline t, int r) { if (site && startMs <= 0 && !front && !t.isEmpty() && p.isCurrentMediaItemLive() && !t.getWindow(p.getCurrentMediaItemIndex(), new Timeline.Window()).isPlaceholder) { front = true; if (!isLive()) p.seekTo(0); } }
      @Override public void onTracksChanged(Tracks t) { if (site && cb != null && t.containsType(C.TRACK_TYPE_VIDEO) && !t.isTypeSupported(C.TRACK_TYPE_VIDEO, true)) cb.error("Dieses Ger\u00e4t kann das Videoformat nicht wiedergeben."); }
      @Override public void onRenderedFirstFrame() { Runnable r = beimBild; if (r != null) { beimBild = null; r.run(); } if (cb != null) cb.picture(); }
      @Override public void onPlayerError(PlaybackException e) { if (cb != null) { android.util.Log.w("DiziTV", "Player: " + e.getErrorCodeName(), e); String m = text(e.errorCode); cb.error((m.length() > 0 ? m : "Fehler beim Abspielen.\n") + "Technisch: " + e.getErrorCodeName().replace("ERROR_CODE_", "") + code(e)); } }
    });
    MediaItem.Builder b = new MediaItem.Builder().setUri(Uri.parse(url)); if (kind == Probe.HLS) b.setMimeType(MimeTypes.APPLICATION_M3U8); else if (kind == Probe.DASH) b.setMimeType(MimeTypes.APPLICATION_MPD); if (startMs > 0) p.setMediaItem(b.build(), startMs); else p.setMediaItem(b.build());     if (au.length() > 0) { // Bild und Ton kommen getrennt: zusammen abspielen
      Map<String,String> ah = new HashMap<String,String>(ahead); String aa = ah.remove("User-Agent"); DefaultHttpDataSource.Factory h2 = new DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(8000).setReadTimeoutMs(15000).setDefaultRequestProperties(ah).setTransferListener(flow); if (aa != null) h2.setUserAgent(aa);
      androidx.media3.exoplayer.source.MediaSource v2 = msf.createMediaSource(b.build()), a2 = new DefaultMediaSourceFactory(cookies(h2)).createMediaSource(item(au, akind)); androidx.media3.exoplayer.source.MediaSource m = new androidx.media3.exoplayer.source.MergingMediaSource(true, true, v2, a2); if (startMs > 0) p.setMediaSource(m, startMs); else p.setMediaSource(m); }
    if (hoerer != null) p.addAnalyticsListener(new androidx.media3.exoplayer.analytics.AnalyticsListener() { @Override public void onDroppedVideoFrames(EventTime e, int n, long ms) { android.util.Log.i("DiziTV", "Ausgelassene Bilder: " + n + " in " + ms + " ms"); } });
    p.setPlayWhenReady(true); p.prepare();
  }
  /** Cookies je Adresse, wie im Browser. */
  static DataSource.Factory cookies(DataSource.Factory f) { return new ResolvingDataSource.Factory(f, d -> { String k = d.uri.toString(); String v = k.startsWith("http") ? android.webkit.CookieManager.getInstance().getCookie(k) : null; return v == null ? d : d.withAdditionalHeaders(Collections.singletonMap("Cookie", v)); }); }
  static MediaItem item(String u, int kind) { MediaItem.Builder b = new MediaItem.Builder().setUri(Uri.parse(u)); if (kind == Probe.HLS) b.setMimeType(MimeTypes.APPLICATION_M3U8); else if (kind == Probe.DASH) b.setMimeType(MimeTypes.APPLICATION_MPD); return b.build(); }
  /** Spuren einer Quelle lesen, ohne sie abzuspielen: {Bild/Ton, Breite, Hoehe}. Laeuft nicht auf dem Hauptthread. */
  static int[] look(Context c, String u, int kind, Map<String,String> headers) throws Exception {
    Map<String,String> h = new HashMap<String,String>(headers); String ua = h.remove("User-Agent"); DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(6000).setReadTimeoutMs(6000).setDefaultRequestProperties(h); if (ua != null) http.setUserAgent(ua);
    androidx.media3.exoplayer.source.TrackGroupArray g = androidx.media3.exoplayer.MetadataRetriever.retrieveMetadata(new DefaultMediaSourceFactory(cookies(new DefaultDataSource.Factory(c, http))), item(u, kind)).get(12, java.util.concurrent.TimeUnit.SECONDS); int[] r = new int[3];
    for (int i = 0; i < g.length; i++) for (int j = 0; j < g.get(i).length; j++) { Format f = g.get(i).getFormat(j); int t = g.get(i).type; if (t == C.TRACK_TYPE_VIDEO || MimeTypes.getVideoMediaMimeType(f.codecs) != null) r[0] |= 1; if (t == C.TRACK_TYPE_AUDIO || MimeTypes.getAudioMediaMimeType(f.codecs) != null) r[0] |= 2; if (f.width * f.height > r[1] * r[2]) { r[1] = f.width; r[2] = f.height; } } return r;
  }
  static final float GROSS = 1.34f; private int form;
  @Override void format(int f) { form = f; view.setResizeMode(f == 0 ? androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT : f == 3 ? androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL : androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM); int w = getWidth(), h = getHeight(); boolean g = f == 2 && w > 0; FrameLayout.LayoutParams o = (FrameLayout.LayoutParams) view.getLayoutParams(); int nw = g ? Math.round(w * GROSS) : -1, nh = g ? Math.round(h * GROSS) : -1; if (o.width != nw || o.height != nh) view.setLayoutParams(new FrameLayout.LayoutParams(nw, nh, android.view.Gravity.CENTER)); }
  @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); if (form == 2) post(() -> format(form)); }
  @Override List<Integer> heights() { TreeSet<Integer> r = new TreeSet<Integer>(Collections.reverseOrder()); for (Tracks.Group g : p.getCurrentTracks().getGroups()) if (g.getType() == C.TRACK_TYPE_VIDEO) for (int i = 0; i < g.length; i++) if (g.isTrackSupported(i) && g.getTrackFormat(i).height > 0) r.add(g.getTrackFormat(i).height); return new ArrayList<Integer>(r); }
  /** Gemerkte Qualitaet schon vor dem ersten Bild, damit nicht mitten im Start umgeschaltet wird. */
  void vorab(int h) { p.setTrackSelectionParameters(p.getTrackSelectionParameters().buildUpon().setMaxVideoSize(Integer.MAX_VALUE, h).build()); }
  @Override void quality(int h) {
    TrackSelectionParameters.Builder b = p.getTrackSelectionParameters().buildUpon().clearOverridesOfType(C.TRACK_TYPE_VIDEO); if (h <= 0) { p.setTrackSelectionParameters(b.clearVideoSizeConstraints().build()); return; }
    TrackGroup best = null; int at = 0, d = 1 << 30; long rate = -1; for (Tracks.Group g : p.getCurrentTracks().getGroups()) if (g.getType() == C.TRACK_TYPE_VIDEO) for (int i = 0; i < g.length; i++) { Format f = g.getTrackFormat(i); int x = Math.abs(f.height - h); if (!g.isTrackSupported(i) || f.height <= 0 || x > d || x == d && f.bitrate <= rate) continue; d = x; rate = f.bitrate; best = g.getMediaTrackGroup(); at = i; }
    if (best != null) p.setTrackSelectionParameters(b.clearVideoSizeConstraints().setOverrideForType(new TrackSelectionOverride(best, at)).build());
  }
  @Override String size() { VideoSize v = p.getVideoSize(); return v.width > 0 ? v.width + "x" + v.height : ""; }
  /** Nur beim Intro-Scan: Tonquelle zum Vorauslauschen. */ String tonUrl, bildUrl; int tonArt, bildArt; Map<String,String> bildKopf; Map<String,String> tonKopf;
  /** Einmalig, sobald nach dem Spulen das neue Bild da ist. */ Runnable beimBild;
  android.view.SurfaceView flaeche() { android.view.View x = view.getVideoSurfaceView(); return x instanceof android.view.SurfaceView ? (android.view.SurfaceView) x : null; }
  long puffer() { return p.getTotalBufferedDuration(); } boolean laedt() { return p.getPlaybackState() == androidx.media3.common.Player.STATE_BUFFERING; }
  int tracks() { Tracks t = p.getCurrentTracks(); return (t.isTypeSelected(C.TRACK_TYPE_VIDEO) ? 1 : 0) | (t.isTypeSelected(C.TRACK_TYPE_AUDIO) ? 2 : 0); }
  private static String code(Throwable e) { for (Throwable t = e; t != null; t = t.getCause()) if (t instanceof HttpDataSource.InvalidResponseCodeException) return " HTTP " + ((HttpDataSource.InvalidResponseCodeException) t).responseCode; return ""; }
  boolean canSeek() { return p.isCurrentMediaItemSeekable() && getDuration() > 0; }
  private final boolean web;
  /** Webseiten: eine lange Liste ohne Endmarke ist kein Livestream. */
  boolean isLive() { if (!p.isCurrentMediaItemLive()) return false; if (!web) return true; Timeline t = p.getCurrentTimeline(); if (t.isEmpty()) return true; Timeline.Window w = t.getWindow(p.getCurrentMediaItemIndex(), new Timeline.Window()); return w.windowStartTimeMs != C.TIME_UNSET || getDuration() < 180000; }
  boolean isPlaying() { return p.getPlayWhenReady() && p.getPlaybackState() != androidx.media3.common.Player.STATE_ENDED; }
  void pause() { p.setPlayWhenReady(false); } void start() { p.setPlayWhenReady(true); }
  int getCurrentPosition() { return (int) p.getCurrentPosition(); } int getDuration() { long d = p.getDuration(); return d == C.TIME_UNSET ? 0 : (int) d; }
  void seekTo(int ms) { p.seekTo(ms); }
  void stopPlayback() { cb = null; view.setPlayer(null); p.release(); }
}
