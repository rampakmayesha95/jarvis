package io.github.rampakmayesha95.jarvis;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.util.HashSet;
import java.util.Set;

/** A focus timer. While it runs, the apps you chose close again as soon as they open. Only those apps, never any other. */
public class Focus extends BroadcastReceiver {
    static final String END = "jarvis.FOCUS_OVER", STOP = "jarvis.FOCUS_STOP"; private static final int NOTE = 2;

    static long until(Context c) { long t = Mind.box(c).getLong("focus", 0); return t > System.currentTimeMillis() ? t : 0; }
    static int left(Context c) { long t = until(c); return t == 0 ? 0 : (int) Math.max(1, Math.round((t - System.currentTimeMillis()) / 60000.0)); }
    static Set<String> blocked(Context c) { return new HashSet<>(Mind.box(c).getStringSet("distracting", new HashSet<>())); }

    /** Starts it and says what will happen, honestly: without hands it can't close anything. */
    static String start(Context c, int minutes) {
        if (minutes < 1 || minutes > 480) return "Focus can be 1 minute to 8 hours.";
        long t = System.currentTimeMillis() + minutes * 60000L; Mind.box(c).edit().putLong("focus", t).commit();
        AlarmManager m = c.getSystemService(AlarmManager.class); PendingIntent p = to(c, END);
        try { m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p); } catch (SecurityException e) { m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p); }
        note(c, t); Widget.fresh(c); Log.add("Focus for " + minutes + " minutes"); int n = blocked(c).size();
        return "Bismillah. Focus for " + minutes + (minutes == 1 ? " minute." : " minutes.") + (n == 0 ? " You haven't chosen any apps to block yet." : Hands.on == null ? " I can't block apps while Jarvis hands is off." : "");
    }
    static void stop(Context c) { Mind.box(c).edit().remove("focus").commit(); c.getSystemService(AlarmManager.class).cancel(to(c, END)); c.getSystemService(NotificationManager.class).cancel(NOTE); Widget.fresh(c); }

    private static PendingIntent to(Context c, String a) { return PendingIntent.getBroadcast(c, 0, new Intent(c, Focus.class).setAction(a), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE); }
    private static NotificationManager notes(Context c) { NotificationManager m = c.getSystemService(NotificationManager.class); m.createNotificationChannel(new NotificationChannel("focus", "Focus timer", NotificationManager.IMPORTANCE_LOW)); m.createNotificationChannel(new NotificationChannel("focus_over", "Focus is over", NotificationManager.IMPORTANCE_HIGH)); return m; }
    private static void note(Context c, long t) {
        notes(c).notify(NOTE, new Notification.Builder(c, "focus").setSmallIcon(R.drawable.ic_core).setColor(0xFF0B6A94).setContentTitle("Focus").setContentText("Time left").setWhen(t).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true).setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).addAction(new Notification.Action.Builder(null, "End focus", to(c, STOP)).build()).build());
    }

    @Override public void onReceive(Context c, Intent i) {
        String a = String.valueOf(i.getAction());
        if (a.equals(STOP)) { stop(c); return; }
        long t = Mind.box(c).getLong("focus", 0); if (t == 0) return;
        if (t > System.currentTimeMillis() + 1000) { AlarmManager m = c.getSystemService(AlarmManager.class); m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, to(c, END)); note(c, t); return; } // the tablet restarted in the middle
        stop(c); notes(c).notify(NOTE + 1, new Notification.Builder(c, "focus_over").setSmallIcon(R.drawable.ic_core).setColor(0xFF0B6A94).setContentTitle("Focus is done").setContentText("Alhamdulillah. Take a short break, boss.").setAutoCancel(true).build());
    }

    private static long told;
    /** Called when another app comes to the front. */
    static boolean guard(Hands h, CharSequence app) {
        if (app == null || until(h) == 0 || !blocked(h).contains(app.toString())) return false;
        h.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME);
        long now = android.os.SystemClock.elapsedRealtime();
        if (told == 0 || now - told > 4000) { told = now; int n = left(h); android.widget.Toast.makeText(h, "Focus: " + n + (n == 1 ? " minute" : " minutes") + " left", android.widget.Toast.LENGTH_LONG).show(); Log.add("Focus closed an app"); }
        return true;
    }
}
