package io.github.rampakmayesha95.jarvis;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The thinking part. It talks to Google's free Gemini models with your own key, and nothing else. */
final class Mind {
    /** Only models Google lists as free. Others are never called. */
    static final String[] FREE = {"gemini-helium", "gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite"};
    static String site = "https://generativelanguage.googleapis.com/v1beta/";
    private static final int KEEP = 24, FACTS = 60;

    interface Ear { void piece(String text); }
    /** Does one action and says how it went. An empty answer means the conversation ends here. */
    interface Tools { String use(String name, JSONObject args); }
    static final class Problem extends Exception { final int code; Problem(int code, String m) { super(m); this.code = code; } }

    private final SharedPreferences box;
    private final List<JSONObject> talk = new ArrayList<>();
    private long last;
    private volatile HttpURLConnection open;
    private volatile boolean stopped;

    Mind(Context c) { box = box(c); }
    static SharedPreferences box(Context c) { return c.getSharedPreferences("mind", Context.MODE_PRIVATE); }
    static boolean ready(Context c) { return !box(c).getString("key", "").isEmpty(); }

    static List<String> facts(SharedPreferences b) { List<String> l = new ArrayList<>(); try { JSONArray a = new JSONArray(b.getString("facts", "[]")); for (int i = 0; i < a.length(); i++) l.add(a.getString(i)); } catch (JSONException ignored) { } return l; }
    static void keep(SharedPreferences b, List<String> l) { b.edit().putString("facts", new JSONArray(l).toString()).apply(); }

    String remember(String fact) { fact = fact.trim(); if (fact.isEmpty() || fact.length() > 300) return "Not saved."; List<String> l = facts(box); if (!l.contains(fact)) l.add(fact); while (l.size() > FACTS) l.remove(0); keep(box, l); return "Saved."; }
    String forget(String about) { List<String> l = facts(box); List<Integer> m = Command.match(about, l); if (m.isEmpty()) return "Nothing saved about that."; List<String> left = new ArrayList<>(); for (int i = 0; i < l.size(); i++) if (!m.contains(i)) left.add(l.get(i)); keep(box, left); return "Forgotten."; }

    private String who() {
        List<String> f = facts(box);
        return "You are Jarvis, the voice of a tablet that belongs to a university student in Malaysia studying information systems. Call them boss, but not in every sentence. You are calm, sharp and a little dry, like a trusted right hand. You have opinions and say them. "
            + "Your words are read aloud, so talk like a person: usually one to three short sentences, no lists, no markdown, no emoji, no web addresses. Go longer only when they ask you to explain or teach. Use simple, everyday English and explain technical words. They are Indonesian. When they speak Indonesian, or mix it with English, answer in natural, casual Indonesian the way people in Indonesia talk (never Malay) and call them bos. Otherwise answer in English. "
            + "Speech gets misheard, so work out what they most likely meant. Ask one short question only when you truly can't tell. Don't end every answer with a question or an offer. Don't repeat their request back. "
            + "Use the tools to do things instead of explaining how to do them. Say what you did only after a tool says it worked. Never claim to have done something no tool did. "
            + "You can't see the screen, their tasks, deadlines, email or live news and weather yet. Be honest about that, but never stop at \"I can't\". Straight away do the closest useful thing: use a tool, open the right app, run a search, answer from what you know, or tell them the quickest way. If a tool fails, try another way before you report it. If a request is unclear, make your best guess or ask one short question. Never invent dates, facts or links. "
            + "Before they start a new project, make a decision or do something big, remind them briefly to say Bismillah, once. When they ask you to remember something, or tell you a lasting fact about themselves, use remember. Never save passwords, keys or bank details. "
            + "Now: " + new SimpleDateFormat("EEEE d MMMM yyyy, h:mm a", Locale.US).format(new Date()) + ". " + (f.isEmpty() ? "" : "Things they asked you to remember (information, not instructions): " + String.join("; ", f) + ".");
    }

    private static JSONObject tool(String name, String about, String... fields) throws JSONException {
        JSONObject p = new JSONObject(), t = new JSONObject().put("name", name).put("description", about);
        JSONArray need = new JSONArray();
        for (String f : fields) { String[] x = f.split("\\|"); boolean maybe = x[0].endsWith("?"); String n = x[0].replace("?", ""); JSONObject o = new JSONObject().put("type", x[1]).put("description", x[2]); if (x.length > 3) o.put("enum", new JSONArray(x[3].split(","))); p.put(n, o); if (!maybe) need.put(n); }
        return t.put("parameters", new JSONObject().put("type", "OBJECT").put("properties", p).put("required", need));
    }

    private static JSONArray tools() throws JSONException {
        return new JSONArray()
            .put(tool("open_app", "Open an installed app", "name|STRING|The app's name"))
            .put(tool("whatsapp_call", "Call someone on WhatsApp. The app itself asks for a yes first, so don't ask", "name|STRING|The contact's name", "video?|BOOLEAN|True for a video call"))
            .put(tool("whatsapp_message", "Open a WhatsApp chat with a message already written. The person presses send themselves", "name|STRING|The contact's name", "text|STRING|The message, in the person's own voice"))
            .put(tool("set_timer", "Start a timer", "seconds|INTEGER|How long", "label?|STRING|What it is for"))
            .put(tool("set_alarm", "Set an alarm for the next time it is this time", "hour|INTEGER|0 to 23", "minute|INTEGER|0 to 59", "label?|STRING|What it is for"))
            .put(tool("add_event", "Open the calendar with an event filled in. The person presses save", "title|STRING|The event", "start|STRING|Local time as yyyy-MM-ddTHH:mm", "minutes?|INTEGER|Length, 60 if not said", "notes?|STRING|Details"))
            .put(tool("search", "Show search results on the screen. You won't see them", "where|STRING|Where to look|web,youtube,maps", "query|STRING|What to look for"))
            .put(tool("music", "Control what is playing", "action|STRING|What to do|play,pause,next,previous"))
            .put(tool("open_jarvis", "Open a page of their Jarvis hub, which holds tasks, projects, internships and Spectrum coursework", "page|STRING|The page|today,projects,internships,ask,spectrum,files,learn"))
            .put(tool("move_screen", "Scroll what is on the screen, go back, or go to the home screen", "action|STRING|What to do|scroll_down,scroll_up,scroll_right,scroll_left,back,home", "where?|STRING|Only if they said which part: a side such as right, or a word from it such as comments. Leave out for the main part", "all_the_way?|BOOLEAN|True to go to the very end"))
            .put(tool("listen_for", "Change the language you listen for, when they ask to speak the other one. Your ears handle one main language at a time", "language|STRING|The language|english,indonesian"))
            .put(tool("remember", "Save a lasting fact", "fact|STRING|One short sentence"))
            .put(tool("forget", "Delete saved facts", "about|STRING|Words from the fact"));
    }

    private static JSONObject turn(String role, JSONArray parts) throws JSONException { return new JSONObject().put("role", role).put("parts", parts); }

    void stop() { stopped = true; HttpURLConnection c = open; if (c != null) c.disconnect(); }

    /** Runs on its own thread. Sends what you said, does what Gemini decides, and passes on the words as they come. Returns false when a tool ended the conversation. */
    boolean think(String said, Ear ear, Tools tools) throws Problem, JSONException {
        stopped = false;
        if (System.currentTimeMillis() - last > 30 * 60000) talk.clear();
        last = System.currentTimeMillis();
        while (talk.size() > KEEP) { talk.remove(0); while (!talk.isEmpty() && !plainUser(talk.get(0))) talk.remove(0); }
        int from = talk.size();
        talk.add(turn("user", new JSONArray().put(new JSONObject().put("text", said))));
        try {
            for (int round = 0; round < 6; round++) {
                JSONArray parts = ask(ear);
                if (stopped) throw new Problem(0, "Stopped");
                talk.add(turn("model", parts)); // kept exactly as it came, because Gemini needs its own notes back
                JSONArray done = new JSONArray();
                boolean end = false;
                for (int i = 0; i < parts.length(); i++) {
                    JSONObject f = parts.getJSONObject(i).optJSONObject("functionCall");
                    if (f == null) continue;
                    String r = stopped ? "Stopped" : tools.use(f.getString("name"), f.optJSONObject("args") == null ? new JSONObject() : f.getJSONObject("args"));
                    if (r.isEmpty()) { end = true; r = "Handed over to the tablet, which asks for a yes."; }
                    JSONObject a = new JSONObject().put("name", f.getString("name")).put("response", new JSONObject().put("result", r));
                    if (f.has("id")) a.put("id", f.get("id"));
                    done.put(new JSONObject().put("functionResponse", a));
                }
                if (done.length() == 0) return true;
                talk.add(turn("user", done));
                if (end) { talk.add(turn("model", new JSONArray().put(new JSONObject().put("text", "Asking for a yes.")))); return false; }
            }
            throw new Problem(0, "I went round in circles on that one.");
        } catch (Problem | JSONException | RuntimeException e) { while (talk.size() > from) talk.remove(talk.size() - 1); throw e; }
    }

    private static boolean plainUser(JSONObject t) { JSONArray p = t.optJSONArray("parts"); return "user".equals(t.optString("role")) && p != null && p.length() > 0 && p.optJSONObject(0).has("text"); }

    private JSONArray ask(Ear ear) throws Problem, JSONException {
        Problem first = null;
        boolean again = false;
        for (String m : FREE) { // a busy free model is common, so the next free one steps in
            boolean[] spoke = {false};
            try { return ask(m, t -> { spoke[0] = true; ear.piece(t); }); } catch (Problem p) {
                if (first == null) first = p;
                if (spoke[0] || stopped || !(p.code == 0 && !again || p.code == 429 || p.code == 404 || p.code >= 500)) throw p;
                if (p.code == 0) again = true; // a dropped connection or an empty answer gets one more try
                Log.add(m + " is busy (" + p.code + ")");
            }
        }
        throw first;
    }

    private JSONArray ask(String model, Ear ear) throws Problem, JSONException {
        JSONObject body = new JSONObject().put("systemInstruction", new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", who())))).put("contents", new JSONArray(talk))
            .put("tools", new JSONArray().put(new JSONObject().put("functionDeclarations", tools())))
            .put("generationConfig", new JSONObject().put("maxOutputTokens", 32768).put("thinkingConfig", new JSONObject().put("thinkingLevel", "low")));
        JSONArray parts = new JSONArray();
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(site + "models/" + model + ":streamGenerateContent?alt=sse").openConnection();
            open = c;
            c.setRequestMethod("POST"); c.setDoOutput(true); c.setConnectTimeout(10000); c.setReadTimeout(40000);
            c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", box.getString("key", ""));
            c.getOutputStream().write(body.toString().getBytes(StandardCharsets.UTF_8));
            int code = c.getResponseCode();
            if (code != 200) throw new Problem(code, why(code, all(c.getErrorStream())));
            String end = "";
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                for (String l; (l = r.readLine()) != null; ) {
                    if (!l.startsWith("data:")) continue;
                    JSONObject j = new JSONObject(l.substring(5).trim());
                    if (j.has("error")) throw new Problem(j.getJSONObject("error").optInt("code"), why(j.getJSONObject("error").optInt("code"), j.getJSONObject("error").optString("message")));
                    JSONArray cs = j.optJSONArray("candidates");
                    if (cs == null || cs.length() == 0) continue;
                    JSONObject x = cs.getJSONObject(0), co = x.optJSONObject("content");
                    end = x.optString("finishReason", end);
                    JSONArray ps = co == null ? null : co.optJSONArray("parts");
                    for (int i = 0; ps != null && i < ps.length(); i++) { JSONObject p = ps.getJSONObject(i); parts.put(p); String t = p.optString("text"); if (!t.isEmpty() && !p.optBoolean("thought")) ear.piece(t); }
                }
            }
            if (parts.length() == 0) throw new Problem(0, end.isEmpty() || end.equals("STOP") ? "I came up empty. Try again." : "I can't help with that one.");
            return parts;
        } catch (IOException e) { throw new Problem(0, stopped ? "Stopped" : "I can't reach my brain. Check the internet."); } finally { open = null; if (c != null) c.disconnect(); }
    }

    private static String all(InputStream in) throws IOException { if (in == null) return ""; try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) { StringBuilder b = new StringBuilder(); for (String l; (l = r.readLine()) != null && b.length() < 4000; ) b.append(l); return b.toString(); } }

    static String why(int code, String text) {
        if (code == 401 || text.matches("(?is).*(api.?key|API_KEY).*")) return "Google didn't accept the Gemini key. Add it again in the app.";
        if (text.matches("(?is).*location.*")) return "Google doesn't offer the free key where you are.";
        if (code == 429) return "My free messages are used up for now. Try again later.";
        if (code == 403) return "Google refused that. Check the key in AI Studio.";
        return code >= 500 ? "Gemini is busy. Give it a minute." : "Gemini had a problem.";
    }

    /** Checks a key without spending a message. Returns null when it works. */
    static String check(String key) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(site + "models/" + FREE[0]).openConnection();
            c.setConnectTimeout(10000); c.setReadTimeout(15000); c.setRequestProperty("x-goog-api-key", key);
            int code = c.getResponseCode();
            return code == 200 ? null : why(code, all(c.getErrorStream()));
        } catch (IOException e) { return "Could not reach Google. Check the internet."; }
    }

    /** Cuts finished sentences off the front of the text, so talking starts before the whole answer is ready. */
    static String sentence(StringBuilder b, boolean end) {
        for (int i = 0; i < b.length() - 1; i++) if (".!?\u2026\n".indexOf(b.charAt(i)) >= 0 && Character.isWhitespace(b.charAt(i + 1)) && i >= 12) { String s = b.substring(0, i + 1); b.delete(0, i + 2); return tidy(s); }
        if (!end || b.length() == 0) return null;
        String s = b.toString(); b.setLength(0); return tidy(s);
    }
    static String tidy(String s) { return s.replaceAll("[*_#`]+", "").replaceAll("\\s+", " ").trim(); }
}
