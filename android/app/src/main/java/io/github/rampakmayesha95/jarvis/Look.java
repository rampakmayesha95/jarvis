package io.github.rampakmayesha95.jarvis;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The same colours and sizes as the Core theme on the web. */
final class Look {
    static final int INK = 0xFFE6F0F5, SOFT = 0xFF8EA3B0, BLUE = 0xFF8ADCFF, PANEL = 0xFF0F181F, LINE = 0xFF1E2C36, BACK = 0xFF080E13;
    static final java.util.List<String> PAGES = java.util.Arrays.asList("Settings", "Reminders", "Focus", "Work mode", "Spectrum", "Listening", "Permissions", "Floating button", "Wallpaper", "Camera", "Hand control", "Takeover", "WhatsApp filter", "Gemini", "Its own ears", "Its own brain", "Voice", "What happened");
    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
    static GradientDrawable box(Context c, int fill, int line, float r) { GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(dp(c, r)); if (line != 0) g.setStroke(Math.max(1, dp(c, 1)), line); return g; }
    static TextView text(Context c, float size, int color) { TextView t = new TextView(c); t.setTextSize(size); t.setTextColor(color); return t; }
    static LinearLayout panel(Context c) { LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12)); l.setBackground(box(c, PANEL, LINE, 18)); return l; }
    static TextView button(Context c, String s, boolean main) {
        TextView t = text(c, 14, main ? 0xFF101010 : INK);
        t.setText(s); t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(c, 44)); t.setPadding(dp(c, 16), 0, dp(c, 16), 0); t.setClickable(true); t.setFocusable(true);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x338ADCFF), box(c, main ? BLUE : PANEL, main ? 0 : LINE, 10), null));
        t.setAccessibilityDelegate(new android.view.View.AccessibilityDelegate() { @Override public void onInitializeAccessibilityNodeInfo(android.view.View v, android.view.accessibility.AccessibilityNodeInfo n) { super.onInitializeAccessibilityNodeInfo(v, n); n.setClassName("android.widget.Button"); } });
        return t;
    }
}
