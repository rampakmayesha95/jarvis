package io.github.rampakmayesha95.jarvis;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Reminders. They are kept on the tablet and Android rings them, so they work with Jarvis closed, without internet, and after a restart. */
public class Remind extends BroadcastReceiver {
    static final class One { int id; String text = "", repeat = ""; long at; ZonedDateTime when() { return Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()); } }
    private static final String RING = "jarvis.RING", DONE = "jarvis.DONE", LATER = "jarvis.LATER";

    static synchronized List<One> all(Context c) {
        List<One> l = new ArrayList<>();
        try { JSONArray a = new JSONArray(Mind.box(c).getString("reminders", "[]")); for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); One x = new One(); x.id = o.getInt("id"); x.text = o.getString("text"); x.at = o.getLong("at"); x.repeat = o.optString("repeat"); l.add(x); } } catch (JSONException e) { Log.add("Reminders could not be read"); }
        l.sort(java.util.Comparator.comparingLong(x -> x.at)); return l;
    }
    private static void keep(Context c, List<One> l) {
        JSONArray a = new JSONArray(); try { for (One x : l) a.put(new JSONObject().put("id", x.id).put("text", x.text).put("at", x.at).put("repeat", x.repeat)); } catch (JSONException e) { return; }
        Mind.box(c).edit().putString("reminders", a.toString()).commit(); Widget.fresh(c);
    }
    static synchronized One add(Context c, String text, ZonedDateTime at, String repeat) {
        android.content.SharedPreferences b = Mind.box(c); One x = new One(); x.id = b.getInt("lastReminder", 100) + 1; x.text = text; x.at = at.toInstant().toEpochMilli(); x.repeat = repeat;
        b.edit().putInt("lastReminder", x.id).commit(); List<One> l = all(c); l.add(x); keep(c, l); ring(c, x); return x;
    }
    static synchronized void remove(Context c, int id) { List<One> l = all(c); l.removeIf(x -> x.id == id); keep(c, l); c.getSystemService(AlarmManager.class).cancel(to(c, RING, id, id)); c.getSystemService(NotificationManager.class).cancel(id); }

    private static PendingIntent to(Context c, String what, int id, int code) { return PendingIntent.getBroadcast(c, code, new Intent(c, Remind.class).setAction(what).putExtra("id", id), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE); }
    private static void ring(Context c, One x) {
        AlarmManager m = c.getSystemService(AlarmManager.class); PendingIntent p = to(c, RING, x.id, x.id);
        try { m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, x.at, p); } catch (SecurityException e) { m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, x.at, p); Log.add("Android may ring this a few minutes late"); }
    }

    @Override public void onReceive(Context c, Intent i) {
        String a = String.valueOf(i.getAction()); int id = i.getIntExtra("id", 0);
        synchronized (Remind.class) {
            if (a.equals(DONE)) { c.getSystemService(NotificationManager.class).cancel(id); return; }
            if (a.equals(LATER)) { String t = i.getStringExtra("text"); c.getSystemService(NotificationManager.class).cancel(id); if (t != null) add(c, t, ZonedDateTime.now().plusMinutes(10), ""); return; }
            if (!a.equals(RING)) { long now = System.currentTimeMillis(); for (One x : all(c)) if (x.at <= now) fire(c, x, true); else ring(c, x); return; } // after a restart, an update or a clock change, Android forgets them all
            for (One x : all(c)) if (x.id == id) { if (x.at > System.currentTimeMillis() + 1000) ring(c, x); else fire(c, x, false); }
        }
    }
    private static void fire(Context c, One x, boolean late) {
        NotificationManager m = c.getSystemService(NotificationManager.class); m.createNotificationChannel(new NotificationChannel("remind", "Reminders", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent later = PendingIntent.getBroadcast(c, -x.id, new Intent(c, Remind.class).setAction(LATER).putExtra("id", x.id).putExtra("text", x.text), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE), done = to(c, DONE, x.id, x.id + 1_000_000);
        ZonedDateTime now = ZonedDateTime.now();
        m.notify(x.id, new Notification.Builder(c, "remind").setSmallIcon(R.drawable.ic_core).setColor(0xFF0B6A94).setContentTitle(x.text).setContentText(late ? "This was for " + When.say(x.when(), now) + ", while the tablet was off" : "Your reminder, boss").setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).addAction(new Notification.Action.Builder(null, "Done", done).build()).addAction(new Notification.Action.Builder(null, "In 10 minutes", later).build()).build());
        Log.add("Reminder: " + x.text);
        List<One> l = all(c); l.removeIf(y -> y.id == x.id);
        if (!x.repeat.isEmpty()) { x.at = When.next(x.when(), x.repeat, now).toInstant().toEpochMilli(); l.add(x); ring(c, x); }
        keep(c, l);
    }
}
