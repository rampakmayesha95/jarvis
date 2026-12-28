package io.github.rampakmayesha95.jarvis;

import static org.junit.Assert.*;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class ScreenTest {
    private void full() throws Exception {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication(); long h = 3600000L, now = System.currentTimeMillis(); Mind.box(c).edit().putString("key", "x").putBoolean("eye", true).commit();
        org.json.JSONArray d = new org.json.JSONArray(); String[][] x = {{"ER diagram, first draft", "Database Systems", "5"}, {"Quiz 3: Normalisation", "Database Systems", "30"}, {"Reflection on group work and what you would do differently", "Ethics in Computing", "100"}}; for (String[] y : x) d.put(new org.json.JSONObject().put("id", y[0]).put("name", y[0]).put("course", y[1]).put("at", now + Integer.parseInt(y[2]) * h).put("url", ""));
        Spectrum.box(c).edit().putString("key", "k").putString("name", "Bagas").putLong("checked", now).putString("due", d.toString()).putString("news", "[{\"id\":\"f1\",\"title\":\"Class moved to room 4\",\"from\":\"Database Systems\",\"text\":\"See you there\",\"at\":" + (now - h) + "}]").commit(); Remind.add(c, "Call mum", java.time.ZonedDateTime.now().plusHours(26), "");
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true); org.robolectric.Shadows.shadowOf((android.app.Application) c).grantPermissions(android.Manifest.permission.RECORD_AUDIO);
    }
    private void shot(String name) throws Exception { shot(name, "Home"); }
    private void shot(String name, String page) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class, new android.content.Intent().putExtra("page", page)).setup().get();
        Log.add("Waiting for \"Hey Jarvis\"");
        View v = a.getWindow().getDecorView();
        assertNull("listening is off until you turn it on", JarvisService.on);
        String dir = System.getProperty("shots");
        if (dir == null || dir.isEmpty()) return;
        int w = a.getResources().getDisplayMetrics().widthPixels, h = a.getResources().getDisplayMetrics().heightPixels;
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream(new File(dir, name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi") public void tabletWide() throws Exception { shot("apk-wide"); }
    @Test @Config(qualifiers = "w800dp-h1280dp-port-mdpi") public void withMind() throws Exception { android.content.SharedPreferences b = Mind.box(org.robolectric.RuntimeEnvironment.getApplication()); b.edit().putString("key", "x").commit(); Mind.keep(b, java.util.Arrays.asList("Supervisor is Dr Lim")); shot("apk-mind"); }
    @Test @Config(qualifiers = "w800dp-h1280dp-port-mdpi") public void tabletTall() throws Exception { shot("apk-tall"); }
    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi") public void homeWide() throws Exception { full(); shot("home-wide"); shot("set-wide", "Settings"); }
    @Test @Config(qualifiers = "w800dp-h1280dp-port-mdpi") public void homeTall() throws Exception { full(); shot("home-tall"); shot("set-tall", "Settings"); shot("spec-tall", "Spectrum"); shot("work-tall", "Work mode"); shot("hand-tall", "Hand control"); }
    /** The wallpaper, waiting and talking. */
    @Test public void wallpaper() throws Exception { String dir = System.getProperty("shots"); if (dir == null || dir.isEmpty()) return; int k = 0; for (int[] m : new int[][]{{CoreView.IDLE, 0}, {CoreView.IDLE, 5}, {CoreView.SPEAK, 5}}) { Bitmap b = Bitmap.createBitmap(640, 400, Bitmap.Config.ARGB_8888); Wall.paint(new Canvas(b), new CoreView.Core(), new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG), 640, 400, 1.3f, m[0], m[1]); try (FileOutputStream o = new FileOutputStream(new File(dir, "wall" + k++ + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } } }
}
