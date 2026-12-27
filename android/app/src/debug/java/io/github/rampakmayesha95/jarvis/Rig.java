package io.github.rampakmayesha95.jarvis;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.nio.file.Files;
import java.util.List;

/** Plays a list of spoken orders and writes down what really happened. Only in the test build. */
public class Rig extends BroadcastReceiver {
    private static final Handler ui = new Handler(Looper.getMainLooper());
    private static List<String> lines; private static int at; private static long since, quiet;
    private static void out(String s) { android.util.Log.i("RIG", s); }

    @Override public void onReceive(Context c, Intent i) {
        JarvisService.ears = false;
        String site = i.getStringExtra("site");
        if (site != null) { Mind.site = site; Mind.box(c).edit().putString("key", "test").putBoolean("takeover", true).commit(); }
        if (i.hasExtra("block")) Mind.box(c).edit().putBoolean("chatFilter", true).putStringSet("distracting", new java.util.HashSet<>(java.util.Arrays.asList(i.getStringExtra("block").split(",")))).commit();
        String brain = i.getStringExtra("brain");
        Local.stand = brain == null ? null : said -> {
            java.net.HttpURLConnection h = (java.net.HttpURLConnection) new java.net.URL(brain).openConnection(); h.setDoOutput(true); h.setReadTimeout(20000);
            h.getOutputStream().write(said.getBytes("UTF-8"));
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream(); try (java.io.InputStream in = h.getInputStream()) { for (int x; (x = in.read()) >= 0; ) b.write(x); }
            org.json.JSONObject o = new org.json.JSONObject(b.toString("UTF-8")); Local.Answer r = new Local.Answer(); r.tool = o.getString("tool"); r.words = o.getString("words"); r.args = o.getJSONObject("args"); r.seconds = o.getDouble("seconds"); return r;
        };
        if (i.getBooleanExtra("nobrain", false)) Mind.box(c).edit().remove("key").commit();
        if (i.getBooleanExtra("same", false)) {
            try { File d = c.getExternalFilesDir(null); StringBuilder b = new StringBuilder(); for (String l : Files.readAllLines(new File(d, "phrases.txt").toPath())) b.append(meaning(l)).append('\n'); Files.write(new File(d, "phrases.out").toPath(), b.toString().getBytes("UTF-8")); out("SAME DONE"); } catch (Exception e) { out("SAME FAILED " + e); }
            return;
        }
        try { lines = Files.readAllLines(new File(c.getExternalFilesDir(null), "script.txt").toPath()); } catch (Exception e) { out("no script " + e); return; }
        at = 0; ui.removeCallbacksAndMessages(null); next(c.getApplicationContext());
    }

    private static java.util.Map<String, String> map(org.json.JSONObject o) { java.util.Map<String, String> m = new java.util.HashMap<>(); for (java.util.Iterator<String> k = o.keys(); k.hasNext(); ) { String x = k.next(); m.put(x, o.optString(x)); } return m; }
    /** Everything the word rules make of one sentence. Android reads some patterns differently from a computer, so this is run on both and compared. */
    static String meaning(String s) {
        StringBuilder b = new StringBuilder(s).append(" => ");
        try {
            Command c = Command.parse(s); b.append(c.kind).append(' ').append(c.what).append(' ').append(new java.util.TreeMap<>(map(c.with)));
            List<Command> l = Command.steps(s); if (l != null) for (Command x : l) b.append(" + ").append(x.kind).append(' ').append(x.what);
            b.append(" | ").append(Command.friend(s)).append(' ').append(Command.focus(s)).append(' ').append(Command.reminder(s)).append(' ').append(Command.yes(s)).append(Command.unfinished(s)).append(Command.onlyName(s)).append(Command.risky(s)).append(' ').append(Command.sense(s)).append(' ').append(Command.plain(s)).append(' ').append(Mind.tidy(s)).append(' ').append(Local.CLAIM.matcher(s).find());
            When w = When.read(s, java.time.ZonedDateTime.of(2026, 12, 28, 14, 0, 0, 0, java.time.ZoneId.of("Asia/Kuala_Lumpur"))); b.append(" | ").append(When.asks(s)).append(' ').append(w.what).append(' ').append(w.at == null ? "none" : w.at.toLocalDateTime()).append(' ').append(w.repeat).append(w.day).append(w.over).append(' ').append(When.length(s)).append(Command.shown(s));
        } catch (Throwable e) { b.append(" CRASH ").append(e.getClass().getSimpleName()); }
        return b.toString();
    }

    /** "> package" opens an app, "wait 5" waits, "= words" says whether they are on the screen, "tap words" taps the app like a finger would. Everything else is spoken. */
    private static void next(Context c) {
        if (at >= lines.size()) { out("FINISHED"); return; }
        String s = lines.get(at++).trim();
        if (s.isEmpty()) { next(c); return; }
        if (s.startsWith(">")) { Intent l = c.getPackageManager().getLaunchIntentForPackage(s.substring(1).trim()); if (l != null) c.startActivity(l.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)); ui.postDelayed(() -> next(c), 9000); return; }
        if (s.startsWith("wait ")) { ui.postDelayed(() -> next(c), Integer.parseInt(s.substring(5)) * 1000L); return; }
        if (s.startsWith("=")) { String w = s.substring(1).trim(); boolean no = w.startsWith("!"); if (no) w = w.substring(1); boolean there = String.join("\n", Hands.on.words(400)).toLowerCase().contains(w.toLowerCase()) || Hands.on.app().contains(w); out((there != no ? "PASS " : "FAIL ") + s + (there != no ? "" : "   screen: " + Hands.on.app() + " " + Hands.on.words(25))); next(c); return; }
        JarvisService j = JarvisService.on;
        if (j == null) { out("not running"); return; }
        Log.clear();
        if (!j.asking() && RigEar.now == null) j.wake();
        since = System.currentTimeMillis(); say(c, s, 0);
    }

    private static void say(Context c, String s, int tries) {
        if (!RigEar.say(s)) { if (tries > 60) { out("### " + s + "\n   NOT LISTENING\n" + Log.all()); next(c); } else ui.postDelayed(() -> say(c, s, tries + 1), 300); return; }
        since = System.currentTimeMillis(); quiet = 0; watch(c, s);
    }

    /** Done means: not working any more and listening again, or gone. */
    private static void watch(Context c, String s) {
        ui.postDelayed(() -> {
            JarvisService j = JarvisService.on; long t = System.currentTimeMillis();
            boolean idle = j == null || Log.all().contains("You said") && (j.asking() || !j.working()) && RigEar.now != null || !j.busy();
            if (!idle) quiet = 0; else if (quiet == 0) quiet = t;
            if (quiet == 0 && t - since < 60000 || quiet != 0 && t - quiet < 1500) { watch(c, s); return; }
            out("### " + s + "   (" + (t - since) / 100 / 10.0 + " s" + (quiet == 0 ? ", STILL BUSY" : "") + ", now in " + (Hands.on == null ? "no hands" : Hands.on.app()) + (j != null && j.asking() ? ", ASKING" : "") + ")");
            String[] l = Log.all().split("\n"); for (String x : l) if (!x.isEmpty()) out("   " + x);
            next(c);
        }, 250);
    }
}
