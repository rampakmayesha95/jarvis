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
    private void shot(String name) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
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
}
