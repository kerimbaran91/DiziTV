package com.kerim.dizitv;
import android.content.Context; import android.view.*; import android.widget.FrameLayout;
/** Traegt die Seite: liegt wirklich vor der Oberflaeche (sonst laedt die Seite keinen Player), ist aber praktisch durchsichtig und laesst Beruehrungen durch. */
class Host extends FrameLayout {
  private boolean open;
  Host(Context c) { super(c); setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS); show(false); }
  void show(boolean on) { open = on; setAlpha(on ? 1f : 0.005f); setBackgroundColor(on ? 0xFF000000 : 0); setDescendantFocusability(on ? FOCUS_AFTER_DESCENDANTS : FOCUS_BLOCK_DESCENDANTS); }
  @Override public boolean onInterceptTouchEvent(MotionEvent e) { return !open; }
  @Override public boolean onTouchEvent(MotionEvent e) { return open; }
}
