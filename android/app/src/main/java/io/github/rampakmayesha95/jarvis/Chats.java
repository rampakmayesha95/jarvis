package io.github.rampakmayesha95.jarvis;

import android.app.Notification;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Keeps WhatsApp quiet. People come through and groups are held back, unless you choose otherwise. A held message is only taken off the notification panel. It stays unread in WhatsApp. */
public class Chats extends NotificationListenerService {
    static volatile Chats on;
    @Override public void onListenerConnected() { on = this; }
    @Override public void onListenerDisconnected() { on = null; }

    @Override public void onNotificationPosted(StatusBarNotification s) {
        if (!Calls.WHATSAPP.equals(s.getPackageName())) return; // nothing from any other app is looked at
        Notification n = s.getNotification();
        if (!message(n)) return;
        String who = who(n.extras); boolean group = group(n.extras); if (who.isEmpty()) return;
        SharedPreferences b = Mind.box(this); seen(b, who, group);
        if (!b.getBoolean("chatFilter", false) || comes(b, who, group)) return;
        cancelNotification(s.getKey());
        b.edit().putInt("held:" + who, b.getInt("held:" + who, 0) + 1).apply();
    }

    /** Only real messages. Calls, backups, downloads and anything unclear always stay. */
    static boolean message(Notification n) {
        if (n.extras == null || (n.flags & (Notification.FLAG_GROUP_SUMMARY | Notification.FLAG_ONGOING_EVENT)) != 0 || Notification.CATEGORY_CALL.equals(n.category) || Notification.CATEGORY_MISSED_CALL.equals(n.category)) return false;
        return n.extras.containsKey(Notification.EXTRA_MESSAGES);
    }
    static boolean group(Bundle x) { return x.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false); }
    static String who(Bundle x) {
        CharSequence t = x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE); if (t == null || t.length() == 0) t = x.getCharSequence(Notification.EXTRA_TITLE);
        return t == null ? "" : t.toString().replaceFirst("\\s*\\(\\d+ [^)]*\\)\\s*$", "").trim(); // "Study group (3 messages)"
    }
    static boolean comes(SharedPreferences b, String who, boolean group) { Set<String> no = new HashSet<>(); return b.getStringSet("chatsYes", no).contains(who) || !group && !b.getStringSet("chatsNo", no).contains(who); }
    static void choose(SharedPreferences b, String who, boolean yes) {
        Set<String> y = new HashSet<>(b.getStringSet("chatsYes", new HashSet<>())), n = new HashSet<>(b.getStringSet("chatsNo", new HashSet<>()));
        if (yes) { y.add(who); n.remove(who); } else { n.add(who); y.remove(who); }
        b.edit().putStringSet("chatsYes", y).putStringSet("chatsNo", n).commit();
    }
    private static void seen(SharedPreferences b, String who, boolean group) { Set<String> s = new HashSet<>(b.getStringSet("chatsSeen", new HashSet<>())); if (s.size() < 300 && s.add((group ? "g" : "p") + who)) b.edit().putStringSet("chatsSeen", s).apply(); }
    /** Every chat that has sent something since you turned this on, and whether it is a group. */
    static Map<String, Boolean> known(Context c) { Map<String, Boolean> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER); for (String s : Mind.box(c).getStringSet("chatsSeen", new HashSet<>())) m.put(s.substring(1), s.startsWith("g")); return m; }
    static Map<String, Integer> held(Context c) { Map<String, Integer> m = new TreeMap<>(); for (Map.Entry<String, ?> e : Mind.box(c).getAll().entrySet()) if (e.getKey().startsWith("held:")) m.put(e.getKey().substring(5), (Integer) e.getValue()); return m; }
    static void clear(Context c) { SharedPreferences.Editor e = Mind.box(c).edit(); for (String k : Mind.box(c).getAll().keySet()) if (k.startsWith("held:")) e.remove(k); e.apply(); }
}
