package io.github.rampakmayesha95.jarvis;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

/** Work mode: your work app and your hub side by side, and the focus timer running. */
final class Work {
    static String app(Context c) { return Mind.box(c).getString("workApp", ""); }
    static int minutes(Context c) { return Mind.box(c).getInt("workMinutes", 45); }
    static String label(Context c) { try { return c.getPackageManager().getApplicationInfo(app(c), 0).loadLabel(c.getPackageManager()).toString(); } catch (android.content.pm.PackageManager.NameNotFoundException e) { return ""; } }

    /** Starts it and gives back what to tell you. */
    static String start(Context c) {
        String p = app(c); Intent i = p.isEmpty() ? null : c.getPackageManager().getLaunchIntentForPackage(p);
        if (i == null) return p.isEmpty() ? "Choose your work app first. Open Jarvis, then Tablet tools, then Work mode." : "Your work app is gone. Choose another one in Tablet tools, under Work mode.";
        if (Focus.blocked(c).contains(p)) { SharedPreferences b = Mind.box(c); java.util.Set<String> s = Focus.blocked(c); s.remove(p); b.edit().putStringSet("distracting", s).commit(); } // or the focus timer would close it
        try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { return "Android didn't let me open it."; }
        new Handler(Looper.getMainLooper()).postDelayed(() -> Hub.open(c, "today", true), 900);
        Log.add("Work mode"); return Focus.start(c, minutes(c));
    }
}
