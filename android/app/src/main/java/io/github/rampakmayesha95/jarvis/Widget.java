package io.github.rampakmayesha95.jarvis;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;
import java.time.ZonedDateTime;
import java.util.List;

/** The home screen widget: what is coming up, a button to talk, and the focus timer. */
public class Widget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) m.updateAppWidget(id, view(c)); }
    static void fresh(Context c) { AppWidgetManager m = c.getSystemService(AppWidgetManager.class); if (m == null) return; int[] ids = m.getAppWidgetIds(new ComponentName(c, Widget.class)); if (ids != null && ids.length > 0) m.updateAppWidget(ids, view(c)); }

    static RemoteViews view(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget); List<Coming> l = Coming.list(c); ZonedDateTime now = ZonedDateTime.now(); long until = Focus.until(c);
        int[] rows = {R.id.row1, R.id.row2, R.id.row3}, text = {R.id.text1, R.id.text2, R.id.text3}, when = {R.id.when1, R.id.when2, R.id.when3};
        for (int i = 0; i < 3; i++) { v.setViewVisibility(rows[i], i < l.size() ? View.VISIBLE : View.GONE); if (i < l.size()) { v.setTextViewText(text[i], l.get(i).text); v.setTextViewText(when[i], When.say(l.get(i).when(), now)); } }
        v.setTextViewText(R.id.title, until > 0 ? "Focus until " + java.time.Instant.ofEpochMilli(until).atZone(now.getZone()).format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.ENGLISH)) : l.isEmpty() ? "Nothing coming up" : l.size() > 3 ? "Next 3 of " + l.size() : "Coming up");
        v.setTextViewText(R.id.focus, until > 0 ? "End focus" : "Focus 25");
        v.setOnClickPendingIntent(R.id.talk, gate(c, Intent.ACTION_ASSIST, 11)); v.setOnClickPendingIntent(R.id.focus, gate(c, Gate.FOCUS, 12));
        v.setOnClickPendingIntent(R.id.body, PendingIntent.getActivity(c, 13, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        return v;
    }
    private static PendingIntent gate(Context c, String a, int code) { return PendingIntent.getActivity(c, code, new Intent(c, Gate.class).setAction(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT); }
}
