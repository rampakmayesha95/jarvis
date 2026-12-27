package io.github.rampakmayesha95.jarvis;

import android.os.Handler;
import android.os.Looper;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/** What happened, kept only while the app is open. You decide whether to share it. */
final class Log {
    private static final ArrayDeque<String> LINES = new ArrayDeque<>();
    static Runnable changed;
    static void add(String s) {
        synchronized (LINES) { LINES.addLast(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + "  " + s); while (LINES.size() > 80) LINES.removeFirst(); }
        new Handler(Looper.getMainLooper()).post(() -> { if (changed != null) changed.run(); });
    }
    static void clear() { synchronized (LINES) { LINES.clear(); } }
    static String all() { synchronized (LINES) { return String.join("\n", LINES); } }
}
