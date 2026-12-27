package io.github.rampakmayesha95.jarvis;

import android.app.ActivityManager;
import android.app.DownloadManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import com.google.ai.edge.litertlm.Backend;
import com.google.ai.edge.litertlm.Content;
import com.google.ai.edge.litertlm.Contents;
import com.google.ai.edge.litertlm.Conversation;
import com.google.ai.edge.litertlm.ConversationConfig;
import com.google.ai.edge.litertlm.Engine;
import com.google.ai.edge.litertlm.EngineConfig;
import com.google.ai.edge.litertlm.Message;
import com.google.ai.edge.litertlm.OpenApiTool;
import com.google.ai.edge.litertlm.SamplerConfig;
import com.google.ai.edge.litertlm.ToolCall;
import com.google.ai.edge.litertlm.ToolKt;
import com.google.ai.edge.litertlm.ToolProvider;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Jarvis's own small brain. It is Google's open Gemma 4 E2B model and it runs on the tablet, so it is free, has no daily limit and works offline. Nothing you say to it leaves the tablet. */
final class Local {
    static final String SITE = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/c6a1202a829ddd234650c1adaebfa7215c935c8b/gemma-4-E2B-it.litertlm";
    static final long SIZE = 2481831936L;
    static final String PRINT = "3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415";

    /** What it decided: a tool to use, or words to say. */
    static final class Answer { String tool = "", words = ""; JSONObject args = new JSONObject(); double seconds; }

    private static Engine engine; private static volatile Conversation base; private static String basis = "";
    static volatile boolean loading; static volatile String trouble = "";
    private static volatile Conversation busy;
    private static final ArrayDeque<String> before = new ArrayDeque<>();

    /* ---------- getting it onto the tablet ---------- */

    static File file(Context c) { return new File(c.getExternalFilesDir(null), "brain.litertlm"); }
    private static File part(Context c) { return new File(c.getExternalFilesDir(null), "brain.part"); }
    static boolean here(Context c) { return Mind.box(c).getBoolean("brain", false) && file(c).length() == SIZE; }
    static boolean ready() { return base != null || stand != null; }
    interface Stand { Answer think(String said) throws Exception; }
    static volatile Stand stand; // only the test build sets this, to reach the same brain on a computer

    /** Says why this tablet can't run it, or nothing when it can. */
    static String unfit(Context c) {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo(); c.getSystemService(ActivityManager.class).getMemoryInfo(m);
        if (m.totalMem < 5_200_000_000L) return "This tablet has too little memory for it.";
        File dir = c.getExternalFilesDir(null);
        if (dir == null || dir.getUsableSpace() < SIZE + 600_000_000L && part(c).length() < SIZE) return "It needs 3.1 GB of free space.";
        return "";
    }

    /** Android's own downloader does the work, so it goes on when the app is closed and picks up again after a lost connection. Wi-Fi only. */
    static void download(Context c) {
        cancel(c); part(c).delete(); trouble = "";
        DownloadManager.Request r = new DownloadManager.Request(Uri.parse(SITE)).setTitle("Jarvis's own brain").setAllowedOverMetered(false).setAllowedOverRoaming(false)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE).setDestinationInExternalFilesDir(c, null, "brain.part");
        Mind.box(c).edit().putLong("fetch", c.getSystemService(DownloadManager.class).enqueue(r)).commit();
    }
    static void cancel(Context c) { long id = Mind.box(c).getLong("fetch", -1); if (id >= 0) c.getSystemService(DownloadManager.class).remove(id); Mind.box(c).edit().remove("fetch").commit(); }
    static void delete(Context c) { cancel(c); close(); Mind.box(c).edit().remove("brain").remove("trying").commit(); file(c).delete(); part(c).delete(); }

    private static volatile boolean checking;
    /** How the download is going, in words. Empty when there is none. When the file is complete it is checked first, and only then used. */
    static String progress(Context c, Runnable changed) {
        long id = Mind.box(c).getLong("fetch", -1);
        if (id < 0) return trouble;
        if (checking) return "Checking the download";
        try (android.database.Cursor q = c.getSystemService(DownloadManager.class).query(new DownloadManager.Query().setFilterById(id))) {
            if (q == null || !q.moveToFirst()) { Mind.box(c).edit().remove("fetch").commit(); return "The download was stopped."; }
            int how = q.getInt(q.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)), why = q.getInt(q.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));
            long got = q.getLong(q.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
            if (how == DownloadManager.STATUS_FAILED) { cancel(c); return trouble = why == DownloadManager.ERROR_INSUFFICIENT_SPACE ? "There isn't enough free space." : "The download failed (" + why + "). Try again."; }
            if (how == DownloadManager.STATUS_SUCCESSFUL) { checking = true; new Thread(() -> { check(c); checking = false; changed.run(); }, "check").start(); return "Checking the download"; }
            return String.format(Locale.US, "%s %.0f%%, %.1f of 2.5 GB", how == DownloadManager.STATUS_PAUSED ? (why == DownloadManager.PAUSED_QUEUED_FOR_WIFI ? "Waiting for Wi-Fi at" : "Waiting for the connection at") : "Downloading", got * 100.0 / SIZE, got / 1e9);
        }
    }
    /** The file must be exactly the one I tested, down to the last byte. */
    static void check(Context c) {
        File p = part(c); boolean good = p.length() == SIZE && PRINT.equals(print(p));
        if (good) { file(c).delete(); good = p.renameTo(file(c)); }
        SharedPreferences.Editor e = Mind.box(c).edit().remove("fetch");
        if (good) { e.putBoolean("brain", true).commit(); trouble = ""; Log.add("Its own brain is on the tablet"); } else { p.delete(); e.commit(); trouble = "The file arrived damaged, so it was deleted. Try again."; }
    }
    static String print(File f) {
        try (InputStream in = new FileInputStream(f)) { MessageDigest d = MessageDigest.getInstance("SHA-256"); byte[] b = new byte[1 << 20]; for (int n; (n = in.read(b)) > 0; ) d.update(b, 0, n); StringBuilder s = new StringBuilder(); for (byte x : d.digest()) s.append(String.format("%02x", x)); return s.toString(); }
        catch (IOException | java.security.NoSuchAlgorithmException e) { return ""; }
    }

    /* ---------- waking it up ---------- */

    /** Loads it in the background. It reads its rules once here, so each request afterwards only costs its own words. */
    static void wake(Context c) {
        if (loading || !here(c) || !Mind.box(c).getBoolean("local", true)) return;
        String now = rules(c);
        if (base != null && basis.equals(now)) return;
        SharedPreferences box = Mind.box(c);
        if (base == null && box.getBoolean("trying", false)) { box.edit().putBoolean("local", false).remove("trying").commit(); trouble = "It crashed the app last time, so I turned it off."; Log.add("Own brain: " + trouble); return; }
        loading = true;
        new Thread(() -> {
            long t = System.currentTimeMillis();
            try {
                box.edit().putBoolean("trying", true).commit(); // if the app dies while loading, it won't try again by itself
                load(file(c).getPath(), new File(c.getCacheDir(), "brain"), now);
                Log.add(String.format(Locale.US, "Own brain ready in %.1f s", (System.currentTimeMillis() - t) / 1000.0)); trouble = "";
            } catch (Throwable e) { trouble = "It couldn't start: " + e.getClass().getSimpleName(); Log.add("Own brain: " + e); close(); } finally { box.edit().remove("trying").commit(); loading = false; }
        }, "brain").start();
    }

    static synchronized void load(String path, File cache, String rules) throws Exception {
        cache.mkdirs();
        if (base != null) { base.close(); base = null; }
        if (engine == null) { Engine e = new Engine(new EngineConfig(path, new Backend.CPU(), null, null, 4096, null, cache.getPath())); e.initialize(); engine = e; }
        List<ToolProvider> tools = new ArrayList<>(); for (String t : TOOLS) tools.add(ToolKt.tool(new Named(t)));
        base = engine.createConversation(new ConversationConfig(Contents.Companion.of(rules), Collections.emptyList(), tools, new SamplerConfig(1, 1.0, 0.0, 0), false, null, Collections.singletonMap("enable_thinking", false), null, true, 160));
        try (Conversation x = base.clone()) { x.sendMessage("hello"); } // the first answer is always the slow one
        basis = rules;
    }
    static synchronized void close() { try { if (base != null) base.close(); if (engine != null) engine.close(); } catch (RuntimeException ignored) { } base = null; engine = null; basis = ""; }
    /** You cut in, so it stops thinking. */
    static void stop() { Conversation b = busy; if (b != null) try { b.cancelProcess(); } catch (RuntimeException ignored) { } }

    /* ---------- thinking ---------- */

    private static final java.util.regex.Pattern TIME = java.util.regex.Pattern.compile("(?i)\\b(today|tonight|tomorrow|now|day|date|time|year|month|week|weekend|alarm|wake|remind|jam|hari|besok|tanggal|bulan|tahun|sekarang|nanti|ingat\\w*|ingetin|bangun\\w*)\\b"),
        BACK = java.util.regex.Pattern.compile("(?i)\\b(it|that|this|again|same|too|also|instead|him|her|them|one|more|else|another|and|no|not|itu|lagi|juga|sama|dia|bukan)\\b");
    /** Words that sound like something was done or is about to be. Without a tool that would be a lie. */
    static final java.util.regex.Pattern CLAIM = java.util.regex.Pattern.compile("(?i)\\b(i will|i'll|i'm (?!not|fine|good|sorry|here|jarvis)\\w+ing|i am (?!not)\\w+ing|i have (set|sent|turned|opened)|setting|opening|playing|turning|sending|calling|scrolling|volume (up|down)|done|consider it done|right away|akan (saya|aku)|(saya|aku) (akan|sudah|udah)|siap|do you want me to|should i|shall i|would you like me to|which \\w+ would you)\\b");
    private static String words(Message m) { StringBuilder w = new StringBuilder(); for (Content x : m.getContents().getContents()) if (x instanceof Content.Text) w.append(((Content.Text) x).getText()); return w.toString(); }

    /** Decides what to do with your words. Runs on its own thread. */
    static synchronized Answer think(String said) throws Exception {
        if (stand != null) return stand.think(said);
        if (base == null) throw new IOException("asleep");
        long t = System.currentTimeMillis();
        List<String> know = new ArrayList<>(); // only what matters for these words, because a small brain gets distracted
        if (TIME.matcher(said).find()) know.add("It is " + new SimpleDateFormat("EEEE d MMMM yyyy, h:mm a", Locale.US).format(new Date()));
        synchronized (before) { if (!before.isEmpty() && BACK.matcher(said).find()) know.add("Just before this, " + String.join("; ", before)); }
        String q = (know.isEmpty() ? "" : "(" + String.join(". ", know) + ".)\n") + said;
        Message m;
        try (Conversation c = base.clone()) {
            busy = c;
            Message r; try { r = c.sendMessage(q); } catch (RuntimeException e) { try (Conversation d = base.clone()) { busy = d; r = d.sendMessage(said + "\n(One tool only.)"); } } // now and then it writes a tool so badly that nobody can read it
            m = r;
            if ((m.getToolCalls() == null || m.getToolCalls().isEmpty()) && CLAIM.matcher(words(m)).find()) { Message n = c.sendMessage("You only said it, you did not do it. Call the tool that does it now."); if (n.getToolCalls() != null && !n.getToolCalls().isEmpty()) m = n; else m = Message.Companion.model("\u0003"); } } finally { busy = null; }
        Answer a = new Answer(); a.words = Mind.tidy(words(m)); if (a.words.contains("\u0003")) { a.words = ""; a.tool = "use_screen"; } a.seconds = (System.currentTimeMillis() - t) / 1000.0;
        List<ToolCall> l = m.getToolCalls();
        if (l != null && !l.isEmpty()) { a.tool = l.get(0).getName(); a.args = plain(l.get(0).getArguments()); }
        return a;
    }
    /** Its answers arrive as many kinds of numbers and texts, and the tools want plain ones. */
    static JSONObject plain(java.util.Map<String, ?> m) throws JSONException {
        JSONObject a = new JSONObject();
        for (java.util.Map.Entry<String, ?> e : m.entrySet()) {
            Object v = e.getValue(); if (v == null) continue;
            if (v instanceof Boolean) { a.put(e.getKey(), v); continue; }
            String t = v instanceof com.google.gson.JsonPrimitive ? ((com.google.gson.JsonPrimitive) v).getAsString() : String.valueOf(v);
            if (v instanceof Number || v instanceof com.google.gson.JsonPrimitive && ((com.google.gson.JsonPrimitive) v).isNumber()) { double d = Double.parseDouble(t); if (d == Math.rint(d)) a.put(e.getKey(), (long) d); else a.put(e.getKey(), d); } else a.put(e.getKey(), t);
        }
        return a;
    }

    /** Keeps the last few things in mind, so "do that for Rani too" makes sense. */
    static void remember(String said, String did) { synchronized (before) { before.addLast("they said \"" + said + "\" and you " + did); while (before.size() > 3) before.removeFirst(); } }
    static void forget() { synchronized (before) { before.clear(); } }

    static String rules(Context c) {
        List<String> f = Mind.facts(Mind.box(c));
        return "You are Jarvis, the calm, slightly dry voice of a student's Android tablet. Call the user boss. Your words are read aloud: one or two short sentences, no lists, no markdown, no emoji. "
            + "When they want something done, always call a tool and never say you can't: if no other tool fits, call use_screen. A complaint is a request too: too loud means volume_down, too quiet means volume_up. Too dark or too bright means settings with page brightness. Reload means move_screen refresh, go down means scroll_down. Put on, play or putar means play. Telling someone something means whatsapp_message to the person they name. If they only give a name to text, leave text out. For questions, sums, translations, feelings or chat, just answer in words. "
            + "The user is Indonesian. Answer Indonesian in casual Indonesian and English in English. Speech may be misheard, so go by what they most likely meant. Never invent facts. "
            + "If they ask who you are, you are Jarvis. Never ask where a thing is, call use_screen to find it." + (f.isEmpty() ? "" : " Things they asked you to remember: " + String.join("; ", f.subList(Math.max(0, f.size() - 20), f.size())) + ".");
    }

    private static String t(String name, String about, String... fields) {
        try {
            JSONObject p = new JSONObject(); JSONArray need = new JSONArray();
            for (String s : fields) { String[] x = s.split("\\|"); String n = x[0].replace("?", ""); JSONObject o = new JSONObject().put("type", x[1]).put("description", x[2]); if (x.length > 3) o.put("enum", new JSONArray(java.util.Arrays.asList(x[3].split(",")))); p.put(n, o); if (!x[0].endsWith("?")) need.put(n); }
            return new JSONObject().put("name", name).put("description", about).put("parameters", new JSONObject().put("type", "object").put("properties", p).put("required", need)).toString();
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }
    static final String[] TOOLS = {
        t("open_app", "Open an installed app", "name|string|App name"),
        t("whatsapp_call", "Call a person on WhatsApp", "name|string|Person", "video?|boolean|True for video call"),
        t("whatsapp_message", "Text a person on WhatsApp", "name|string|Person", "text?|string|The message, written to that person. Leave out if they did not say what to write"),
        t("set_timer", "Start a countdown", "seconds|integer|Length in seconds"),
        t("set_alarm", "Set a wake up alarm at a clock time", "hour|integer|0 to 23", "minute|integer|0 to 59", "label?|string|What for"),
        t("remind", "Remind the user about something later, or stop them forgetting it", "text|string|What to remember, a few words, without the time"),
        t("focus", "Start a focus timer that blocks distracting apps", "minutes|integer|Length in minutes, 25 if not said"),
        t("search", "Show search results", "where|string|Where|web,youtube,maps", "query|string|What to look for"),
        t("music", "Control what is playing now. Continue and resume mean play", "action|string|Action|play,pause,next,previous"),
        t("play", "Play a song, artist or playlist", "query|string|What to play", "app?|string|The app, if they said one"),
        t("settings", "Only open a settings page to look at", "page|string|Page|wifi,bluetooth,brightness,display,sound,battery,storage"),
        t("move_screen", "Scroll, reload the page, go back or go home", "action|string|Action|refresh,scroll_down,scroll_up,back,home"),
        t("device", "Use the tablet itself", "action|string|Action|screenshot,notifications,recent_apps,lock_screen,volume_up,volume_down,mute"),
        t("remember", "Save a lasting fact about the user", "fact|string|One short sentence"),
        t("use_screen", "Hand the job to the big brain, which can see and control the whole screen. Use it for files, photos, folders, notes, turning switches on or off, replying to the open chat, liking, deleting, renaming, closing, anything they can see such as the first video or this page, and jobs with several steps")};

    private static final class Named implements OpenApiTool {
        private final String about; Named(String a) { about = a; }
        @Override public String getToolDescriptionJsonString() { return about; }
        @Override public String execute(String a) { return ""; } // Jarvis does the work itself, so it can ask you first
    }
}
