package io.github.rampakmayesha95.jarvis;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import androidx.browser.customtabs.CustomTabColorSchemeParams;
import androidx.browser.customtabs.CustomTabsClient;
import androidx.browser.customtabs.CustomTabsIntent;
import androidx.browser.customtabs.CustomTabsServiceConnection;
import androidx.browser.customtabs.CustomTabsSession;
import androidx.browser.trusted.TrustedWebActivityIntentBuilder;
import java.util.function.Consumer;

/** Your hub, full screen inside the app. It runs in your browser's engine, so you stay signed in and it is always the newest version. */
final class Hub {
    static final String SITE = "https://rampakmayesha95.github.io/jarvis/";
    private static CustomTabsSession session;

    /** "?app" tells the hub it is inside the app, so it shows the tablet tools in its menu. */
    static Uri page(String hash) { return Uri.parse(SITE + "?app" + (hash.isEmpty() ? "" : "#" + hash)); }
    /** Opens the hub's task form with everything filled in. You press Add there, so it is saved with your own sign-in. */
    static String task(String title, String due) { return "add/" + Uri.encode(title) + (due.isEmpty() ? "" : "/" + Uri.encode(due)); }

    static void open(Context c, String hash) { open(c, hash, false); }
    static void open(Context c, String hash, boolean beside) {
        try { c.startActivity(MainActivity.to(c, hash).addFlags(beside ? Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT : 0)); } catch (RuntimeException e) { Log.add("Could not open the hub: " + e.getClass().getSimpleName()); }
    }

    /** Puts the hub on top of this activity, in the same window, and says if that worked. */
    static void show(Activity from, String hash, Consumer<Boolean> then) {
        Context c = from.getApplicationContext(); boolean[] did = {false};
        Runnable go = () -> { if (!did[0]) { did[0] = true; if (!from.isDestroyed()) then.accept(launch(from, hash)); } };
        String browser = CustomTabsClient.getPackageName(c, null);
        if (session != null || browser == null) { go.run(); return; }
        boolean asked; try {
            asked = CustomTabsClient.bindCustomTabsService(c, browser, new CustomTabsServiceConnection() {
                @Override public void onCustomTabsServiceConnected(ComponentName n, CustomTabsClient b) { b.warmup(0); session = b.newSession(null); go.run(); }
                @Override public void onServiceDisconnected(ComponentName n) { session = null; }
            });
        } catch (RuntimeException e) { asked = false; }
        if (asked) new Handler(Looper.getMainLooper()).postDelayed(go, 6000); else go.run();
    }

    private static boolean launch(Activity from, String hash) {
        CustomTabColorSchemeParams colours = new CustomTabColorSchemeParams.Builder().setToolbarColor(Look.BACK).setNavigationBarColor(Look.BACK).build(); Uri u = page(hash);
        try {
            Intent i;
            if (session != null) i = new TrustedWebActivityIntentBuilder(u).setDefaultColorSchemeParams(colours).build(session).getIntent(); // no address bar, once the browser has checked that the app and the site belong together
            else { i = new CustomTabsIntent.Builder().setShowTitle(false).setUrlBarHidingEnabled(true).setDefaultColorSchemeParams(colours).build().intent; i.setData(u); }
            from.startActivity(i); Log.add("Opened the hub"); return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            session = null; try { from.startActivity(new Intent(Intent.ACTION_VIEW, u)); return true; } catch (RuntimeException x) { Log.add("Could not open the hub: " + x.getClass().getSimpleName()); return false; }
        }
    }
}
