package io.github.rampakmayesha95.jarvis;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Puts buttons next to each other and starts a new line when they don't fit. */
final class Flow extends ViewGroup {
    private final int gap;
    Flow(Context c) { super(c); gap = Look.dp(c, 8); }
    @Override protected void onMeasure(int w, int h) { int max = MeasureSpec.getSize(w); measureChildren(MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)); setMeasuredDimension(max, place(max, false)); }
    @Override protected void onLayout(boolean c, int l, int t, int r, int b) { place(r - l, true); }
    private int place(int max, boolean put) { int x = 0, y = 0, tall = 0; for (int i = 0; i < getChildCount(); i++) { View v = getChildAt(i); int w = v.getMeasuredWidth(), h = v.getMeasuredHeight(); if (x > 0 && x + w > max) { x = 0; y += tall + gap; tall = 0; } if (put) v.layout(x, y, x + w, y + h); x += w + gap; tall = Math.max(tall, h); } return y + tall; }
}
