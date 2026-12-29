package com.kerim.dizitv;
import android.content.Context; import androidx.media3.common.*; import androidx.media3.common.util.UnstableApi; import androidx.media3.datasource.*; import androidx.media3.exoplayer.*; import androidx.media3.exoplayer.audio.*; import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import java.nio.ByteBuffer; import java.util.*;
/** Vorauslauschen: liest nur den Ton derselben Quelle bis zu 30 Sekunden im Voraus, ohne ihn abzuspielen. Eigener kleiner Leser, das Video bleibt unberuehrt. Jeder Fehler beendet nur das Lauschen. */
@UnstableApi class Voraus {
  static final int VORSPRUNG = 30000, GRENZE = 20 * 60000;
  private ExoPlayer p; private final IntroScan.Fluss fluss; private volatile int video; private volatile boolean halt; private volatile long stand; private int ab; private long sprung, neuT; private int alt; private long altT;
  Voraus(Context c, String url, int kind, Map<String,String> headers, int ms, IntroScan scan) {
    ab = ms; stand = ms; alt = video = ms; altT = sprung = neuT = android.os.SystemClock.elapsedRealtime(); fluss = scan.vorausFluss();
    Map<String,String> h = new HashMap<String,String>(headers); String ua = h.remove("User-Agent"); DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(8000).setReadTimeoutMs(15000).setDefaultRequestProperties(h); if (ua != null) http.setUserAgent(ua);
    DefaultRenderersFactory r = new DefaultRenderersFactory(c) {
      @Override protected AudioSink buildAudioSink(Context x, boolean f, boolean q) { AudioSink s = super.buildAudioSink(x, false, false); return s == null ? null : new Stumm(s); }
      @Override protected void buildVideoRenderers(Context x, int m, androidx.media3.exoplayer.mediacodec.MediaCodecSelector s, boolean f, android.os.Handler e, androidx.media3.exoplayer.video.VideoRendererEventListener l, long j, ArrayList<Renderer> o) { }
    };
    p = new ExoPlayer.Builder(c, r.setEnableDecoderFallback(true)).setMediaSourceFactory(new DefaultMediaSourceFactory(Vid.cookies(new DefaultDataSource.Factory(c, http)))).setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(4000, 10000, 100, 100).build()).setReleaseTimeoutMs(500).build();
    p.addListener(new androidx.media3.common.Player.Listener() { @Override public void onPlayerError(PlaybackException e) { android.util.Log.w("DiziTV", "Vorauslauschen aus: " + e.getErrorCodeName()); ende(); } });
    p.setMediaItem(Vid.item(url, kind), ms); p.setPlayWhenReady(true); p.prepare(); android.util.Log.i("DiziTV", "Vorauslauschen ab " + ms);
  }
  /** Regelmaessig mit dem Stand des Videos. false = fertig oder aufgegeben. */
  boolean tick(int ms, long puffer, boolean laedt, boolean laeuft) {
    if (p == null) return false; long t = android.os.SystemClock.elapsedRealtime(); if (Math.abs(ms - alt - (laeuft ? t - altT : 0)) > 2500) sprung = t; alt = ms; altT = t;
    // Video stockt, ohne dass gespult wurde: Internet oder Geraet zu langsam
    if (laedt && t - sprung > 8000) { android.util.Log.i("DiziTV", "Vorauslauschen aus: Video hat Vorrang"); ende(); return false; }
    halt = laedt || puffer < 5000 && t - sprung > 15000; video = ms; long s = stand; if (s > GRENZE || ms > GRENZE) { android.util.Log.i("DiziTV", "Vorauslauschen fertig, nichts gefunden"); ende(); return false; }
    // Erst laden lassen: nach einem Neubeginn 8 Sekunden Zeit zum Aufholen, ausser es wurde wieder gespult
    if ((ms > s + 1500 || ms < ab - 1500) && (t - neuT > 8000 || sprung > neuT)) { neuT = t; ab = Math.max(0, ms - 1000); stand = ab; fluss.sprung(); p.seekTo(ab); android.util.Log.i("DiziTV", "Vorauslauschen neu ab " + ab); } return true;
  }
  void ende() { ExoPlayer x = p; p = null; if (x != null) x.release(); }
  /** Nimmt den Ton sofort an und spielt ihn nicht. Ist der Vorsprung gross genug, wartet er. */
  private class Stumm extends ForwardingAudioSink {
    private long pos = C.TIME_UNSET, versatz = C.TIME_UNSET; private boolean ende; private int hz = 48000, breit = 4;
    Stumm(AudioSink s) { super(s); }
    @Override public boolean supportsFormat(Format f) { return getFormatSupport(f) != AudioSink.SINK_FORMAT_UNSUPPORTED; }
    @Override public int getFormatSupport(Format f) { return MimeTypes.AUDIO_RAW.equals(f.sampleMimeType) && f.pcmEncoding == C.ENCODING_PCM_16BIT ? AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY : AudioSink.SINK_FORMAT_UNSUPPORTED; }
    @Override public void configure(Format f, int size, int[] map) { fluss.format(f); hz = f.sampleRate; breit = Math.max(2, f.channelCount * 2); }
    @Override public void setOutputStreamOffsetUs(long us) { versatz = us; fluss.versatz = us; }
    @Override public boolean handleBuffer(ByteBuffer b, long us, int units) { long ms = (us - (versatz != C.TIME_UNSET ? versatz : us >= 1000000000000L ? 1000000000000L : 0)) / 1000; if (halt || ms > video + VORSPRUNG || fluss.voll()) return false; fluss.hoere(b, us); pos = us + b.remaining() / breit * 1000000L / hz; stand = ms; b.position(b.limit()); return true; }
    @Override public long getCurrentPositionUs(boolean s) { return pos == C.TIME_UNSET ? AudioSink.CURRENT_POSITION_NOT_SET : pos; }
    @Override public void play() { } @Override public void pause() { } @Override public void handleDiscontinuity() { } @Override public void playToEndOfStream() { ende = true; } @Override public boolean isEnded() { return ende; } @Override public boolean hasPendingData() { return !ende && pos != C.TIME_UNSET; }
    @Override public void flush() { pos = C.TIME_UNSET; ende = false; fluss.sprung(); } @Override public void reset() { flush(); }
  }
}
