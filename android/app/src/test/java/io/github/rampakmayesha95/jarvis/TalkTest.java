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
}
