package io.github.rampakmayesha95.jarvis;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.app.Application;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Looper;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowSettings;

/** Whole jobs on a pretend WhatsApp screen with a pretend Gemini that counts how often it is asked. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class TakeoverTest {
    public static class Fake extends Hands {
        AccessibilityNodeInfo root; List<Integer> global = new ArrayList<>();
        String photo = "UElDVFVSRQ=="; List<android.graphics.Point> pokes = new ArrayList<>();
        @Override AccessibilityNodeInfo root() { return root; }
        @Override void see(java.util.function.Consumer<String> d) { spots(this, new Rect(0, 0, 2560, 1600)); d.accept(photo); }
        @Override boolean poke(android.graphics.Point p, boolean hold) { pokes.add(p); return true; }
    }
    private static void spots(Hands h, Rect r) { try { java.lang.reflect.Field f = Hands.class.getDeclaredField("pictured"); f.setAccessible(true); f.set(h, r); } catch (ReflectiveOperationException e) { throw new AssertionError(e); } }
    private final Application app = RuntimeEnvironment.getApplication();
    private final List<String> did = new ArrayList<>(), asked = Collections.synchronizedList(new ArrayList<>());
    private final Deque<String> answers = new ArrayDeque<>();
    private volatile boolean silent, slowFirst, noPictures;
    private ServiceController<JarvisService> c;
    private Fake h;
    private ServerSocket s;
    private AccessibilityNodeInfo message, search, row;

    private AccessibilityNodeInfo node(AccessibilityNodeInfo parent, String text, String about, int l, int t, int r, int b, boolean click) {
        AccessibilityNodeInfo n = AccessibilityNodeInfo.obtain(); n.setText(text); n.setContentDescription(about); n.setBoundsInScreen(new Rect(l, t, r, b)); n.setVisibleToUser(true); n.setEnabled(true); n.setClickable(click); n.setPackageName("com.whatsapp");
        shadowOf(n).setOnPerformActionListener((a, x) -> { String name = text.isEmpty() ? about : text; if (a == AccessibilityNodeInfo.ACTION_CLICK) did.add("tap " + name); if (a == AccessibilityNodeInfo.ACTION_LONG_CLICK) did.add("hold " + name); if (a == AccessibilityNodeInfo.ACTION_SET_TEXT) did.add("type " + x.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE)); if (a == AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId()) did.add("enter"); return true; });
        if (parent != null) shadowOf(parent).addChild(n); return n;
    }

    @Before public void start() throws Exception {
        internet(true);
        shadowOf(app).grantPermissions(android.Manifest.permission.RECORD_AUDIO, android.Manifest.permission.READ_CONTACTS);
        ShadowSettings.setCanDrawOverlays(true);
        Robolectric.setupContentProvider(TalkTest.People.class, "com.android.contacts");
        s = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        Thread t = new Thread(() -> { while (!s.isClosed()) try { Socket x = s.accept(); new Thread(() -> { try { answer(x); } catch (Exception ignored) { } }).start(); } catch (IOException ignored) { } });
        t.setDaemon(true); t.start();
        Mind.site = "http://127.0.0.1:" + s.getLocalPort() + "/";
        Mind.box(app).edit().putString("key", "good").commit();
        h = Robolectric.buildService(Fake.class).get(); Hands.on = h;
        h.root = node(null, "", "", 0, 0, 2560, 1600, false);
        node(h.root, "", "Communities", 0, 600, 90, 660, true);
        search = node(h.root, "Ask Meta AI or Search", "", 200, 200, 1000, 280, true);
        row = node(h.root, "", "", 180, 900, 1010, 1040, true);
        node(row, "bagas sunday football", "", 300, 910, 800, 950, false); node(row, "bagas reacted to Video", "", 300, 970, 800, 1010, false);
        AccessibilityNodeInfo file = node(h.root, "", "", 180, 1100, 1010, 1240, true); file.setLongClickable(true); node(file, "jarvis-lite.apk", "", 300, 1110, 800, 1150, false);
        node(h.root, "terserah", "", 1050, 1180, 1200, 1220, false);
        node(h.root, "", "Delete", 2300, 40, 2360, 100, true);
        message = node(h.root, "", "", 1050, 1450, 2300, 1530, true); message.setEditable(true); message.setHintText("Message");
        node(h.root, "", "Send", 2400, 1450, 2500, 1530, true);
        Log.clear(); shadowOf(h).getGlobalActionsPerformed().clear();
        c = Robolectric.buildService(JarvisService.class, new Intent(app, JarvisService.class).setAction(JarvisService.TALK)).create().startCommand(0, 1);
        app("WhatsApp", "com.whatsapp"); app("YouTube", "com.google.android.youtube");
    }
    @After public void stop() throws Exception { silent = false; Hands.on = null; c.destroy(); s.close(); }

    private void app(String name, String pkg) {
        android.content.pm.ResolveInfo y = new android.content.pm.ResolveInfo(); y.activityInfo = new android.content.pm.ActivityInfo(); y.activityInfo.packageName = pkg; y.activityInfo.name = pkg + ".Main"; y.activityInfo.applicationInfo = new android.content.pm.ApplicationInfo(); y.activityInfo.applicationInfo.packageName = pkg; y.nonLocalizedLabel = name;
        shadowOf(app.getPackageManager()).addResolveInfoForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), y);
    }
    private void answer(Socket x) throws Exception {
        InputStream in = new BufferedInputStream(x.getInputStream()); int size = 0; String first = null;
        while (true) { StringBuilder b = new StringBuilder(); for (int k; (k = in.read()) >= 0 && k != '\n'; ) if (k != '\r') b.append((char) k); if (first == null) first = b.toString(); if (b.length() == 0) break; if (b.toString().toLowerCase().startsWith("content-length:")) size = Integer.parseInt(b.substring(15).trim()); }
        String body = new String(in.readNBytes(size), StandardCharsets.UTF_8);
        if (first.startsWith("GET")) { x.close(); return; }
        asked.add(body);
        while (silent || slowFirst && first.contains(Mind.FREE[0])) Thread.sleep(20);
        if (noPictures && body.contains("inlineData")) { byte[] e = "{\"error\":{\"message\":\"image not supported\"}}".getBytes(); x.getOutputStream().write(("HTTP/1.1 400 X\r\nContent-Length: " + e.length + "\r\nConnection: close\r\n\r\n").getBytes()); x.getOutputStream().write(e); x.close(); return; }
        byte[] o = (answers.isEmpty() ? "" : answers.poll()).getBytes(StandardCharsets.UTF_8);
        x.getOutputStream().write(("HTTP/1.1 200 X\r\nContent-Length: " + o.length + "\r\nConnection: close\r\n\r\n").getBytes()); x.getOutputStream().write(o); x.close();
    }
    private static String part(String p) { return "data: {\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[" + p + "]}}]}\r\n\r\n"; }
    private static String call(String name, String args) { return part("{\"functionCall\":{\"name\":\"" + name + "\",\"args\":{" + args + "}}}"); }
    private static void pass(long ms) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)); }
    private void hear(String w) { did.clear(); c.get().heard(w); pass(4000); }
    private void until(java.util.function.BooleanSupplier ok) throws Exception { for (int i = 0; i < 200 && !ok.getAsBoolean(); i++) { pass(50); Thread.sleep(15); } assertTrue(Log.all() + did, ok.getAsBoolean()); }
    /** The number Gemini would see for something on the screen. */
    private int number(String t) { for (String l : h.look().split("\n")) if (l.contains(t)) return Integer.parseInt(l.split(" ")[0]); throw new AssertionError(t); }

    @Test public void tapsWhatYouNameWithoutGemini() {
        String[][] all = {{"open communities", "tap Communities"}, {"search", "tap Ask Meta AI or Search"}, {"open search", "tap Ask Meta AI or Search"}, {"Open Bagas", "tap "}, {"open bagas's chat", "tap "}, {"communities", "tap Communities"}, {"take me to communities", "tap Communities"}, {"hold jarvis light apk", "hold "}};
        for (String[] a : all) { hear(a[0]); assertEquals(a[0] + Log.all(), Arrays.asList(a[1]), did); }
        assertTrue("Gemini was never asked", asked.isEmpty());
    }

    @Test public void typesInTheNearestPlace() {
        hear("open WhatsApp and type test"); assertEquals(Log.all(), Arrays.asList("type test"), did);
        hear("Type I'm on my way and I'll call you"); assertEquals(Arrays.asList("type I'm on my way and I'll call you"), did);
        assertTrue(asked.isEmpty());
    }

    @Test public void searchesInsideTheApp() { search.setEditable(true); hear("search for bagas"); assertTrue(Log.all() + did, did.contains("type bagas") && did.contains("enter")); assertTrue(asked.isEmpty()); }

    @Test public void takesAScreenshot() { hear("take a screenshot"); assertEquals(Arrays.asList(Hands.GLOBAL_ACTION_TAKE_SCREENSHOT), shadowOf(h).getGlobalActionsPerformed()); assertTrue(asked.isEmpty()); }

    private String opened() { Intent i = null, n; while ((n = shadowOf(app).getNextStartedActivity()) != null) i = n; return i == null ? "nothing" : i.getAction() + " " + i.getPackage() + " " + i.getDataString() + " " + i.getExtras(); }

    /** Everyday commands. None may need Gemini, and each must do the right thing. */
    @Test public void everydayCommandsDoNotNeedGemini() {
        app("Spotify", "com.spotify.music"); app("Settings", "set"); app("YouTube Music", "ytm"); app("Chrome", "chrome");
        String[][] all = {{"play Mr lover Man on spotify", "PLAY_FROM_SEARCH com.spotify.music .*mr lover man.*"}, {"open spotify and play blinding lights", "PLAY_FROM_SEARCH com.spotify.music.*blinding lights.*"}, {"putar hindia di youtube music", "PLAY_FROM_SEARCH ytm.*hindia.*"}, {"play lofi on youtube", "youtube.com/results.*lofi"},
            {"set a timer for 10 minutes", "SET_TIMER.*600.*"}, {"five minute timer", "SET_TIMER.*300.*"}, {"half an hour timer", "SET_TIMER.*1800.*"}, {"set an alarm for 7:30 am", "SET_ALARM.*"}, {"pasang alarm jam 6 pagi", "SET_ALARM.*"}, {"search for SQL joins on youtube", "youtube.com/results.*sql%20joins"}, {"google best laptops for students", "google.com/search.*best%20laptops"}, {"navigate to KLCC", "maps.*klcc"},
            {"open github.com", "https://github.com"}, {"open wifi settings", "WIFI_SETTINGS"}, {"open bluetooth settings", "BLUETOOTH_SETTINGS"}, {"open YouTube", "MAIN"}, {"buka youtube", "MAIN"}, {"can you open Chrome for me", "MAIN"}, {"launch settings", "MAIN"}, {"take me to my settings app", "MAIN"}, {"take me to youtube", "MAIN"}, {"take me to the airport", "maps.*airport"}};
        StringBuilder bad = new StringBuilder();
        for (String[] a : all) { opened(); hear(a[0]); String o = opened(); if (!java.util.regex.Pattern.compile(a[1]).matcher(o).find()) bad.append(a[0]).append(" -> ").append(o).append('\n'); c.get().cancel(); }
        for (String w : new String[]{"screenshot this", "show my notifications", "recent apps", "go back", "go home", "volume up", "mute", "pause", "next song", "resume", "open quick settings", "tap communities", "press communities", "click on search", "type hello", "ketik halo semua", "bagas sunday football"}) { int n = asked.size(); hear(w); if (asked.size() > n) bad.append(w).append(" -> asked Gemini\n"); c.get().cancel(); }
        assertEquals("", bad.toString()); assertTrue(asked.isEmpty());
    }

    /** Talk and harder jobs must go to Gemini, and must never be mistaken for a tap or a command. */
    @Test public void talkAndHarderJobsGoToGemini() throws Exception {
        for (String w : new String[]{"what's the capital of France", "explain normalization to me", "play the first video", "play something relaxing", "type a message to my lecturer about the deadline", "delete all my screenshots", "I'm tired", "help me plan my week", "open the second chat from the top", "rename this file to report final", "summarise this page", "how do I search in WhatsApp", "should I send it", "reply to bagas saying I'm coming", "next week I have an exam", "make a new folder called uni", "turn on dark mode", "play the SQL one", "play the box"}) {
            int n = asked.size(); answers.add(part("{\"text\":\"ok\"}")); did.clear(); c.get().heard(w); until(() -> asked.size() > n); assertTrue(w + did, did.isEmpty()); pass(3000); Thread.sleep(30); pass(500);
        }
    }

    @Test public void knowsWhatYouJustDid() throws Exception {
        hear("open communities"); answers.add(part("{\"text\":\"The communities page.\"}")); c.get().heard("what did I just open"); until(() -> Log.all().contains("Jarvis: The communities page."));
        assertTrue(asked.get(0), asked.get(0).contains("open communities"));
        answers.add(part("{\"text\":\"Sure.\"}")); c.get().heard("tell me more about that"); until(() -> Log.all().contains("Jarvis: Sure.")); assertTrue("the chat so far goes along", asked.get(1).contains("The communities page."));
    }

    private static org.robolectric.shadows.ShadowSpeechRecognizer ear() { return shadowOf(org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer()); }
    private static android.os.Bundle words(String w) { android.os.Bundle b = new android.os.Bundle(); b.putStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION, new ArrayList<>(Arrays.asList(w))); return b; }
    private void ears() {
        android.content.ComponentName n = new android.content.ComponentName("ears", "ears.Service"); shadowOf(app.getPackageManager()).addServiceIfNotPresent(n);
        shadowOf(app.getPackageManager()).addIntentFilterForService(n, new android.content.IntentFilter(android.speech.RecognitionService.SERVICE_INTERFACE));
        pass(3000); c.get().cancel(); Log.clear(); did.clear(); c.get().onStartCommand(new Intent(app, JarvisService.class).setAction(JarvisService.TALK), 0, 2); pass(500);
    }

    @Test public void sayingItsNameTwiceChangesNothing() { ears(); ear().triggerOnResults(words("Jarvis")); pass(600); assertFalse(Log.all().contains("You said")); ear().triggerOnResults(words("Jarvis open communities")); pass(3000); assertEquals(Arrays.asList("tap Communities"), did); assertTrue(asked.isEmpty()); }

    @Test public void letsYouThinkInTheMiddle() throws Exception {
        ears(); answers.add(part("{\"text\":\"Done, boss.\"}"));
        ear().triggerOnResults(words("I want you to write a message to")); pass(3500); assertFalse("still waiting", Log.all().contains("You said"));
        ear().triggerOnPartialResults(words("my lecturer")); pass(2500); assertFalse("never cuts in while you talk", Log.all().contains("You said"));
        ear().triggerOnResults(words("my lecturer about the deadline")); pass(900); assertFalse(Log.all().contains("You said"));
        pass(1500); assertTrue(Log.all(), Log.all().contains("You said: I want you to write a message to my lecturer about the deadline")); until(() -> asked.size() == 1);
    }

    /** No Gemini left: the tablet's own brain looks and picks. */
    private void blindfold(String tool, String args) { Mind.box(app).edit().putBoolean("takeover", true).remove("key").commit(); Local.stand = x -> { Local.Answer a = new Local.Answer(); if (!x.startsWith("PICK ")) { a.tool = "use_screen"; return a; } picks.add(x); a.tool = tool; try { a.args = new org.json.JSONObject(args); } catch (org.json.JSONException e) { throw new IllegalStateException(e); } if (tool.isEmpty()) a.words = args; return a; }; }
    private boolean said(String w) { return Log.all().contains("Jarvis: ") && Log.all().contains(w); }
    private final java.util.List<String> picks = new java.util.concurrent.CopyOnWriteArrayList<>();

    @Test public void looksWithItsOwnEyesWhenGeminiIsUsedUp() throws Exception {
        try {
            blindfold("tap", "{\"number\":" + number("Communities") + "}"); hear("show me the clubs page"); until(() -> !did.isEmpty()); assertEquals(Arrays.asList("tap Communities"), did); assertTrue("it got the screen", picks.get(0).contains("SCREEN of")); assertTrue(asked.isEmpty());
            c.get().cancel(); pass(300); did.clear(); blindfold("not_here", "{}"); hear("open the purple elephant"); until(() -> said("I can't find that")); assertTrue("never guesses", did.isEmpty());
            c.get().cancel(); pass(300); blindfold("tap", "{\"number\":999}"); hear("press the thing over there"); until(() -> said("didn't work")); assertTrue(did.isEmpty());
        } finally { Local.stand = null; }
    }

    private void internet(boolean on) { android.net.ConnectivityManager m = app.getSystemService(android.net.ConnectivityManager.class); android.net.NetworkCapabilities n = org.robolectric.shadows.ShadowNetworkCapabilities.newInstance(); if (on) shadowOf(n).addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET); shadowOf(m).setNetworkCapabilities(m.getActiveNetwork(), n); }
    /** An app that reacts late must not make it look at the old screen. */
    @Test public void waitsUntilTheScreenReallyChanged() throws Exception {
        AccessibilityNodeInfo late = node(h.root, "waiting", "", 1200, 700, 1500, 760, false); h.look(); boolean[] done = {false}; h.settle(() -> done[0] = true);
        pass(660); assertFalse("the app has not reacted yet", done[0]); late.setText("ready"); pass(500); assertTrue(done[0]);
        h.look(); done[0] = false; h.settle(() -> done[0] = true); pass(1600); assertTrue("it never waits long for something that doesn't change", done[0]);
    }

    /** One trip to Gemini, and you hear what is left for you to do. */
    @Test public void aCalendarOrderTakesOneTrip() throws Exception {
        Mind.box(app).edit().putBoolean("takeover", true).commit(); answers.add(call("add_event", "\"title\":\"Dentist\",\"start\":\"2027-01-05T15:00\",\"last\":true"));
        hear("put a dentist appointment on 5 January at 3 pm"); until(() -> said("You just need to press save")); assertEquals(1, asked.size());
    }

    /** The cleverest brain goes first. The small one only steps in when Gemini can't answer. */
    @Test public void theCleverBrainGoesFirst() throws Exception {
        Mind.box(app).edit().putBoolean("takeover", true).commit(); int[] small = {0};
        Local.stand = x -> { small[0]++; Local.Answer a = new Local.Answer(); a.tool = "device"; try { a.args = new org.json.JSONObject("{\"action\":\"volume_down\"}"); } catch (org.json.JSONException e) { throw new IllegalStateException(e); } return a; };
        try {
            answers.add(part("{\"text\":\"I hear you.\"}")); hear("my neighbours are going to complain about that noise"); until(() -> said("I hear you")); assertEquals(0, small[0]); assertTrue("it sees the screen straight away", asked.get(0).contains("SCREEN of"));
            c.get().cancel(); pass(300); answers.clear(); answers.add(part("{\"text\":\"Rani did.\"}")); int k = asked.size(); hear("who wrote to me last"); until(() -> said("Rani did")); assertTrue("also for a question", asked.get(k).contains("SCREEN of"));
            c.get().cancel(); pass(300); internet(false); int n = asked.size();
            hear("the noise is bothering everyone around me"); until(() -> Log.all().contains("Tablet: volume_down")); assertEquals("no internet, so no waiting for Gemini", n, asked.size()); assertTrue(small[0] > 0);
        } finally { Local.stand = null; }
    }

    @Test public void oneSlowMomentDoesNotSwitchItsBrainOff() {
        Local.stand = x -> new Local.Answer(); double was = Local.pace;
        try { Local.pace = 1; Local.paced = System.currentTimeMillis(); assertTrue(Local.brisk()); Local.pace = 9; assertFalse(Local.brisk()); Local.paced -= 200000; assertTrue("it gets another chance", Local.brisk()); } finally { Local.stand = null; Local.pace = was; }
    }

    /** Its small brain once made a two minute timer out of "ten minutes for the noodles". */
    @Test public void neverTrustsASmallBrainWithNumbers() throws Exception {
        String[] now = {"set_timer", "{\"seconds\":120}"}; Mind.box(app).edit().remove("key").commit();
        Local.stand = x -> { Local.Answer a = new Local.Answer(); a.tool = now[0]; try { a.args = new org.json.JSONObject(now[1]); } catch (org.json.JSONException e) { throw new IllegalStateException(e); } return a; };
        try {
            hear("ten minutes for the noodles"); until(() -> Log.all().contains("\"seconds\":600") || Log.all().contains("set_timer")); android.content.Intent i = shadowOf(app).getNextStartedActivity(); while (i != null && !i.hasExtra(android.provider.AlarmClock.EXTRA_LENGTH)) i = shadowOf(app).getNextStartedActivity(); assertEquals(600, i.getIntExtra(android.provider.AlarmClock.EXTRA_LENGTH, 0));
            c.get().cancel(); pass(300); hear("put the clock on for the noodles"); until(() -> said("How long, boss?"));
            c.get().cancel(); pass(300); now[0] = "set_alarm"; now[1] = "{\"hour\":9,\"minute\":15}"; hear("bangunin aku dong jam 6.30 pagi"); until(() -> Log.all().contains("Doing: set_alarm")); android.content.Intent k; do k = shadowOf(app).getNextStartedActivity(); while (!k.hasExtra(android.provider.AlarmClock.EXTRA_HOUR)); assertEquals(6, k.getIntExtra(android.provider.AlarmClock.EXTRA_HOUR, 0)); assertEquals(30, k.getIntExtra(android.provider.AlarmClock.EXTRA_MINUTES, 0));
        } finally { Local.stand = null; }
    }

    @Test public void itsOwnEyesStillAskFirst() throws Exception {
        try {
            blindfold("tap", "{\"number\":" + number("Delete") + "}"); hear("get rid of that one"); until(() -> c.get().asking()); assertTrue("nothing before the yes", did.isEmpty());
            c.get().answer(false); pass(600); assertTrue("no means no", did.isEmpty());
        } finally { Local.stand = null; }
    }

    @Test public void tellsGeminiWhatElseItMayHaveHeard() throws Exception {
        Mind.box(app).edit().putBoolean("takeover", true).commit(); ears(); answers.add(part("{\"text\":\"Okay.\"}"));
        android.os.Bundle b = new android.os.Bundle(); b.putStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION, new java.util.ArrayList<>(Arrays.asList("play the video with the bolt guy", "play the video with the bald guy")));
        ear().triggerOnResults(b); pass(3000); until(() -> asked.size() == 1); assertTrue(asked.get(0), asked.get(0).contains("It also thought: play the video with the"));
    }

    @Test public void drawsNumbersOnThePicture() {
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(1280, 800, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(0xFF000000);
        Hands.mark(b, new android.graphics.Rect(0, 100, 1280, 900), java.util.Collections.singletonList(new int[]{14, 200, 300})); assertEquals(0xFFFF00C8, b.getPixel(202, 202)); assertEquals(0xFF000000, b.getPixel(150, 150));
    }

    @Test public void thinksWhileYouAreStillTalking() throws Exception {
        Mind.box(app).edit().putBoolean("takeover", true).commit(); ears();
        answers.add(call("tap", "\"number\":" + number("Communities"))); answers.add(part("{\"text\":\"Done.\"}"));
        ear().triggerOnPartialResults(words("show me the page with the clubs")); pass(400); for (int i = 0; i < 100 && asked.isEmpty(); i++) { Thread.sleep(15); shadowOf(Looper.getMainLooper()).idle(); }
        assertEquals("already asked", 1, asked.size()); Thread.sleep(300); pass(300); assertTrue("but nothing is touched before you are done", did.isEmpty()); assertFalse(Log.all().contains("You said"));
        pass(1200); until(() -> !did.isEmpty()); assertEquals(Arrays.asList("tap Communities"), did); assertTrue(Log.all(), Log.all().contains("Had a head start"));
    }

    @Test public void droppedWhenYouGoOnTalking() throws Exception {
        Mind.box(app).edit().putBoolean("takeover", true).commit(); ears();
        answers.add(call("tap", "\"number\":" + number("Delete"))); answers.add(call("tap", "\"number\":" + number("Communities"))); answers.add(part("{\"text\":\"Done.\"}"));
        ear().triggerOnPartialResults(words("get rid of the thing")); pass(400); for (int i = 0; i < 100 && asked.isEmpty(); i++) { Thread.sleep(15); shadowOf(Looper.getMainLooper()).idle(); }
        Thread.sleep(200); ear().triggerOnPartialResults(words("get rid of the thing no wait show me the clubs page")); pass(400); for (int i = 0; i < 100 && asked.size() < 2; i++) { Thread.sleep(15); shadowOf(Looper.getMainLooper()).idle(); }
        pass(1300); until(() -> !did.isEmpty()); assertEquals("only the whole sentence counts", Arrays.asList("tap Communities"), did); assertFalse(c.get().asking());
        assertFalse("the first try left no trace", asked.get(1).contains("\"get rid of the thing\\n"));
    }

    @Test public void clearCommandsDoNotWait() { ears(); ear().triggerOnPartialResults(words("open communities")); pass(2500); assertEquals(Arrays.asList("tap Communities"), did); }

    private static int count(String all, String w) { return all.split(java.util.regex.Pattern.quote(w), -1).length - 1; }

    @Test public void seesThePictureAndTapsASpotInIt() throws Exception {
        Mind.box(app).edit().putBoolean("takeover", true).commit();
        answers.add(call("tap_spot", "\"x\":500,\"y\":250,\"what\":\"the man in the green shirt\"")); answers.add(part("{\"text\":\"It is playing.\"}"));
        c.get().heard("put on the one with the man in the green shirt"); until(() -> Log.all().contains("Jarvis: It is playing."));
        assertEquals(Arrays.asList(new android.graphics.Point(1280, 400)), h.pokes);
        assertEquals("a picture goes with the request", 1, count(asked.get(0), "inlineData")); assertEquals("only the newest picture goes along", 1, count(asked.get(1), "inlineData"));
        answers.add(part("{\"text\":\"Paris.\"}")); c.get().heard("what's the capital of France"); until(() -> Log.all().contains("Jarvis: Paris.")); assertEquals("no picture for a plain question", 0, count(asked.get(2), "inlineData"));
        answers.add(part("{\"text\":\"Your chats.\"}")); c.get().heard("what's on my screen"); until(() -> Log.all().contains("Jarvis: Your chats.")); assertEquals("really looks", 1, count(asked.get(3), "inlineData"));
    }

    @Test public void noPictureLeavesWithoutYourYes() throws Exception { answers.add(part("{\"text\":\"ok\"}")); c.get().heard("what does this page say about me"); until(() -> asked.size() == 1); assertFalse(asked.get(0).contains("inlineData") || asked.get(0).contains("bagas")); }

    @Test public void aRiskySpotNeedsAYes() throws Exception {
        Mind.box(app).edit().putBoolean("takeover", true).commit(); answers.add(call("tap_spot", "\"x\":957,\"y\":930,\"what\":\"a green arrow\"")); answers.add(part("{\"text\":\"Left it.\"}"));
        c.get().heard("reply for me with that one"); until(() -> Log.all().contains("Jarvis: Send this?")); assertTrue("Android knows it is the Send button", h.pokes.isEmpty()); c.get().answer(false); until(() -> Log.all().contains("Left it.")); assertTrue(h.pokes.isEmpty());
    }

    @Test public void goesOnWithoutPicturesIfGoogleRefusesThem() throws Exception {
        Mind.box(app).edit().putBoolean("takeover", true).commit(); noPictures = true; answers.add(part("{\"text\":\"Did it from the list.\"}"));
        c.get().heard("sort this out for me"); until(() -> Log.all().contains("Jarvis: Did it from the list.")); noPictures = false;
    }

    @Test public void neverPicturesPasswords() { Hands real = new Hands() { @Override AccessibilityNodeInfo root() { return h.root; } }; String[] got = {null}; AccessibilityNodeInfo p = node(h.root, "", "", 0, 0, 500, 60, true); p.setPassword(true); real.see(x -> got[0] = x); assertEquals("", got[0]); assertFalse(h.look().contains("secret")); }

    @Test public void picturesAreSmallEnoughToSendFast() { android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(2560, 1600, android.graphics.Bitmap.Config.ARGB_8888); byte[] j = android.util.Base64.decode(Hands.jpeg(b), 0); android.graphics.Bitmap k = android.graphics.BitmapFactory.decodeByteArray(j, 0, j.length); assertEquals(1280, k.getWidth()); assertEquals(800, k.getHeight()); }

    @Test public void aSlowModelLosesTheRace() throws Exception {
        long was = Mind.HEADSTART; Mind.HEADSTART = 150; slowFirst = true; answers.add(part("{\"text\":\"Here you go.\"}"));
        try { c.get().heard("tell me a story"); until(() -> Log.all().contains("Jarvis: Here you go.")); assertTrue(Log.all().contains("Also asking")); } finally { Mind.HEADSTART = was; slowFirst = false; }
    }

    @Test public void sendingNeedsAYes() { hear("send it"); assertTrue(did.isEmpty()); assertTrue(Log.all(), Log.all().contains("Tap Send. Okay?") || Log.all().contains("Jarvis: Send ")); hear("yes"); assertEquals(Arrays.asList("tap Send"), did); hear("tap send"); hear("no"); assertTrue(did.isEmpty()); }

    @Test public void chatIsNotATap() throws Exception { answers.add(part("{\"text\":\"That means up to you.\"}")); did.clear(); c.get().heard("terserah"); until(() -> Log.all().contains("Jarvis: That means up to you.")); assertTrue(did.isEmpty()); }

    @Test public void deletesAFileAfterOneYesEach() throws Exception {
        answers.add(call("use_screen", "")); did.clear(); c.get().heard("delete jarvis light APK");
        until(() -> Log.all().contains("send pictures of your screen")); assertFalse("nothing sent before the yes", asked.get(0).contains("bagas"));
        answers.add(call("hold", "\"number\":" + number("jarvis-lite"))); answers.add(call("tap", "\"number\":" + number("Delete"))); answers.add(part("{\"text\":\"Deleted it, boss.\"}"));
        c.get().heard("yes"); until(() -> Log.all().contains("Tap Delete. Okay?"));
        assertTrue("the screen went along at once", asked.get(1).contains("jarvis-lite.apk")); assertFalse(did.contains("tap Delete"));
        c.get().heard("yes"); until(() -> Log.all().contains("Jarvis: Deleted it, boss."));
        assertTrue(did.toString(), did.contains("tap Delete") && did.get(0).startsWith("hold")); assertEquals("four questions in all", 4, asked.size());
    }

    @Test public void neverRepliesToSomeoneYouDidNotName() throws Exception {
        Mind.box(app).edit().putBoolean("takeover", true).commit(); node(h.root, "Study Group", "", 1100, 60, 1500, 120, true);
        answers.add(call("whatsapp_message", "\"name\":\"Bagas Sunday Football\",\"text\":\"sounds good\"")); answers.add(call("whatsapp_message", "\"name\":\"Study Group\",\"text\":\"sounds good\"")); answers.add(part("{\"text\":\"Left it.\"}"));
        did.clear(); c.get().heard("reply sounds good"); until(() -> Log.all().contains("to Study Group?"));
        assertTrue(asked.get(1).contains("A different chat is open")); assertFalse(Log.all(), Log.all().contains("to Bagas")); assertFalse(did.toString(), did.contains("tap bagas sunday football") || did.contains("tap Send"));
        c.get().answer(false); pass(500); assertFalse(did.contains("tap Send"));
    }

    @Test public void aNameYouSaidIsNotDoubted() throws Exception {
        assertTrue(Command.mentions("tell bagus I'm coming", "Bagas Sunday Football")); assertTrue(Command.mentions("text Rani hi", "Rani")); assertFalse(Command.mentions("reply sounds good", "Rani")); assertFalse(Command.mentions("text mum", "Ibu"));
        Mind.box(app).edit().putBoolean("takeover", true).commit(); node(h.root, "Study Group", "", 1100, 60, 1500, 120, true);
        answers.add(call("whatsapp_message", "\"name\":\"Bagas Sunday Football\",\"text\":\"I am coming\"")); c.get().heard("tell bagas I'm coming"); until(() -> asked.size() == 1); pass(2000); assertFalse(Log.all().contains("Checking who it is for"));
    }

    @Test public void aGroupCallGoesThroughItsChat() throws Exception {
        Mind.box(app).edit().putBoolean("takeover", true).commit(); answers.add(call("whatsapp_call", "\"name\":\"Study Group\"")); answers.add(part("{\"text\":\"Opening it.\"}"));
        c.get().heard("give the study people a ring"); until(() -> Log.all().contains("Jarvis: Opening it.")); assertTrue(asked.get(1).contains("it may be a group"));
    }

    @Test public void aNamedButtonIsPressedExactly() throws Exception {
        Mind.box(app).edit().putBoolean("takeover", true).commit(); answers.add(call("tap_spot", "\"x\":400,\"y\":400,\"what\":\"Delete\",\"last\":true")); answers.add(part("{\"text\":\"Gone.\"}"));
        did.clear(); c.get().heard("get rid of that one"); until(() -> Log.all().contains("Tap Delete. Okay?")); assertFalse(did.contains("tap Delete"));
        c.get().answer(true); until(() -> Log.all().contains("Jarvis: Gone.")); assertTrue(did.toString(), did.contains("tap Delete")); assertTrue("no guess at the spot", h.pokes.isEmpty()); assertTrue("looks again after a delete", asked.get(1).contains("one more step"));
    }

    @Test public void answersInTheLanguageYouSpeak() throws Exception {
        answers.add(part("{\"text\":\"Hi.\"}")); c.get().heard("tell me something nice"); until(() -> asked.size() == 1); assertTrue(asked.get(0).contains("(Answer in English.)")); until(() -> Log.all().contains("Jarvis: Hi."));
        answers.add(part("{\"text\":\"Halo.\"}")); c.get().heard("aku mau belajar apa dulu ya"); until(() -> asked.size() == 2); assertTrue(asked.get(1).contains("(Answer in Indonesian.)"));
    }

    /** Contacts off, and tapping the chat really opens it. */
    private void chats() {
        shadowOf(app).denyPermissions(android.Manifest.permission.READ_CONTACTS); Mind.box(app).edit().putBoolean("takeover", true).commit();
        AccessibilityNodeInfo top = node(h.root, "wulan", "", 1100, 60, 1500, 110, false);
        shadowOf(row).setOnPerformActionListener((a, x) -> { did.add("opened bagas"); top.setText("bagas sunday football"); return true; });
        did.clear();
    }

    @Test public void findsTheChatWithoutContacts() throws Exception {
        chats(); c.get().heard("text bagus"); // heard a little wrong
        until(() -> Log.all().contains("What should I say to bagas sunday football, boss?")); assertTrue(did.toString(), did.contains("opened bagas")); assertTrue("no Gemini needed", asked.isEmpty());
    }

    @Test public void theAnswerIsWrittenAndNotObeyed() throws Exception {
        chats(); c.get().heard("text bagas"); until(() -> Log.all().contains("What should I say")); pass(4000);
        c.get().heard("communities"); // also the name of a button on the screen
        until(() -> Log.all().contains("Send \u201ccommunities\u201d to bagas sunday football?")); assertTrue(did.toString(), did.contains("type communities")); assertFalse(did.toString(), did.contains("tap Communities")); assertFalse(did.contains("tap Send"));
        c.get().answer(true); until(() -> did.contains("tap Send"));
    }

    public static class Namesakes extends TalkTest.People {
        @Override public android.database.Cursor query(android.net.Uri u, String[] cols, String w, String[] a, String o) {
            android.database.MatrixCursor c = new android.database.MatrixCursor(cols); if (a != null) return c;
            String[] n = {"Farhan Kampus", "Farhan Siregar Kampus", "farhan futsal"}; for (int i = 0; i < n.length; i++) c.addRow(new Object[]{(long) i, n[i], "+6012000000" + i}); return c;
        }
    }
    @Test public void whichOneKeepsThePersonAndTheMessage() throws Exception {
        Robolectric.setupContentProvider(Namesakes.class, "com.android.contacts"); Mind.box(app).edit().putBoolean("takeover", true).commit();
        AccessibilityNodeInfo top = node(h.root, "Rani Putri", "", 1100, 40, 1500, 90, false); message.setText("an old draft");
        hear("text farhan hello"); until(() -> said("Which one? Farhan Kampus, Farhan Siregar Kampus, or farhan futsal?")); assertTrue("no Gemini needed", asked.isEmpty());
        hear("um the siregar one"); until(() -> Log.all().contains("You meant Farhan Siregar Kampus")); assertFalse(did.toString(), did.contains("tap Send"));
        until(() -> said("WhatsApp shows Rani Putri instead of Farhan Siregar Kampus")); assertFalse(did.contains("tap Send")); assertFalse(Log.all().contains("Jarvis: Send "));
        StringBuilder sent = new StringBuilder(); for (Intent i; (i = shadowOf(app).getNextStartedActivity()) != null; ) sent.append(i.getDataString()).append('\n'); assertTrue(sent.toString(), sent.toString().contains("60120000001") && sent.toString().contains("hello"));
        c.get().cancel(); pass(300); // now with a chat of exactly that name in the list: it doesn't ask at all
        AccessibilityNodeInfo r = node(h.root, "", "", 180, 300, 1010, 440, true); node(r, "farhan", "", 300, 310, 800, 350, false); node(r, "are you coming?", "", 300, 390, 800, 430, false);
        shadowOf(r).setOnPerformActionListener((x, y) -> { did.add("opened farhan"); top.setText("farhan"); return true; }); Log.clear(); did.clear();
        hear("text farhan hello"); until(() -> said("Send \u201chello\u201d to farhan?")); assertTrue(did.toString(), did.contains("opened farhan") && did.contains("type hello")); assertFalse(did.contains("tap Send")); assertFalse(Log.all().contains("Which one"));
        did.clear(); while (shadowOf(app).getNextStartedActivity() != null) { }
        hear("yes but to the farhan futsal"); until(() -> said("instead of farhan futsal")); StringBuilder second = new StringBuilder(); for (Intent i; (i = shadowOf(app).getNextStartedActivity()) != null; ) second.append(i.getDataString()); assertTrue(second.toString(), second.toString().contains("60120000002?text=hello"));
        assertFalse(did.toString(), did.contains("tap Send")); c.get().cancel(); pass(300);
        hear("text farhan hello"); until(() -> c.get().asking()); did.clear(); Log.clear(); hear("no say good morning instead"); until(() -> said("Send \u201cgood morning\u201d to farhan?")); assertFalse(did.toString(), did.contains("tap Send"));
        answers.clear(); answers.add(part("{\"text\":\"Sure.\"}")); int k = asked.size(); hear("no make it shorter"); until(() -> asked.size() > k); assertTrue(asked.get(k), asked.get(k).contains("good morning") && asked.get(k).contains("make it shorter") && asked.get(k).contains("They didn't say yes")); assertFalse(did.contains("tap Send"));
        until(() -> said("Sure")); c.get().cancel(); pass(300); hear("text farhan hello"); until(() -> c.get().asking()); c.get().answer(true); until(() -> did.contains("tap Send"));
    }

    /** What really happened once: a leftover message in one chat was sent there, although another person was named. */
    @Test public void neverSendsToSomebodyElse() throws Exception {
        Mind.box(app).edit().putBoolean("takeover", true).commit(); node(h.root, "Rani Putri", "", 1100, 40, 1500, 90, false); message.setText("hello");
        answers.add(call("whatsapp_message", "\"name\":\"Zed Kareem\",\"text\":\"good evening\"")); answers.add(call("tap", "\"number\":" + number("Send"))); answers.add(part("{\"text\":\"Couldn't find that chat.\"}"));
        c.get().heard("let zed kareem know I said good evening"); until(() -> asked.size() >= 3);
        assertTrue(Log.all(), Log.all().contains("This chat is with Rani Putri, not Zed Kareem")); assertFalse(did.toString(), did.contains("tap Send"));
        c.get().cancel(); pass(300); did.clear(); answers.clear(); hear("send it"); assertTrue(Log.all(), said("Send \u201chello\u201d to Rani Putri?")); assertFalse(did.contains("tap Send"));
        message.setText("something else"); hear("yes"); assertFalse("the words changed after the question", did.contains("tap Send"));
    }

    @Test public void theBrainHearsWhatTheTabletAsked() throws Exception {
        answers.add(part("{\"text\":\"Got it.\"}")); Mind.box(app).edit().putBoolean("takeover", true).commit(); hear("remind me to submit the form"); until(() -> said("When should I remind you?"));
        c.get().cancel(); pass(300); 
        Mind m = new Mind(app); m.asked("Which one? A or B?", "text a hello"); answers.clear(); answers.add(part("{\"text\":\"Okay.\"}")); int k = asked.size();
        new Thread(() -> { try { m.think("the second", x -> { }, (x, y) -> ""); } catch (Exception ignored) { } }).start(); until(() -> asked.size() > k); assertTrue(asked.get(k), asked.get(k).contains("Which one? A or B?") && asked.get(k).contains("text a hello"));
    }

    @Test public void neverWritesInTheWrongChat() throws Exception {
        chats(); AccessibilityNodeInfo other = node(h.root, "", "", 180, 300, 1010, 440, true); node(other, "Football", "", 300, 310, 800, 350, false); node(other, "rani: see you there", "", 300, 390, 800, 430, false);
        c.get().heard("text rani"); until(() -> Log.all().contains("Writing to rani")); assertFalse(did.toString(), did.toString().contains("tap ,") || did.contains("opened bagas")); assertFalse(Log.all().contains("What should I say"));
    }

    @Test public void callsSomeoneWhoIsOnlyInWhatsApp() throws Exception {
        chats(); AccessibilityNodeInfo ring = node(h.root, "", "Voice call", 2200, 50, 2260, 110, true); c.get().heard("call bagas"); until(() -> Log.all().contains("Calling bagas sunday football on WhatsApp. Okay?")); assertFalse(did.contains("tap Voice call"));
        c.get().answer(true); until(() -> did.contains("tap Voice call"));
    }

    /** Android reports Jarvis's own button presses as a touch without a finger. That must never stop its job. */
    @Test public void itsOwnPressIsNotYourFinger() {
        android.view.MotionEvent.PointerProperties p = new android.view.MotionEvent.PointerProperties(); android.view.MotionEvent.PointerCoords k = new android.view.MotionEvent.PointerCoords();
        for (int t : new int[]{android.view.MotionEvent.TOOL_TYPE_UNKNOWN, android.view.MotionEvent.TOOL_TYPE_FINGER, android.view.MotionEvent.TOOL_TYPE_STYLUS}) {
            p.toolType = t; android.view.MotionEvent e = android.view.MotionEvent.obtain(1, 1, android.view.MotionEvent.ACTION_OUTSIDE, 1, new android.view.MotionEvent.PointerProperties[]{p}, new android.view.MotionEvent.PointerCoords[]{k}, 0, 0, 1, 1, 0, 0, 0, 0);
            assertEquals(t != android.view.MotionEvent.TOOL_TYPE_UNKNOWN, JarvisService.finger(e));
        }
    }

    @Test public void theSmallBrainsMistakesAreCaught() throws Exception {
        assertFalse(Command.shares("text Wulan", "Hello", "Wulan")); assertTrue(Command.shares("tell Ibu I'm home", "I'm home", "Ibu"));
        for (String x : new String[]{"I will set an alarm for you.", "Volume up.", "Okay boss, opening your email."}) assertTrue(x, Local.CLAIM.matcher(x).find());
        for (String x : new String[]{"A primary key identifies each row.", "You're welcome, boss.", "I'm fine, just a little bored."}) assertFalse(x, Local.CLAIM.matcher(x).find());
        java.util.Map<String, Object> m = new java.util.HashMap<>(); m.put("seconds", new com.google.gson.JsonPrimitive(300.0)); m.put("name", new com.google.gson.JsonPrimitive("Ibu")); m.put("video", true); m.put("minute", 5.0);
        org.json.JSONObject a = Local.plain(m); assertEquals(300, a.getInt("seconds")); assertEquals("Ibu", a.getString("name")); assertTrue(a.getBoolean("video")); assertEquals("5", a.getString("minute"));
    }

    /** From a real video: this went to the small brain, which can't see, and it opened Spotify. */
    @Test public void whatYouSeeGoesToTheOneThatCanSee() throws Exception {
        Mind.box(app).edit().putBoolean("takeover", true).commit();
        Local.stand = x -> { Local.Answer a = new Local.Answer(); a.tool = "play"; a.args.put("query", x.replace("play the ", "")); return a; };
        try {
            for (String w : new String[]{"play the video with the bold guy", "put on the one with the triangle", "like the second comment", "buka video yang ada segitiganya", "open that football one"}) {
                int n = asked.size(); answers.clear(); answers.add(call("tap", "\"number\":" + number("Communities"))); hear(w); until(() -> asked.size() > n);
                assertTrue(w + " needs the picture", asked.get(n).contains("inlineData")); assertTrue(w + " needs the list", asked.get(n).contains("SCREEN of")); assertFalse(w + " is not for the blind one to decide", Log.all().contains("Doing: play")); c.get().cancel(); pass(500);
            }
        } finally { Local.stand = null; }
        for (String w : new String[]{"video with the bolt guy", "the first video", "video yang kedua", "the song about rain"}) assertTrue(w, Command.shown(w));
        for (String w : new String[]{"mr loverman", "video games lana del rey", "blinding lights", "hindia", "one direction"}) assertFalse(w, Command.shown(w));
        assertEquals(Command.Kind.BACK, Command.parse("close the video").kind);
    }

    @Test public void knowsAPersonFromAThing() {
        for (String[] x : new String[][]{{"text my friend Test", "test"}, {"message Rani", "rani"}, {"send a message to Dr Lim", "dr lim"}, {"whatsapp Kos Mates", "kos mates"}, {"kirim pesan ke Ibu", "ibu"}}) assertEquals(x[0], x[1], Command.friend(x[0]));
        for (String x : new String[]{"text him", "text size", "message me later", "text Rani that I'm late", "open messages", "messages", "text back"}) assertNull(x, Command.friend(x));
    }

    @Test public void takesTheGuessThatMakesSense() {
        ears(); android.os.Bundle b = new android.os.Bundle(); b.putStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION, new ArrayList<>(Arrays.asList("x b ag us", "next bagus", "text bagas")));
        ear().triggerOnResults(b); pass(3000); assertTrue(Log.all(), Log.all().contains("You said: text bagas"));
    }

    @Test public void takeOverAgainJustListens() { ears(); Mind.box(app).edit().putBoolean("takeover", true).commit(); c.get().heard("take over"); pass(500); assertFalse(Log.all(), Log.all().contains("What should I do")); assertFalse(c.get().working()); }

    @Test public void noMeansItIsNotDone() throws Exception {
        Mind.box(app).edit().putBoolean("takeover", true).commit(); answers.add(call("tap", "\"number\":" + number("Send"))); answers.add(part("{\"text\":\"Okay, left it.\"}"));
        did.clear(); c.get().heard("reply to them for me with that"); until(() -> Log.all().contains("Jarvis: Send this?")); c.get().answer(false); until(() -> Log.all().contains("Okay, left it.")); assertTrue(did.isEmpty());
    }

    @Test public void neverHangsAndYouCanCutIn() throws Exception {
        silent = true; c.get().heard("write me a poem about rain"); until(() -> asked.size() > 0);
        c.get().interrupt(); assertTrue(Log.all().contains("You cut in")); hear("open communities"); assertEquals("works at once, while Gemini still hangs", Arrays.asList("tap Communities"), did);
        c.get().heard("write me a poem about rain"); pass(25000); assertTrue(Log.all().contains("Gemini is too slow right now"));
    }
}
