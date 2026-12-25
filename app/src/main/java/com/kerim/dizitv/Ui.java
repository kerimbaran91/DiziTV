package com.kerim.dizitv;
import android.app.Dialog; import android.content.*; import android.content.res.ColorStateList; import android.graphics.*; import android.graphics.drawable.*; import android.text.TextUtils; import android.view.*; import android.widget.*;
/** Farben und Bausteine wie in TiviTV. */
class Ui {
  static final int BG = 0xFF131619, PANEL = 0xFF232629, PANEL2 = 0xFF333639, LINE = 0xFF313336, TXT = 0xFFFFFFFF, MUT = 0xFFA7A8A9, ACC = 0xFF2196F3, FOCUS = 0xFFE0E2E4, SEL = 0xFF272A2D, NAV = 0xFF36393B;
  static float D = 1; static int dp(float v) { return Math.round(v * D); }
  static final int F = android.R.attr.state_focused, P = android.R.attr.state_pressed, S = android.R.attr.state_selected;
  static GradientDrawable round(int c, float r) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(r)); return g; }
  static Drawable bg(int normal, int sel, float r) { StateListDrawable s = new StateListDrawable(); s.addState(new int[]{F}, round(FOCUS, r)); s.addState(new int[]{P}, round(FOCUS, r)); s.addState(new int[]{S}, round(sel, r)); s.addState(new int[]{}, round(normal, r)); return s; }
  static ColorStateList col(int normal, boolean sel) { return sel ? new ColorStateList(new int[][]{{F}, {P}, {S}, {}}, new int[]{0xFF000000, 0xFF000000, 0xFF000000, normal}) : new ColorStateList(new int[][]{{F}, {P}, {}}, new int[]{0xFF000000, 0xFF000000, normal}); }
  static TextView tv(Context c, String t, float size, int color, boolean bold, int lines) { TextView v = new TextView(c); v.setText(t); v.setTextSize(size); v.setTextColor(color); if (bold) v.setTypeface(Typeface.DEFAULT_BOLD); if (lines > 0) { v.setMaxLines(lines); v.setEllipsize(TextUtils.TruncateAt.END); } return v; }
  static TextView button(Context c, String t, View.OnClickListener l) { TextView v = tv(c, t, 15, TXT, false, 1); v.setTextColor(col(TXT, false)); v.setBackground(bg(SEL, NAV, 6)); v.setPadding(dp(16), dp(10), dp(16), dp(10)); v.setGravity(Gravity.CENTER_VERTICAL); v.setFocusable(true); v.setClickable(true); v.setOnClickListener(l); return v; }
  static LinearLayout box(Context c, boolean vertical) { LinearLayout l = new LinearLayout(c); l.setOrientation(vertical ? 1 : 0); return l; }
  static LinearLayout.LayoutParams lp(int w, int h, float weight, int l, int t, int r, int b) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight); p.setMargins(dp(l), dp(t), dp(r), dp(b)); return p; }
  static ProgressBar bar(Context c) { ProgressBar b = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal); LayerDrawable d = new LayerDrawable(new Drawable[]{new ColorDrawable(0x55FFFFFF), new ClipDrawable(new ColorDrawable(ACC), Gravity.LEFT, ClipDrawable.HORIZONTAL)}); d.setId(0, android.R.id.background); d.setId(1, android.R.id.progress); b.setProgressDrawable(d); b.setMax(1000); b.setFocusable(false); return b; }

  static class Card { LinearLayout root; ImageView img; TextView title, sub, check; ProgressBar bar; }
  static Card card(Context c, int w, int h, boolean grid) {
    Card k = new Card(); k.root = box(c, true); k.root.setBackground(bg(0, grid ? FOCUS : 0, 8)); k.root.setPadding(dp(6), dp(6), dp(6), dp(8));
    FrameLayout f = new FrameLayout(c); k.img = new ImageView(c); k.img.setScaleType(ImageView.ScaleType.CENTER_CROP); k.img.setBackground(round(PANEL2, 6)); k.img.setClipToOutline(true); f.addView(k.img, -1, -1);
    k.bar = bar(c); f.addView(k.bar, new FrameLayout.LayoutParams(-1, dp(4), Gravity.BOTTOM));
    k.check = tv(c, "\u2713", 15, TXT, true, 1); k.check.setBackground(round(0xAA000000, 10)); k.check.setPadding(dp(7), 0, dp(7), 0); FrameLayout.LayoutParams q = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.RIGHT); q.setMargins(0, dp(4), dp(4), 0); f.addView(k.check, q);
    k.root.addView(f, new LinearLayout.LayoutParams(w, h));
    k.title = tv(c, "", 14, TXT, true, 1); k.sub = tv(c, "", 12, MUT, false, 1); k.title.setTextColor(col(TXT, grid)); k.sub.setTextColor(col(MUT, grid)); k.title.setPadding(dp(2), dp(6), dp(2), 0); k.sub.setPadding(dp(2), dp(1), dp(2), 0);
    k.title.setDuplicateParentStateEnabled(true); k.sub.setDuplicateParentStateEnabled(true); k.root.addView(k.title, new LinearLayout.LayoutParams(w, -2)); k.root.addView(k.sub, new LinearLayout.LayoutParams(w, -2)); k.root.setTag(k); return k;
  }
  interface Pick { void on(int i); }
  /** Auswahl als Leiste am rechten Rand, wie in TiviTV. */
  static Dialog panel(Context c, String title, String msg, String[] items, final Pick pick) {
    final Dialog d = new Dialog(c, android.R.style.Theme_Material_NoActionBar); d.requestWindowFeature(Window.FEATURE_NO_TITLE); LinearLayout b = box(c, true); b.setBackgroundColor(PANEL);
    TextView t = tv(c, title, 20, TXT, true, 2); t.setBackgroundColor(PANEL2); t.setPadding(dp(24), dp(24), dp(24), dp(18)); b.addView(t, -1, -2);
    ScrollView sv = new ScrollView(c); sv.setFocusable(false); LinearLayout l = box(c, true); l.setPadding(dp(10), dp(10), dp(10), dp(10)); sv.addView(l); b.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
    if (msg != null) { TextView m = tv(c, msg, 14, MUT, false, 0); m.setPadding(dp(14), dp(6), dp(14), dp(14)); l.addView(m); }
    for (int i = 0; i < items.length; i++) { final int n = i; TextView v = button(c, items[i], new View.OnClickListener() { public void onClick(View x) { d.dismiss(); pick.on(n); } }); v.setBackground(bg(0, 0, 6)); v.setTextSize(16); v.setPadding(dp(14), dp(13), dp(14), dp(13)); l.addView(v, -1, -2); if (i == 0) v.requestFocus(); }
    d.setContentView(b); d.setCanceledOnTouchOutside(true); Window w = d.getWindow(); w.setBackgroundDrawable(new ColorDrawable(0)); w.setGravity(Gravity.RIGHT); w.setLayout(dp(340), -1); w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND | WindowManager.LayoutParams.FLAG_FULLSCREEN); w.setDimAmount(0.45f); d.show(); return d;
  }
  /** Breite Textansicht, mit der Fernbedienung scrollbar. */
  static void wide(Context c, String title, String msg, final Runnable clear) {
    final Dialog d = new Dialog(c, android.R.style.Theme_Material_NoActionBar); d.requestWindowFeature(Window.FEATURE_NO_TITLE); LinearLayout b = box(c, true); b.setBackgroundColor(BG); b.setPadding(dp(32), dp(20), dp(32), dp(12)); LinearLayout r = box(c, false); r.setGravity(Gravity.CENTER_VERTICAL); r.addView(tv(c, title, 20, TXT, true, 1), new LinearLayout.LayoutParams(0, -2, 1)); r.addView(button(c, "L\u00f6schen", v -> { d.dismiss(); clear.run(); }), lp(-2, -2, 0, 0, 0, 8, 0)); r.addView(button(c, "Zur\u00fcck", v -> d.dismiss())); b.addView(r);
    ScrollView s = new ScrollView(c); s.setFocusable(true); TextView m = tv(c, msg, 12, MUT, false, 0); m.setTypeface(Typeface.MONOSPACE); s.addView(m); b.addView(s, lp(-1, 0, 1, 0, 10, 0, 0)); d.setContentView(b); d.getWindow().setLayout(-1, -1); d.show(); s.requestFocus();
  }
  static Bitmap qr(String t, int n) { try { java.util.Map<com.google.zxing.EncodeHintType,Object> h = new java.util.HashMap<com.google.zxing.EncodeHintType,Object>(); h.put(com.google.zxing.EncodeHintType.MARGIN, 2); com.google.zxing.common.BitMatrix m = new com.google.zxing.qrcode.QRCodeWriter().encode(t, com.google.zxing.BarcodeFormat.QR_CODE, n, n, h); int[] p = new int[n * n]; for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) p[y * n + x] = m.get(x, y) ? 0xFF000000 : 0xFFFFFFFF; return Bitmap.createBitmap(p, n, n, Bitmap.Config.ARGB_8888); } catch (Exception e) { return null; } }
  static String time(int ms) { int s = ms / 1000; return s >= 3600 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(java.util.Locale.ROOT, "%02d:%02d", s / 60, s % 60); }
}
