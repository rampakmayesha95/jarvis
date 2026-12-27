package io.github.rampakmayesha95.jarvis;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.app.Application;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Looper;
import java.time.Duration;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowSettings;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class TalkTest {
    /** Pretend contacts: two called Ahmad, one called Mum. */
    public static class People extends ContentProvider {
        @Override public boolean onCreate() { return true; }
        @Override public Cursor query(Uri u, String[] cols, String w, String[] a, String o) {
            MatrixCursor c = new MatrixCursor(cols);
            if (a != null && a[0].endsWith("whatsapp.voip.call")) { c.addRow(new Object[]{1L, "Ahmad Ali", 11L}); c.addRow(new Object[]{2L, "Ahmad Zaki", 12L}); c.addRow(new Object[]{3L, "Mum", 13L}); }
            return c;
        }
        @Override public String getType(Uri u) { return null; }
        @Override public Uri insert(Uri u, ContentValues v) { return null; }
        @Override public int delete(Uri u, String s, String[] a) { return 0; }
        @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
    }

    private Application app;
    private ServiceController<JarvisService> c;

    @Before public void start() {
        app = RuntimeEnvironment.getApplication();
        shadowOf(app).grantPermissions(android.Manifest.permission.RECORD_AUDIO, android.Manifest.permission.READ_CONTACTS);
        ShadowSettings.setCanDrawOverlays(true);
        Robolectric.setupContentProvider(People.class, "com.android.contacts");
        c = Robolectric.buildService(JarvisService.class, new Intent(app, JarvisService.class).setAction(JarvisService.TALK)).create().startCommand(0, 1);
    }

    @After public void stop() { c.destroy(); assertNull(JarvisService.on); }

    private void hear(String s) { c.get().heard(s); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500)); }

    @Test public void callsOnlyAfterYes() {
        hear("call mum on WhatsApp");
        assertTrue(Log.all().contains("Calling Mum on WhatsApp. Okay?"));
        assertNull("nothing starts before a yes", shadowOf(app).getNextStartedActivity());
        hear("yes");
        Intent i = shadowOf(app).getNextStartedActivity();
        assertEquals("com.whatsapp", i.getPackage());
        assertTrue(i.getData().toString().endsWith("/data/13"));
    }

    @Test public void noMeansNo() { hear("call mum"); hear("no wait"); assertNull(shadowOf(app).getNextStartedActivity()); }
    @Test public void unclearMeansNo() { hear("call mum"); hear("banana"); assertNull(shadowOf(app).getNextStartedActivity()); }

    @Test public void asksWhichAhmad() {
        hear("call ahmad");
        assertTrue(Log.all().contains("Which one? Ahmad Ali, or Ahmad Zaki?"));
        hear("ahmad zaki");
        assertNull(shadowOf(app).getNextStartedActivity());
        hear("yes");
        assertTrue(shadowOf(app).getNextStartedActivity().getData().toString().endsWith("/data/12"));
    }

    @Test public void needsHandsToSee() { hear("what's on my screen"); assertTrue(Log.all().contains("Turn on Jarvis hands first")); }
    @Test public void stopButtonForgets() { hear("call mum"); c.get().cancel(); hear("yes"); assertNull(shadowOf(app).getNextStartedActivity()); }

    /* ---------- patience, with a pretend speech service ---------- */

    private static void pass(long ms) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)); }
    private static org.robolectric.shadows.ShadowSpeechRecognizer ear() { return shadowOf(org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer()); }

    private void speechService() {
        android.content.ComponentName n = new android.content.ComponentName("ears", "ears.Service");
        shadowOf(app.getPackageManager()).addServiceIfNotPresent(n);
        shadowOf(app.getPackageManager()).addIntentFilterForService(n, new android.content.IntentFilter(android.speech.RecognitionService.SERVICE_INTERFACE));
        pass(70000); c.get().cancel(); Log.clear();
        c.get().onStartCommand(new Intent(app, JarvisService.class).setAction(JarvisService.TALK), 0, 2); pass(3000);
    }
    private static void quiet() { ear().triggerOnError(android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT); pass(300); }

    @Test public void waitsTenSecondsBeforeGivingUp() {
        speechService();
        Object first = org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer();
        pass(4000); quiet();
        assertNotSame("listens again", first, org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer());
        assertFalse(Log.all().contains("didn't catch"));
        pass(7000); quiet();
        assertTrue(Log.all().contains("I didn't catch that"));
    }

    @Test public void hearsYouAfterALongPause() {
        speechService(); pass(4000); quiet(); pass(3000);
        android.os.Bundle b = new android.os.Bundle(); b.putStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION, new java.util.ArrayList<>(java.util.Arrays.asList("call mum")));
        ear().triggerOnResults(b); pass(500);
        assertTrue(Log.all().contains("Calling Mum on WhatsApp. Okay?"));
    }

    @Test public void keepsListeningAfterSomethingFails() {
        speechService(); c.get().heard("what's on my screen");
        Object before = org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer();
        pass(61000);
        assertNotSame(before, org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer());
    }

    @Test public void stopEndsTheWait() {
        speechService(); quiet(); c.get().cancel();
        Object last = org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer(); pass(15000);
        assertSame(last, org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer());
    }

    private int ears() { return System.identityHashCode(org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer()); }

    @Test public void staysForTheNextCommandAfterOpeningAnApp() {
        android.content.pm.ResolveInfo y = new android.content.pm.ResolveInfo(); y.activityInfo = new android.content.pm.ActivityInfo(); y.activityInfo.packageName = "yt"; y.activityInfo.name = "yt.Main"; y.activityInfo.applicationInfo = new android.content.pm.ApplicationInfo(); y.activityInfo.applicationInfo.packageName = "yt"; y.nonLocalizedLabel = "YouTube";
        shadowOf(app.getPackageManager()).addResolveInfoForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), y);
        speechService(); int before = ears();
        c.get().heard("open YouTube"); assertEquals("yt", shadowOf(app).getNextStartedActivity().getComponent().getPackageName());
        pass(61000); assertNotEquals("listening again", before, ears());
        android.os.Bundle b = new android.os.Bundle(); b.putStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION, new java.util.ArrayList<>(java.util.Arrays.asList("call mum")));
        ear().triggerOnResults(b); pass(500); assertTrue(Log.all().contains("Calling Mum on WhatsApp. Okay?"));
    }

    @Test public void thanksEndsTheChat() { speechService(); c.get().heard("that's all, thanks Jarvis"); int n = ears(); pass(61000); assertEquals(Log.all(), n, ears()); }

    @Test public void knowsWhenYouAreDone() {
        for (String w : new String[]{"stop", "never mind", "thanks", "okay thank you", "that's all for now", "that's all, thanks Jarvis", "bye"}) assertEquals(w, Command.Kind.STOP, Command.parse(w).kind);
        for (String w : new String[]{"stop the music", "that's it, I quit my degree", "thank my lecturer for me", "nothing works today"}) assertNotEquals(w, Command.Kind.STOP, Command.parse(w).kind);
    }

    @Test public void understandsIndonesian() {
        Command c = Command.parse("telepon Mama di WhatsApp"); assertEquals(Command.Kind.CALL, c.kind); assertEquals("mama", c.what);
        assertEquals(Command.Kind.OPEN, Command.parse("buka YouTube").kind); assertEquals(Command.Kind.STOP, Command.parse("makasih Jarvis").kind); assertEquals(Command.Kind.READ, Command.parse("ada apa di layarku?").kind);
        for (String y : new String[]{"iya", "boleh", "oke lanjut", "ya"}) assertTrue(y, Command.yes(y));
        for (String n : new String[]{"nggak", "enggak", "gak usah", "jangan", "jangan telepon", "tidak", "ya jangan", "oke batal"}) assertFalse(n, Command.yes(n));
        assertTrue(Command.risky("Kirim")); assertTrue(Command.risky("Hapus"));
        assertTrue(Voices.indonesian("Siap bos, tugas kamu besok ada tiga.")); assertTrue(Voices.indonesian("Selamat pagi, bos."));
        assertFalse(Voices.indonesian("Start with the one due first, boss.")); assertFalse(Voices.indonesian("Your supervisor is Dr Lim."));
    }

    @Test public void indonesianNoStopsACall() { hear("telepon mum"); assertTrue(Log.all().contains("Calling Mum on WhatsApp. Okay?")); hear("jangan"); assertNull(shadowOf(app).getNextStartedActivity()); }

    @Test public void listensForTheLanguageYouPicked() {
        Mind.box(app).edit().putString("speak", "id-ID").commit(); speechService();
        assertEquals("id-ID", ear().getLastRecognizerIntent().getStringExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE));
    }

    @Test public void describesTheScreenInOneBreath() {
        java.util.List<String> yt = java.util.Arrays.asList("Video player", "2 minutes 26 seconds of 49 minutes 52 seconds", "BIG CHRISTMAS SPECIAL: OPENING EVERY PRESENT - 1 h", "Go to channel Friends", "Action menu", "FRIENDS PLAY A PARTY GAME - 1 hour, 31 minutes, 31 seconds -", "Go to channel More Friends", "\uD83D\uDD34 RACING GAME LIVE TONIGHT");
        assertEquals("You're on YouTube, watching a video.", Scene.brief("com.google.android.youtube", "YouTube", yt));
        assertEquals("I can see BIG CHRISTMAS SPECIAL: OPENING EVERY PRESENT, FRIENDS PLAY A PARTY GAME, and RACING GAME LIVE TONIGHT.", Scene.details(yt));
        assertEquals("You're on WhatsApp, in a chat.", Scene.brief("com.whatsapp", "WhatsApp", java.util.Arrays.asList("Mum", "Voice call", "secret message")));
        assertEquals("You're in Notes.", Scene.brief("com.notes", "Notes", java.util.Arrays.asList("my diary")));
        assertEquals(Command.Kind.READ, Command.parse("What's on my screen?").kind); assertEquals(Command.Kind.MORE, Command.parse("give me the details").kind); assertEquals(Command.Kind.MORE, Command.parse("tell me more").kind); assertEquals(Command.Kind.UNKNOWN, Command.parse("tell me more about black holes").kind);
    }

    @Test public void soundsLikeAMan() {
        int rjs = Voices.score("en-gb-x-rjs-local", "GB", 400, false);
        for (String woman : new String[]{"en-gb-x-gba-local", "en-GB-language", "en-us-x-sfg-local", "en-us-x-tpf-local", "en-GB-SMTf00", "en-us-x-female"}) assertTrue(woman, rjs > Voices.score(woman, "GB", 500, false) && Voices.score("en-us-x-iom-local", "US", 300, false) > Voices.score(woman, "GB", 500, false));
        assertTrue(rjs > Voices.score("en-gb-x-gbd-local", "GB", 400, false));
    }
}
