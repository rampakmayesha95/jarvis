package io.github.rampakmayesha95.jarvis;

import static org.junit.Assert.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Runs the mind against a pretend Gemini. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class MindTest {
    private ServerSocket s;
    private final List<String> asked = Collections.synchronizedList(new ArrayList<>()), paths = Collections.synchronizedList(new ArrayList<>());
    private final Deque<String> answers = new ArrayDeque<>();
    private Mind m;
    private String heard = "";

    @Before public void start() throws Exception {
        s = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        Thread t = new Thread(() -> { while (!s.isClosed()) try (Socket x = s.accept()) { answer(x); } catch (IOException e) { if (!s.isClosed()) e.printStackTrace(); } });
        t.setDaemon(true); t.start();
        Mind.site = "http://127.0.0.1:" + s.getLocalPort() + "/";
        Mind.box(RuntimeEnvironment.getApplication()).edit().putString("key", "good").commit();
        m = new Mind(RuntimeEnvironment.getApplication());
    }
    @After public void stop() throws IOException { s.close(); }

    private static String line(InputStream in) throws IOException { StringBuilder b = new StringBuilder(); for (int c; (c = in.read()) >= 0 && c != '\n'; ) if (c != '\r') b.append((char) c); return b.toString(); }

    /** Answers one request, then hangs up. */
    private void answer(Socket x) throws IOException {
        InputStream in = new BufferedInputStream(x.getInputStream());
        String first = line(in), key = ""; int size = 0;
        for (String h; !(h = line(in)).isEmpty(); ) { String[] p = h.split(": ", 2); if (p[0].equalsIgnoreCase("x-goog-api-key")) key = p[1]; if (p[0].equalsIgnoreCase("content-length")) size = Integer.parseInt(p[1]); }
        paths.add(first.split(" ")[1]); asked.add(new String(in.readNBytes(size), StandardCharsets.UTF_8));
        String a; int code = 200;
        if (!key.equals("good")) { code = 400; a = "{\"error\":{\"message\":\"API key not valid\"}}"; }
        else { a = answers.isEmpty() ? "" : answers.poll(); if (a.startsWith("!")) { code = Integer.parseInt(a.substring(1, 4)); a = a.substring(4); } }
        byte[] b = a.getBytes(StandardCharsets.UTF_8);
        x.getOutputStream().write(("HTTP/1.1 " + code + " X\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        x.getOutputStream().write(b); x.getOutputStream().flush();
    }

    private static String part(String p) { return "data: {\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[" + p + "]}}]}\r\n\r\n"; }
    private static String text(String t) { return part("{\"text\":\"" + t + "\"}"); }
    private boolean say(String w, Mind.Tools t) throws Exception { heard = ""; return m.think(w, p -> heard += p, t); }

    @Test public void talksAndRemembersTheChat() throws Exception {
        answers.add(part("{\"text\":\"secret thinking\",\"thought\":true}") + text("Hello ") + text("boss.")); answers.add(text("You said hi."));
        assertTrue(say("hi", (n, a) -> "")); assertEquals("Hello boss.", heard);
        say("what did I say", (n, a) -> "");
        assertEquals(3, new JSONObject(asked.get(1)).getJSONArray("contents").length());
        assertTrue(paths.get(0).startsWith("/models/gemini-3.5-flash-lite:")); assertFalse("the key is never in an address", String.join("", paths).contains("good"));
    }

    @Test public void usesToolsAndKeepsGeminisNotes() throws Exception {
        answers.add(part("{\"functionCall\":{\"id\":\"7\",\"name\":\"set_timer\",\"args\":{\"seconds\":300}},\"thoughtSignature\":\"abc\"}")); answers.add(text("Five minutes, starting now."));
        List<String> used = new ArrayList<>();
        assertTrue(say("five minute timer", (n, a) -> { used.add(n + a.optInt("seconds")); return "Done."; }));
        assertEquals(Arrays.asList("set_timer300"), used); assertEquals("Five minutes, starting now.", heard);
        assertTrue(asked.get(1).contains("\"thoughtSignature\":\"abc\"") && asked.get(1).contains("\"id\":\"7\"") && asked.get(1).contains("Done."));
    }

    @Test public void callsAreHandedOver() throws Exception { answers.add(part("{\"functionCall\":{\"name\":\"whatsapp_call\",\"args\":{\"name\":\"Mum\"}}}")); assertFalse(say("ring my mother", (n, a) -> "")); assertEquals(1, asked.size()); }

    @Test public void busyModelIsReplacedByAnotherFreeOne() throws Exception {
        answers.add("!429{}"); answers.add("!503{}"); answers.add(text("Here."));
        say("hi", (n, a) -> ""); assertEquals("Here.", heard);
        for (String p : paths) assertTrue(p, Arrays.stream(Mind.FREE).anyMatch(f -> p.startsWith("/models/" + f + ":")));
        assertFalse(String.join("", Mind.FREE).matches(".*(neon|carbon|argon|pro).*"));
    }

    @Test public void aCleverBrainHelpsWhenItGoesWrong() throws Exception {
        answers.add(part("{\"functionCall\":{\"name\":\"tap\",\"args\":{\"number\":3}}}")); answers.add(text("Sorted.")); say("press it", (n, a) -> "Nothing changed on the screen.");
        assertTrue(paths.get(0), paths.get(0).contains("gemini-3.5-flash-lite")); assertTrue(paths.get(1), paths.get(1).contains("gemini-3-flash-preview"));
        for (String[] x : new String[][]{{"play the bald guy video", "play the video with the bald guy", "y"}, {"no the other one", "tap it", "y"}, {"that's not what I asked", "x", "y"}, {"open the second one instead", "open it", "y"}, {"what time is it", "open youtube", ""}, {"scroll down", "scroll down", ""}, {"text rani I'm late", "text farhan hello", ""}}) assertEquals(x[0], !x[2].isEmpty(), Command.unhappy(x[0], x[1]));
    }

    /** It once added an appointment and then said it came up empty, which invites you to add it twice. */
    @Test public void aJobThatWorkedIsNeverCalledAFailure() throws Exception {
        answers.add(part("{\"functionCall\":{\"name\":\"calendar\",\"args\":{\"title\":\"Dentist\"}}}")); for (int i = 0; i < 9; i++) answers.add("");
        assertTrue(say("add the dentist", (n, a) -> "The calendar is open with it filled in. They need to press save.")); assertEquals("The calendar is open with it filled in. You need to press save.", heard);
        answers.clear(); answers.add(text("Yes.")); say("is it in", (n, a) -> ""); assertTrue("it remembers doing it", asked.get(asked.size() - 1).contains("The calendar is open with it filled in."));
    }

    @Test public void aLostConnectionAfterAStepSaysWhatWasDone() throws Exception {
        answers.add(part("{\"functionCall\":{\"name\":\"calendar\",\"args\":{\"title\":\"Dentist\"}}}")); for (int i = 0; i < 9; i++) answers.add("!503{}");
        assertTrue(say("add the dentist", (n, a) -> "The calendar is open with it filled in. They need to press save.")); assertTrue(heard, heard.startsWith("The calendar is open with it filled in. You need to press save. Then I had to stop."));
    }

    @Test public void anEmptyAnswerGetsOneMoreTry() throws Exception { answers.add(""); answers.add(text("Here.")); say("hi", (n, a) -> ""); assertEquals("Here.", heard); assertEquals(2, asked.size()); }

    @Test public void saysWhenTheKeyIsBad() throws Exception {
        assertNull(Mind.check("good")); assertTrue(Mind.check("bad-key-123").contains("didn't accept"));
        Mind.box(RuntimeEnvironment.getApplication()).edit().putString("key", "bad").commit();
        try { say("hi", (n, a) -> ""); fail(); } catch (Mind.Problem p) { assertTrue(p.getMessage().contains("didn't accept")); }
        assertEquals("a bad key is not tried on every model", 1, asked.stream().filter(x -> !x.isEmpty()).count());
    }

    @Test public void remembersFacts() throws Exception {
        assertEquals("Saved.", m.remember("Supervisor is Dr Lim")); answers.add(text("Dr Lim.")); say("who supervises me", (n, a) -> "");
        assertTrue(asked.get(0).contains("Supervisor is Dr Lim")); assertEquals("Forgotten.", m.forget("supervisor")); assertTrue(Mind.facts(Mind.box(RuntimeEnvironment.getApplication())).isEmpty());
    }

    @Test public void startsTalkingBeforeTheEnd() {
        StringBuilder b = new StringBuilder("Start with the **report**. It is due fir");
        assertEquals("Start with the report.", Mind.sentence(b, false)); assertNull(Mind.sentence(b, false)); assertEquals("It is due fir", Mind.sentence(b, true)); assertNull(Mind.sentence(b, true));
    }

    private static void waitFor(java.util.function.BooleanSupplier ok) throws Exception { for (int i = 0; i < 200 && !ok.getAsBoolean(); i++) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50)); Thread.sleep(20); } assertTrue(Log.all(), ok.getAsBoolean()); }

    @Test public void wholeConversation() throws Exception {
        android.app.Application app = RuntimeEnvironment.getApplication();
        org.robolectric.shadows.ShadowApplication sh = org.robolectric.Shadows.shadowOf(app);
        sh.grantPermissions(android.Manifest.permission.RECORD_AUDIO, android.Manifest.permission.READ_CONTACTS);
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true);
        org.robolectric.Robolectric.setupContentProvider(TalkTest.People.class, "com.android.contacts");
        org.robolectric.android.controller.ServiceController<JarvisService> c = org.robolectric.Robolectric.buildService(JarvisService.class, new android.content.Intent(app, JarvisService.class).setAction(JarvisService.TALK)).create().startCommand(0, 1);
        try {
            answers.add(text("Start with the one due first.")); c.get().heard("I have three assignments and no energy");
            waitFor(() -> Log.all().contains("Jarvis: Start with the one due first."));
            answers.add(part("{\"functionCall\":{\"name\":\"search\",\"args\":{\"where\":\"youtube\",\"query\":\"SQL joins\"}}}")); answers.add(text("There you go.")); c.get().heard("show me a video about SQL joins");
            waitFor(() -> Log.all().contains("Jarvis: There you go."));
            assertTrue(sh.getNextStartedActivity().getData().toString().contains("youtube.com/results?search_query=SQL%20joins"));
            answers.add(part("{\"functionCall\":{\"name\":\"whatsapp_call\",\"args\":{\"name\":\"Mum\"}}}")); c.get().heard("I miss my mother, ring her");
            waitFor(() -> Log.all().contains("Calling Mum on WhatsApp. Okay?"));
            assertNull("Gemini cannot start a call by itself", sh.getNextStartedActivity());
            c.get().heard("yes"); waitFor(() -> sh.peekNextStartedActivity() != null); assertTrue(sh.getNextStartedActivity().getData().toString().endsWith("/data/13"));
        } finally { c.destroy(); }
    }
}
