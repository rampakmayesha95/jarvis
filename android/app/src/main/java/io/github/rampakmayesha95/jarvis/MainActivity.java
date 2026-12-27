package io.github.rampakmayesha95.jarvis;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.SpeechRecognizer;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.browser.customtabs.CustomTabColorSchemeParams;
import androidx.browser.customtabs.CustomTabsIntent;

/** The test screen: turn things on one at a time, try them, and copy the result. */
public class MainActivity extends Activity {
    private LinearLayout page;
    private TextView log;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        s.addView(page, new ScrollView.LayoutParams(-1, -2));
        s.setOnApplyWindowInsetsListener((v, in) -> { if (Build.VERSION.SDK_INT >= 30) { android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); v.setPadding(i.left, i.top, i.right, i.bottom); } return in; });
        setContentView(s);
    }

    @Override protected void onResume() { super.onResume(); draw(); Log.changed = () -> { if (log != null) log.setText(Log.all()); }; }
    @Override protected void onPause() { Log.changed = null; super.onPause(); }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { super.onRequestPermissionsResult(c, p, r); if (r.length > 0 && r[0] != PackageManager.PERMISSION_GRANTED && !shouldShowRequestPermissionRationale(p[0])) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); draw(); }

    private boolean has(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

    private void draw() {
        page.removeAllViews();
        int side = Math.max(Look.dp(this, 18), (getResources().getDisplayMetrics().widthPixels - Look.dp(this, 640)) / 2);
        page.setPadding(side, Look.dp(this, 22), side, Look.dp(this, 40));
        LinearLayout top = new LinearLayout(this);
        top.setGravity(android.view.Gravity.CENTER_VERTICAL);
        top.addView(new CoreView(this), new LinearLayout.LayoutParams(Look.dp(this, 64), Look.dp(this, 64)));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(Look.dp(this, 16), 0, 0, 0);
        t.addView(set(Look.text(this, 22, Look.INK), "Jarvis test")); t.addView(set(Look.text(this, 14, Look.SOFT), BuildConfig.HANDS ? "Checks what works on this tablet" : "Without screen control"));
        top.addView(t);
        page.addView(top);

        boolean mic = has(Manifest.permission.RECORD_AUDIO), over = Settings.canDrawOverlays(this);
        head("Turn on what you want to test");
        row("Microphone", "To hear you", mic, () -> requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1));
        if (Build.VERSION.SDK_INT >= 33) row("Notifications", "Shows when it is listening, with a button to turn it off", has(Manifest.permission.POST_NOTIFICATIONS), () -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2));
        row("Show over other apps", "Lets the core appear, and lets Jarvis open apps for you", over, () -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        row("Contacts", "To find who you want to call. Names stay on this tablet", has(Manifest.permission.READ_CONTACTS), () -> requestPermissions(new String[]{Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE}, 3));
        if (BuildConfig.HANDS) row("Jarvis hands", "To see the screen and tap", Hands.on != null, this::hands);

        head("Try it");
        boolean on = JarvisService.on != null;
        LinearLayout acts = new LinearLayout(this);
        add(acts, on ? "Turn off Hey Jarvis" : "Turn on Hey Jarvis", !on, () -> { if (!mic) { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1); return; } if (JarvisService.on != null) stopService(new Intent(this, JarvisService.class)); else startForegroundService(new Intent(this, JarvisService.class)); page.postDelayed(this::draw, 700); });
        add(acts, "Talk now", false, () -> { if (!mic) requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1); else startForegroundService(new Intent(this, JarvisService.class).setAction(JarvisService.TALK)); });
        page.addView(acts);
        TextView tips = Look.text(this, 15, Look.INK);
        tips.setLineSpacing(0, 1.35f);
        tips.setPadding(0, Look.dp(this, 14), 0, Look.dp(this, 12));
        tips.setText("\u201cHey Jarvis\u201d, then:\n\u201cOpen YouTube\u201d\n" + (BuildConfig.HANDS ? "\u201cWhat's on my screen?\u201d\n\u201cScroll down\u201d\n\u201cTap search\u201d\n" : "") + "\u201cCall (name) on WhatsApp\u201d, then \u201cyes\u201d or \u201cno\u201d");
        page.addView(tips);
        LinearLayout web = new LinearLayout(this);
        add(web, "Open my Jarvis", false, this::jarvis);
        page.addView(web);

        head("What happened");
        log = Look.text(this, 13, Look.SOFT);
        log.setLineSpacing(0, 1.25f);
        log.setText(Log.all());
        LinearLayout box = Look.panel(this);
        box.addView(log);
        page.addView(box);
        LinearLayout copy = new LinearLayout(this);
        copy.setPadding(0, Look.dp(this, 10), 0, 0);
        add(copy, "Copy results", false, () -> { getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Jarvis test", report())); Log.add("Copied"); });
        page.addView(copy);
        page.addView(set(Look.text(this, 13, Look.SOFT), "\nThe results can show names and words from your screen. Check them before you share."));
    }

    private void hands() {
        new AlertDialog.Builder(this).setTitle("Let Jarvis see and tap?")
            .setMessage(getString(R.string.hands_about) + "\n\nOn the next page, tap Installed apps, then Jarvis hands, and turn it on.\n\nIf Android says the setting is restricted: open Settings, Apps, Jarvis test, tap the three dots at the top, choose Allow restricted settings, then try again.")
            .setPositiveButton("Open settings", (d, w) -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).setNegativeButton("Not now", null).show();
    }

    private void jarvis() {
        try {
            new CustomTabsIntent.Builder().setShowTitle(false).setUrlBarHidingEnabled(true).setDefaultColorSchemeParams(new CustomTabColorSchemeParams.Builder().setToolbarColor(Look.BACK).build()).build().launchUrl(this, Uri.parse("https://rampakmayesha95.github.io/jarvis/"));
            Log.add("Opened Jarvis");
        } catch (RuntimeException e) { Log.add("Could not open Jarvis: " + e.getClass().getSimpleName()); }
    }

    private String report() {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(m);
        String w; try { w = getPackageManager().getPackageInfo(Calls.WHATSAPP, 0).versionName; } catch (PackageManager.NameNotFoundException e) { w = "not installed"; }
        return "Jarvis " + (BuildConfig.HANDS ? "test" : "lite") + " " + BuildConfig.VERSION_NAME + "\n" + Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + "\nRAM: " + Math.round(m.totalMem / 1e9) + " GB, chip: " + (Build.VERSION.SDK_INT >= 31 ? Build.SOC_MODEL : Build.HARDWARE)
            + "\nSpeech service: " + (SpeechRecognizer.isRecognitionAvailable(this) ? "yes" : "no") + (Build.VERSION.SDK_INT >= 31 ? ", offline: " + (SpeechRecognizer.isOnDeviceRecognitionAvailable(this) ? "yes" : "no") : "") + "\nWhatsApp: " + w
            + "\nMicrophone " + has(Manifest.permission.RECORD_AUDIO) + ", over apps " + Settings.canDrawOverlays(this) + ", contacts " + has(Manifest.permission.READ_CONTACTS) + ", hands " + (Hands.on != null) + "\n\n" + Log.all();
    }

    private static TextView set(TextView t, String s) { t.setText(s); return t; }
    private void head(String s) { TextView t = set(Look.text(this, 13, Look.SOFT), s); t.setPadding(0, Look.dp(this, 26), 0, Look.dp(this, 8)); if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true); page.addView(t); }
    private void add(LinearLayout l, String s, boolean main, Runnable go) { TextView b = Look.button(this, s, main); b.setOnClickListener(v -> go.run()); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.rightMargin = Look.dp(this, 8); l.addView(b, p); }

    private void row(String name, String why, boolean on, Runnable go) {
        LinearLayout r = Look.panel(this), w = new LinearLayout(this);
        w.setOrientation(LinearLayout.VERTICAL);
        w.addView(set(Look.text(this, 15, Look.INK), name)); w.addView(set(Look.text(this, 13, Look.SOFT), why));
        r.addView(w, new LinearLayout.LayoutParams(0, -2, 1));
        if (on) { TextView t = set(Look.text(this, 14, Look.BLUE), "On"); t.setPadding(Look.dp(this, 12), 0, Look.dp(this, 6), 0); r.addView(t); }
        else { TextView b = Look.button(this, "Turn on", false); b.setContentDescription("Turn on " + name); b.setOnClickListener(v -> go.run()); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.leftMargin = Look.dp(this, 12); r.addView(b, p); }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = Look.dp(this, 8);
        page.addView(r, p);
    }
}
