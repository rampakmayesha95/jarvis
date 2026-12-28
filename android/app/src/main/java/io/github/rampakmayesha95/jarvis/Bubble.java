package io.github.rampakmayesha95.jarvis;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The small core that floats over other apps. Tap it to talk, hold it for more, drag it anywhere. The microphone is only on while you talk. */
final class Bubble {
    private static CoreView core; private static LinearLayout menu; private static WindowManager.LayoutParams at;

    static boolean wanted(Context c) { return Mind.box(c).getBoolean("bubble", false) && Settings.canDrawOverlays(c); }
    private static WindowManager windows(Context c) { return c.getSystemService(WindowManager.class); }
    private static WindowManager.LayoutParams layout(int w, int h, int more) { return new WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | more, PixelFormat.TRANSLUCENT); }

    /** Shows or hides it, whichever fits now. It needs Hey Jarvis or Jarvis hands to stay alive, and makes room while Jarvis itself is on the screen. */
    static void fresh(Context from) {
        Context c = from.getApplicationContext(); boolean show = wanted(c) && (Hands.on != null || JarvisService.on != null) && (JarvisService.on == null || !JarvisService.on.busy());
        if (!show) hide(c); else if (core == null) show(c);
    }
    static void hide(Context c) { shut(c); if (core != null) try { windows(c).removeView(core); } catch (RuntimeException ignored) { } core = null; }
    private static void shut(Context c) { if (menu != null) try { windows(c).removeView(menu); } catch (RuntimeException ignored) { } menu = null; }

    @SuppressLint("ClickableViewAccessibility") // a tap also goes through performClick
    private static void show(Context c) {
        SharedPreferences b = Mind.box(c); int size = Look.dp(c, 52), slop = ViewConfiguration.get(c).getScaledTouchSlop(); Point s = new Point(); windows(c).getDefaultDisplay().getRealSize(s);
        CoreView v = new CoreView(c); v.setContentDescription("Talk to Jarvis. Hold for more"); android.graphics.drawable.GradientDrawable back = Look.box(c, 0xE60F181F, Look.LINE, 26); v.setBackground(back); v.setOnClickListener(x -> gate(c, Intent.ACTION_ASSIST)); v.setOnLongClickListener(x -> { menu(c); return true; });
        at = layout(size, size, 0); at.gravity = Gravity.TOP | Gravity.START; at.x = b.getBoolean("bubbleLeft", false) ? 0 : s.x - size; at.y = Math.min(s.y - size * 2, (int) (s.y * b.getFloat("bubbleY", .4f)));
        float[] from = new float[2]; int[] was = new int[2]; boolean[] moved = {false}, held = {false}; Runnable hold = () -> { held[0] = true; v.performLongClick(); };
        v.setOnTouchListener((x, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { from[0] = e.getRawX(); from[1] = e.getRawY(); was[0] = at.x; was[1] = at.y; moved[0] = held[0] = false; v.postDelayed(hold, ViewConfiguration.getLongPressTimeout()); }
            else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) { float dx = e.getRawX() - from[0], dy = e.getRawY() - from[1]; if (!held[0] && (moved[0] || Math.hypot(dx, dy) > slop)) { moved[0] = true; v.removeCallbacks(hold); shut(c); at.x = was[0] + (int) dx; at.y = Math.max(0, was[1] + (int) dy); move(c, v); } }
            else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                v.removeCallbacks(hold); Point now = new Point(); windows(c).getDefaultDisplay().getRealSize(now);
                if (moved[0]) { boolean left = at.x + size / 2 < now.x / 2; at.x = left ? 0 : now.x - size; at.y = Math.min(at.y, now.y - size); b.edit().putBoolean("bubbleLeft", left).putFloat("bubbleY", at.y / (float) now.y).apply(); move(c, v); } else if (!held[0] && e.getActionMasked() == MotionEvent.ACTION_UP) v.performClick();
            }
            return true;
        });
        try { windows(c).addView(v, at); core = v; } catch (RuntimeException e) { Log.add("Android didn't show the floating button"); }
    }
    private static void move(Context c, CoreView v) { try { windows(c).updateViewLayout(v, at); } catch (RuntimeException ignored) { } }

    private static void menu(Context c) {
        if (menu != null) { shut(c); return; }
        LinearLayout l = Look.panel(c); l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.START); int p = Look.dp(c, 6); l.setPadding(p, p, p, p);
        if (Hands.on != null) { item(c, l, "Explain my screen", () -> { if (Hands.on == null) return; Hands.on.clean(x -> { if (x.isEmpty()) { toast(c, "Android didn't give me a picture of this screen."); return; } Gate.shown = x; gate(c, Gate.EXPLAIN); }); }); item(c, l, "Make a task from it", () -> { String bad = Task.screen(c); if (!bad.isEmpty()) toast(c, bad); }); }
        if (Mind.box(c).getBoolean("eye", false)) item(c, l, "Look through the camera", () -> open(c, new Intent(c, Eye.class))); if (Mind.box(c).getBoolean("air", false)) item(c, l, Air.on == null ? "Hand control on" : "Hand control off", () -> gate(c, Gate.AIR)); item(c, l, "Work mode", () -> toast(c, Work.start(c))); item(c, l, "Open my hub", () -> Hub.open(c, "today"));
        item(c, l, "Hide this button", () -> { Mind.box(c).edit().putBoolean("bubble", false).apply(); hide(c); toast(c, "You can turn it on again in Jarvis"); });
        WindowManager.LayoutParams w = layout(-2, -2, WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH); boolean left = at.x == 0; w.gravity = Gravity.TOP | (left ? Gravity.START : Gravity.END); w.x = Look.dp(c, 60); w.y = Math.max(0, at.y - Look.dp(c, 60));
        l.setOnTouchListener((v, e) -> { if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) shut(c); return false; });
        try { windows(c).addView(l, w); menu = l; } catch (RuntimeException ignored) { }
    }
    private static void item(Context c, LinearLayout l, String s, Runnable r) { TextView t = Look.button(c, s, false); t.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x338ADCFF), null, Look.box(c, 0xFFFFFFFF, 0, 10))); t.setGravity(Gravity.CENTER_VERTICAL); t.setOnClickListener(v -> { shut(c); r.run(); }); l.addView(t, new LinearLayout.LayoutParams(-1, Look.dp(c, 46))); }
    private static void toast(Context c, String s) { android.widget.Toast.makeText(c, s, android.widget.Toast.LENGTH_LONG).show(); }
    private static void gate(Context c, String a) { open(c, new Intent(c, Gate.class).setAction(a)); }
    private static void open(Context c, Intent i) { try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { Log.add("Could not open that: " + e.getClass().getSimpleName()); } }
}
