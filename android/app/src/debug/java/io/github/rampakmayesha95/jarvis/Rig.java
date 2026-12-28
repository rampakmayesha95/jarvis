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
        if (i.hasExtra("spectrum")) { Spectrum.site = i.getStringExtra("spectrum"); out("Spectrum is " + Spectrum.site); return; }
        if (i.hasExtra("page")) { c.startActivity(new Intent(c, MainActivity.class).putExtra("page", i.getStringExtra("page")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; }
        if (i.hasExtra("put")) { String[] p = i.getStringExtra("put").split("="); android.content.SharedPreferences.Editor e = Mind.box(c).edit(); if (p[1].matches("true|false")) e.putBoolean(p[0], p[1].equals("true")); else e.putString(p[0], p[1]); e.commit(); Bubble.fresh(c); return; }
        if (i.hasExtra("photo")) { long t = System.currentTimeMillis(); if (Eye.sight == null) { out("PHOTO no camera page"); return; } out("PHOTO asked"); Eye.sight.accept(p -> { try { Files.write(new File(c.getExternalFilesDir(null), "photo.jpg").toPath(), android.util.Base64.decode(p, 0)); } catch (Exception e) { out("PHOTO FAILED " + e); } out("PHOTO " + p.length() + " letters in " + (System.currentTimeMillis() - t) + " ms, main thread " + (Looper.myLooper() == Looper.getMainLooper())); }); return; }
        if (i.hasExtra("share")) { // shares a picture to Jarvis the way another app does
            try { android.net.Uri u = c.getContentResolver().insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, new android.content.ContentValues()); try (java.io.OutputStream o = c.getContentResolver().openOutputStream(u)) { o.write(Files.readAllBytes(new File(c.getExternalFilesDir(null), i.getStringExtra("share")).toPath())); }
                c.startActivity(new Intent(c, Task.class).setAction(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception e) { out("SHARE FAILED " + e); } return; }
        if (i.hasExtra("hand")) { // finds the hand in photos, the way hand control does
            new Thread(() -> { try (com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker h = Air.finder(c, com.google.mediapipe.tasks.core.Delegate.CPU)) {
                long at = 1; for (String n : i.getStringExtra("hand").split(",")) { android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(new File(c.getExternalFilesDir(null), n).getPath()); Palm p = new Palm(); Palm.Now r = null; long t = System.nanoTime(); com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult x = null; for (int k = 0; k < 8; k++) { at += 50; x = h.detectForVideo(new com.google.mediapipe.framework.image.BitmapImageBuilder(b).build(), at); r = Air.read(p, x, b.getWidth() / (float) b.getHeight(), at); }
                    out("HAND " + n + " found " + x.landmarks().size() + (x.landmarks().isEmpty() ? "" : " finger at " + x.landmarks().get(0).get(8).x() + "," + x.landmarks().get(0).get(8).y() + " ring at " + r.x + "," + r.y + " pinched " + r.pinched) + " in " + (System.nanoTime() - t) / 8000000 + " ms"); }
            } catch (Throwable e) { out("HAND FAILED " + e); } }).start(); return; }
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
            new Thread(() -> { // not on the main thread: Android stops an app that is busy there for long
                try {
                    File d = c.getExternalFilesDir(null); StringBuilder b = new StringBuilder(); long worst = 0, t0 = System.nanoTime(); String slow = "";
                    int done = 0; for (String l : Files.readAllLines(new File(d, "phrases.txt").toPath())) { if (++done % 100 == 0) out("SAME at " + done); long t = System.nanoTime(); b.append(meaning(l)).append('\n'); t = System.nanoTime() - t; if (t > worst) { worst = t; slow = l; } }
                    Files.write(new File(d, "phrases.out").toPath(), b.toString().getBytes("UTF-8")); out("SAME DONE in " + (System.nanoTime() - t0) / 1000000 + " ms, slowest " + worst / 1000000 + " ms: " + slow);
                    java.util.List<String> many = new java.util.ArrayList<>(); for (int n = 0; n < 500; n++) many.add("Person Number" + n); many.add("Farhan Kampus");
                    for (int n = 0; n < 3; n++) { long t = System.nanoTime(); Command.letter("text farhan hello there", many); long u = System.nanoTime(); Command.choose("um the farhan one", many.subList(490, 501)); out("SAME letter with 501 names " + (u - t) / 1000000 + " ms, choose of 11 " + (System.nanoTime() - u) / 1000000 + " ms"); }
                } catch (Exception e) { out("SAME FAILED " + e); }
            }).start();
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
            When w = When.read(s, java.time.ZonedDateTime.of(2026, 12, 28, 14, 0, 0, 0, java.time.ZoneId.of("Asia/Kuala_Lumpur"))); b.append(" | ").append(When.asks(s)).append(' ').append(w.what).append(' ').append(w.at == null ? "none" : w.at.toLocalDateTime()).append(' ').append(w.repeat).append(w.day).append(w.over).append(' ').append(When.length(s)).append(Command.shown(s)).append(' ').append(java.util.Arrays.toString(Command.letter(s, java.util.Arrays.asList("Farhan", "Rani Putri", "Bagas", "Test")))).append(Command.choose(s, java.util.Arrays.asList("Farhan Kampus", "Farhan Siregar Kampus", "farhan futsal"))).append(Command.change(s, "Send \u201chello\u201d to Farhan?")).append('/').append(Command.instead(s, java.util.Arrays.asList("Farhan", "Nadia", "Rani Putri"))).append('/').append(Command.reworded(s)).append(Ears.tidy(s)).append(Ears.names(java.util.Arrays.asList(s), java.util.Arrays.asList("My Files"), java.util.Arrays.asList("Zo\u00eb")));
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
        if (s.startsWith("~")) { // a recording of a real voice, through its own ears
            Mind.box(c).edit().putBoolean("earsHere", true).commit(); Ears.play = new File(c.getExternalFilesDir(null), s.substring(1).trim());
            since = System.currentTimeMillis(); if (!j.busy()) j.wake(); else j.interrupt(); voice(c, s, 0); return;
        }
        Ears.play = null; Mind.box(c).edit().putBoolean("earsHere", false).commit();
        if (!j.asking() && RigEar.now == null) j.wake();
        since = System.currentTimeMillis(); say(c, s, 0);
    }

    private static void voice(Context c, String s, int still) {
        ui.postDelayed(() -> {
            JarvisService j = JarvisService.on; long t = System.currentTimeMillis() - since; boolean rest = j == null || !j.busy() || Log.all().contains("You said") && (j.asking() || !j.working());
            if (t < 900000 && (!rest || still < 8)) { voice(c, s, rest ? still + 1 : 0); return; }
            out("### " + s + "   (" + t / 1000 + " s, now in " + (Hands.on == null ? "no hands" : Hands.on.app()) + (j != null && j.asking() ? ", ASKING" : "") + ")"); for (String x : Log.all().split("\n")) if (!x.isEmpty()) out("   " + x); next(c);
        }, 500);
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
