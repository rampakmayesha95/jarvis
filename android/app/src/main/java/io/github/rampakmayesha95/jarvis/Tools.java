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
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.browser.customtabs.CustomTabColorSchemeParams;
import androidx.browser.customtabs.CustomTabsIntent;
import java.util.ArrayDeque;
import java.util.List;

/** The home screen, and a page for each setting. */
public class Tools extends Activity {
    private LinearLayout page; private ScrollView scroll; private String at = "Home"; private final ArrayDeque<String> back = new ArrayDeque<>(); private boolean first, checking, straight; private String said = ""; // straight: you came from the hub to this one page
    private TextView log;
    private android.speech.tts.TextToSpeech voice;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView s = scroll = new ScrollView(this);
        s.setFillViewport(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        s.addView(page, new ScrollView.LayoutParams(-1, -2));
        s.setOnApplyWindowInsetsListener((v, in) -> { if (Build.VERSION.SDK_INT >= 30) { android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); v.setPadding(i.left, i.top, i.right, i.bottom); } return in; });
        setContentView(s);
        if (b != null) { at = b.getString("at", "Home"); straight = b.getBoolean("straight"); } else came(getIntent());
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putString("at", at); b.putBoolean("straight", straight); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); came(i); if (Look.PAGES.contains(at) || at.equals("Home")) draw(); }
    private void came(Intent i) {
        String p = i.getStringExtra("page"); if (p != null && (Look.PAGES.contains(p) || p.equals("Home"))) { back.clear(); at = p; said = ""; straight = i.getBooleanExtra("straight", false); }
        if (i.getBooleanExtra("nohub", false)) { i.removeExtra("nohub"); android.widget.Toast.makeText(this, "I found no browser to open your hub with. Install or turn on Chrome.", android.widget.Toast.LENGTH_LONG).show(); }
        if (i.getData() != null && "jarvis".equals(i.getData().getScheme())) { String l = i.getDataString(); i.setData(null); back.clear(); at = "Spectrum"; straight = false; connect(l); }
    }
    @SuppressWarnings("deprecation") @Override public void onBackPressed() { if (at.equals("Home") || back.isEmpty() && straight) hub(); else { at = back.isEmpty() ? "Home" : back.pop(); said = ""; draw(); scroll.scrollTo(0, 0); } }
    /** Back to your hub, the way you left it. */
    private void hub() { Hub.open(this, ""); finishAndRemoveTask(); }
    private void go(String p) { back.push(at); at = p; said = ""; draw(); scroll.scrollTo(0, 0); }

    @Override protected void onResume() { super.onResume(); draw(); Log.changed = () -> { if (log != null) log.setText(Log.all()); }; }
    @Override protected void onDestroy() { if (voice != null) voice.shutdown(); super.onDestroy(); }
    @Override protected void onPause() { Log.changed = null; super.onPause(); }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { super.onRequestPermissionsResult(c, p, r); if (r.length > 0 && r[0] != PackageManager.PERMISSION_GRANTED && !shouldShowRequestPermissionRationale(p[0])) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); draw(); }

    private boolean has(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

    private int dp(float v) { return Look.dp(this, v); }
    private void draw() {
        page.removeAllViews(); log = null; first = true; float wide = getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density; boolean two = at.equals("Home") && wide >= 900;
        int side = Math.max(dp(20), (getResources().getDisplayMetrics().widthPixels - dp(two ? 1040 : 640)) / 2); page.setPadding(side, dp(24), side, dp(40));
        if (at.equals("Home")) { home(two); return; }
        LinearLayout b = new LinearLayout(this); String to = back.isEmpty() ? straight ? "My hub" : "Home" : back.peek(); add(b, to.equals("Home") ? "Tablet tools" : to, false, this::onBackPressed); page.addView(b); page.setPadding(side, dp(16), side, dp(40));
        switch (at) {
            case "Settings": settings(); break; case "Reminders": reminders(); break; case "Focus": focus(); break; case "Work mode": work(); break; case "Spectrum": spectrum(); break;
            case "Listening": listening(); break; case "Permissions": permissions(); break; case "Floating button": bubble(); break; case "Wallpaper": wall(); break; case "Camera": camera(); break; case "Hand control": air(); break; case "Takeover": takeover(); break;
            case "WhatsApp filter": chats(); break; case "Gemini": mind(); break; case "Its own ears": ears(); break; case "Its own brain": brain(); break; case "Voice": sound(); break; case "What happened": happened(); break; default: at = "Home"; draw();
        }
    }

    /* ---------- home ---------- */

    private void home(boolean two) {
        LinearLayout a = column(), b = two ? column() : a;
        if (two) { LinearLayout w = new LinearLayout(this); w.addView(a, new LinearLayout.LayoutParams(dp(320), -2)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); p.leftMargin = dp(56); w.addView(b, p); page.addView(w); } else page.addView(a);
        LinearLayout hold = page; boolean mic = has(Manifest.permission.RECORD_AUDIO), on = JarvisService.on != null, key = Mind.ready(this);
        int hour = java.time.LocalTime.now().getHour(); String hello = hour < 5 ? "Still up, boss?" : hour < 12 ? "Good morning, boss" : hour < 18 ? "Good afternoon, boss" : "Good evening, boss";

        page = a; LinearLayout top = two ? column() : new LinearLayout(this); top.setGravity(android.view.Gravity.CENTER_VERTICAL);
        CoreView core = new CoreView(this); int size = dp(two ? 208 : 116); core.setContentDescription("Talk to Jarvis"); core.setClickable(true); core.setFocusable(true); core.setOnClickListener(v -> talk()); LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(size, size); if (two) { cp.leftMargin = -dp(14); cp.bottomMargin = dp(18); } else cp.rightMargin = dp(18); top.addView(core, cp);
        LinearLayout w = column(); w.addView(set(Look.text(this, 26, Look.INK), hello)); TextView st = Look.text(this, 15, Look.SOFT); st.setPadding(0, dp(4), 0, 0); st.setLineSpacing(0, 1.2f);
        st.setText(!mic ? "Tap the core and allow the microphone to start." : !on ? "Tap the core to talk. The microphone is off until you do." : Mind.box(this).getBoolean("charging", false) && !getSystemService(android.os.BatteryManager.class).isCharging() ? "Waiting until you charge. Tap the core to talk now." : "Say \u201cJarvis\u201d, or tap the core."); w.addView(st); top.addView(w, new LinearLayout.LayoutParams(two ? -1 : 0, -2, two ? 0 : 1)); page.addView(top);
        LinearLayout go = new LinearLayout(this); go.setPadding(0, dp(18), 0, 0); add(go, "Open my hub", true, this::hub); add(go, "Settings", false, () -> go("Settings")); page.addView(go);
        LinearLayout sw = new LinearLayout(this); sw.setPadding(0, dp(10), 0, 0); add(sw, on ? "Turn off Hey Jarvis" : "Turn on Hey Jarvis", false, this::hey); page.addView(sw);
        java.util.List<String[]> todo = new java.util.ArrayList<>();
        if (!key) todo.add(new String[]{"Add your free Gemini key", "So Jarvis can think, not only follow fixed phrases", "Gemini"});
        if (!Settings.canDrawOverlays(this) || !mic) todo.add(new String[]{"Finish setting up", "Jarvis is missing a permission it needs", "Permissions"}); else if (BuildConfig.HANDS && Hands.on == null) todo.add(new String[]{"Turn on Jarvis hands", "Android switches this off after some updates", "Permissions"});
        if (!Spectrum.connected(this)) todo.add(new String[]{"Connect Spectrum", "Deadlines and lecturers' posts, checked for you", "Spectrum"});
        if (!todo.isEmpty()) { head("To finish"); for (String[] x : todo) line(x[0], x[1], "", () -> go(x[2])); }

        page = b; List<Coming> l = Coming.list(this); java.time.ZonedDateTime now = java.time.ZonedDateTime.now(); if (!two) gap(4); head("Coming up", two);
        if (l.isEmpty()) quiet(Spectrum.connected(this) ? "Nothing due and nothing to remember." : "Say \u201cJarvis, remind me to call mum tomorrow at 9\u201d.");
        for (int i = 0; i < l.size() && i < 5; i++) { Coming x = l.get(i); line(x.text, When.say(x.when(), now) + (x.from.isEmpty() ? "" : ", " + x.from), soon(x.at), x.due == null ? () -> go("Reminders") : () -> open(x.due.url)); }
        LinearLayout more = new LinearLayout(this); more.setPadding(0, dp(12), 0, 0); add(more, "Reminders", false, () -> go("Reminders")); add(more, "Spectrum", false, () -> go("Spectrum")); page.addView(more);

        head("Do something"); int left = Focus.left(this); String wa = Work.label(this);
        line("Work mode", wa.isEmpty() ? "Choose your work app once, then one tap opens it beside your hub" : wa + " and your hub side by side, focus for " + Work.minutes(this) + " minutes", "", () -> { if (Work.label(this).isEmpty()) go("Work mode"); else bismillah(() -> { android.widget.Toast.makeText(this, Work.start(this), android.widget.Toast.LENGTH_LONG).show(); }); });
        line(left > 0 ? "Focus is on" : "Focus timer", left > 0 ? left + (left == 1 ? " minute left" : " minutes left") : "Closes the apps that distract you", "", () -> go("Focus"));
        line("Look through the camera", "Point at a whiteboard, a page or code, and talk about it", "", () -> { if (Mind.box(this).getBoolean("eye", false)) startActivity(new Intent(this, Eye.class)); else go("Camera"); });
        if (BuildConfig.HANDS && Mind.box(this).getBoolean("air", false)) line(Air.on != null ? "Turn off hand control" : "Turn on hand control", Air.on != null ? "The front camera is on" : "Point, pinch and wave at the tablet", "", this::wave);
        page = hold;
    }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private void gap(int h) { page.addView(new View(this), new LinearLayout.LayoutParams(1, dp(h))); }
    private void quiet(String s) { TextView t = set(Look.text(this, 14, Look.SOFT), s); t.setPadding(0, dp(2), 0, dp(4)); t.setLineSpacing(0, 1.2f); page.addView(t); }
    /** One thing in a list. The whole line can be tapped. */
    private void line(String name, String about, String mark, Runnable go) {
        LinearLayout r = new LinearLayout(this), w = column(); r.setGravity(android.view.Gravity.CENTER_VERTICAL); r.setPadding(dp(14), dp(11), dp(14), dp(11)); r.setMinimumHeight(dp(56)); r.setClickable(true); r.setFocusable(true); r.setOnClickListener(v -> go.run());
        r.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x338ADCFF), null, new android.graphics.drawable.ColorDrawable(0xFFFFFFFF))); TextView n = set(Look.text(this, 15, Look.INK), name); n.setMaxLines(2); w.addView(n);
        if (!about.isEmpty()) { TextView t = set(Look.text(this, 13, Look.SOFT), about); t.setPadding(0, dp(2), 0, 0); w.addView(t); } r.addView(w, new LinearLayout.LayoutParams(0, -2, 1));
        if (!mark.isEmpty()) { TextView m = set(Look.text(this, 14, Look.BLUE), mark); m.setPadding(dp(12), 0, 0, 0); r.addView(m); } 
        View end = page.getChildAt(page.getChildCount() - 1); LinearLayout box; // lines after each other share one block
        if (end instanceof LinearLayout && "lines".equals(end.getTag())) { box = (LinearLayout) end; View d = new View(this); d.setBackgroundColor(Look.LINE); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))); p.leftMargin = dp(14); box.addView(d, p); }
        else { box = column(); box.setTag("lines"); box.setBackground(Look.box(this, Look.PANEL, 0, 14)); box.setClipToOutline(true); page.addView(box, new LinearLayout.LayoutParams(-1, -2)); }
        box.addView(r, new LinearLayout.LayoutParams(-1, -2));
    }
    /** How long is left, only when it is close. */
    static String soon(long at) { long m = (at - System.currentTimeMillis()) / 60000; return m < 60 ? Math.max(1, m) + " min" : m < 48 * 60 ? m / 60 + " h" : ""; }
    private void chip(Flow f, String s, Runnable go) { TextView b = Look.button(this, s, false); b.setOnClickListener(v -> go.run()); f.addView(b); }
    private void open(String url) { if (url.startsWith(Spectrum.site + "/")) try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); return; } catch (RuntimeException ignored) { } go("Spectrum"); }
    private void hey() { if (!has(Manifest.permission.RECORD_AUDIO)) { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1); return; } if (JarvisService.on != null) stopService(new Intent(this, JarvisService.class)); else startForegroundService(new Intent(this, JarvisService.class)); page.postDelayed(this::draw, 700); }
    private void talk() { if (!has(Manifest.permission.RECORD_AUDIO)) requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1); else startForegroundService(new Intent(this, JarvisService.class).setAction(JarvisService.TALK)); }
    private void wave() { startActivity(new Intent(this, Gate.class).setAction(Gate.AIR)); page.postDelayed(this::draw, 1500); }
    private void bismillah(Runnable go) { new AlertDialog.Builder(this).setTitle("Bismillah first, boss").setMessage("Say Bismillah, then start.").setPositiveButton("Start", (d, w) -> go.run()).setNegativeButton("Not now", null).show(); }

    /* ---------- settings ---------- */

    private void settings() {
        android.content.SharedPreferences b = Mind.box(this); boolean mic = has(Manifest.permission.RECORD_AUDIO); head("Settings");
        line("Permissions", "What Android lets Jarvis do", mic && Settings.canDrawOverlays(this) && (!BuildConfig.HANDS || Hands.on != null) ? "All set" : "Needs you", () -> go("Permissions"));
        line("Listening", "When the microphone waits for its name", b.getBoolean("charging", false) ? "While charging" : "", () -> go("Listening"));
        head("Turn on what you want");
        if (BuildConfig.HANDS) line("Takeover", "Jarvis uses the screen for you", on(b.getBoolean("takeover", false)), () -> go("Takeover"));
        line("Spectrum", "Deadlines and posts, checked every few hours", on(Spectrum.connected(this)), () -> go("Spectrum"));
        line("Floating button", "Talk from any app, without Hey Jarvis", on(b.getBoolean("bubble", false)), () -> go("Floating button"));
        line("Camera", "Jarvis sees what you point at", on(b.getBoolean("eye", false)), () -> go("Camera"));
        line("Work mode", "Your work app and hub side by side", Work.label(this), () -> go("Work mode"));
        line("Living core wallpaper", "Moves when Jarvis talks, brighter when deadlines pile up", on(walled()), () -> go("Wallpaper"));
        line("WhatsApp filter", "Holds back group chats", on(b.getBoolean("chatFilter", false)), () -> go("WhatsApp filter"));
        if (BuildConfig.HANDS) line("Hand control", "Point, pinch and wave at the front camera", on(b.getBoolean("air", false)), () -> go("Hand control"));
        head("How Jarvis thinks and sounds");
        line("Gemini", "Its main brain, online and free", on(Mind.ready(this)), () -> go("Gemini"));
        line("Its own brain", "The backup without internet", Local.here(this) ? on(b.getBoolean("local", true)) : "", () -> go("Its own brain"));
        line("Its own ears", "Hears you on this tablet", Ears.here(this) ? on(b.getBoolean("ears", true)) : "", () -> go("Its own ears"));
        line("Voice", "How it sounds and which language you speak", "", () -> go("Voice"));
        head("When something goes wrong"); line("What happened", "The last things Jarvis did, to copy and send", "", () -> go("What happened"));
        quiet("\nVersion " + BuildConfig.VERSION_NAME);
    }
    private static String on(boolean b) { return b ? "On" : ""; }

    private void permissions() {
        head("Permissions"); boolean mic = has(Manifest.permission.RECORD_AUDIO);
        row("Microphone", "To hear you", mic, () -> requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1));
        if (Build.VERSION.SDK_INT >= 33) row("Notifications", "Reminders, deadlines, and a button to turn listening off", has(Manifest.permission.POST_NOTIFICATIONS), () -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2));
        row("Show over other apps", "Lets the core appear, and lets Jarvis open apps for you", Settings.canDrawOverlays(this), () -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        row("Contacts", "To find who you want to call. Names stay on this tablet", has(Manifest.permission.READ_CONTACTS), () -> requestPermissions(new String[]{Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE}, 3));
        if (BuildConfig.HANDS) row("Jarvis hands", "To see the screen and tap", Hands.on != null, this::hands);
    }

    private void listening() {
        head("Listening"); boolean on = JarvisService.on != null, plug = Mind.box(this).getBoolean("charging", false);
        LinearLayout p = card(on ? "Hey Jarvis is on" : "Hey Jarvis is off", "It listens on this tablet only, and keeps going while its notification is showing. After a restart, open Jarvis once and turn it on again."); add(acts(p), on ? "Turn off" : "Turn on", !on, this::hey); gap(8);
        p = card("Only while charging", plug ? "The microphone rests when the cable is out. You can still tap to talk." : "Saves the battery. It then waits for its name only when the cable is in."); add(acts(p), plug ? "Turn off" : "Turn on", false, () -> { Mind.box(this).edit().putBoolean("charging", !plug).commit(); if (JarvisService.on != null) JarvisService.on.power(); draw(); });
    }

    private void spectrum() {
        head("Spectrum"); android.content.SharedPreferences b = Spectrum.box(this);
        if (!Spectrum.connected(this)) {
            LinearLayout p = card(checking ? "Connecting" : "Let Jarvis check Spectrum", "You sign in on Spectrum's own page, once. Jarvis then looks every few hours, tells you about new deadlines and posts, and warns you a day and three hours before each one. It only reads. It never sees your password and never signs you out.");
            if (!checking) add(acts(p), "Connect Spectrum", true, this::signIn); say(p); return;
        }
        long t = b.getLong("checked", 0); String bad = b.getString("trouble", ""); java.time.ZonedDateTime now = java.time.ZonedDateTime.now();
        LinearLayout p = card("Connected" + (b.getString("name", "").isEmpty() ? "" : " as " + b.getString("name", "")), t == 0 ? checking ? "Getting your deadlines" : "Not checked yet" : "Last checked " + When.say(java.time.Instant.ofEpochMilli(t).atZone(now.getZone()), now) + (bad.isEmpty() ? "" : ". The last try failed: " + bad));
        LinearLayout a = acts(p); add(a, checking ? "Checking" : "Check now", false, this::check); add(a, "Disconnect", false, () -> new AlertDialog.Builder(this).setTitle("Disconnect Spectrum?").setMessage("Jarvis forgets the connection on this tablet and stops checking. You stay signed in to Spectrum itself.").setPositiveButton("Disconnect", (d, w) -> { Spectrum.disconnect(this); draw(); }).setNegativeButton("Keep it", null).show()); say(p);
        List<Spectrum.Due> l = Spectrum.ahead(this); head("Due"); if (l.isEmpty()) quiet(t == 0 ? "Nothing here yet." : "Nothing is due.");
        for (Spectrum.Due d : l) line(d.name, When.say(d.when(), now) + (d.course.isEmpty() ? "" : ", " + d.course), soon(d.at), () -> open(d.url));
        org.json.JSONArray n = Spectrum.news(this); head("Posts from the last two weeks"); if (n.length() == 0) quiet("None.");
        for (int i = 0; i < n.length() && i < 20; i++) { org.json.JSONObject x = n.optJSONObject(i); line(x.optString("title"), x.optString("from") + ", " + java.time.Instant.ofEpochMilli(x.optLong("at")).atZone(now.getZone()).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.ENGLISH)), "", () -> new AlertDialog.Builder(this).setTitle(x.optString("title")).setMessage(x.optString("text")).setPositiveButton("Close", null).show()); }
    }
    private void say(LinearLayout p) { if (said.isEmpty()) return; TextView t = set(Look.text(this, 14, Look.BLUE), said); t.setPadding(0, dp(10), 0, 0); t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); p.addView(t); }
    private void signIn() {
        Uri u = Spectrum.signIn(this); said = "";
        try { new CustomTabsIntent.Builder().setDefaultColorSchemeParams(new CustomTabColorSchemeParams.Builder().setToolbarColor(Look.BACK).build()).build().launchUrl(this, u); } catch (RuntimeException e) { try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (RuntimeException x) { said = "I found no browser to open Spectrum with."; draw(); } }
    }
    /** Spectrum sends you back here after you sign in. */
    private void connect(String link) {
        String[] k = Spectrum.read(link, Spectrum.box(this).getString("passport", ""));
        if (k == null) { said = "That link had no Spectrum connection in it. Tap Connect Spectrum again."; return; }
        if (k[1].isEmpty()) { // started somewhere else, such as the hub, which wants you to paste it there
            new AlertDialog.Builder(this).setTitle("Is this for your hub?").setMessage("This sign-in was not started here. If you were connecting Spectrum in your hub, copy the link and paste it there. If you didn't do that, close this.").setPositiveButton("Copy the link", (d, w) -> { ClipData c = ClipData.newPlainText("Spectrum", link); if (Build.VERSION.SDK_INT >= 33) { android.os.PersistableBundle x = new android.os.PersistableBundle(); x.putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true); c.getDescription().setExtras(x); } getSystemService(ClipboardManager.class).setPrimaryClip(c); }).setNegativeButton("Close", null).show(); return;
        }
        checking = true; said = ""; new Thread(() -> { String bad = ""; try { org.json.JSONObject w = Spectrum.who(k[0]); Spectrum.keep(getApplicationContext(), k[0], w); bad = Spectrum.check(getApplicationContext()); Spectrum.warn(getApplicationContext()); } catch (Spectrum.Trouble e) { bad = e.getMessage(); } done(bad); }).start();
    }
    private void check() { if (checking) return; checking = true; said = ""; draw(); new Thread(() -> { String bad = Spectrum.check(getApplicationContext()); Spectrum.warn(getApplicationContext()); done(bad); }).start(); }
    private void done(String bad) { runOnUiThread(() -> { checking = false; said = bad; if (!isDestroyed()) draw(); }); }

    private void bubble() {
        head("Floating button"); boolean on = Mind.box(this).getBoolean("bubble", false), over = Settings.canDrawOverlays(this), alive = Hands.on != null || JarvisService.on != null;
        LinearLayout p = card(on ? "The core floats over your apps" : "A small core over your apps", "Tap it to talk, even when Hey Jarvis is off. Hold it to explain the screen, make a task from it, open the camera or start work mode. Drag it to either side." + (on && over && !alive ? " It shows when Jarvis hands or Hey Jarvis is on." : ""));
        add(acts(p), on ? "Turn off" : over ? "Turn on" : "Allow it first", !on, () -> { if (!over) { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); return; } Mind.box(this).edit().putBoolean("bubble", !on).commit(); Bubble.fresh(this); draw(); });
    }
    private boolean walled() { android.app.WallpaperInfo i = android.app.WallpaperManager.getInstance(this).getWallpaperInfo(); return i != null && i.getServiceName().equals(Wall.class.getName()); }
    private void wall() {
        head("Living core wallpaper"); boolean on = walled();
        LinearLayout p = card(on ? "It is your wallpaper" : "The core as your wallpaper", "It moves when Jarvis listens, thinks and talks. Each mark around it is something due in the next two days. It only draws while you can see it, so it uses little battery." + (on ? " To remove it, choose another wallpaper in Android's settings." : ""));
        if (!on) add(acts(p), "Choose it", true, () -> { try { startActivity(Wall.choose(this)); } catch (RuntimeException e) { try { startActivity(new Intent(android.app.WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)); } catch (RuntimeException x) { said = "This tablet has no page for live wallpapers."; draw(); } } }); say(p);
    }
    private void camera() {
        head("Camera"); boolean on = Mind.box(this).getBoolean("eye", false);
        LinearLayout p = card(on ? "Jarvis can look through the camera" : "Let Jarvis see what you point at", "Point it at a whiteboard, a page or broken code, and talk about it. Each time you ask, one picture goes to Google, which may use it to improve its products, so keep people and private papers out of it. Nothing is saved on the tablet.");
        LinearLayout a = acts(p); if (on) add(a, "Open the camera", true, () -> startActivity(new Intent(this, Eye.class))); add(a, on ? "Turn off" : "Turn on", !on, () -> { Mind.box(this).edit().putBoolean("eye", !on).commit(); draw(); if (!on) startActivity(new Intent(this, Eye.class)); });
    }
    private void work() {
        head("Work mode"); String l = Work.label(this); int m = Work.minutes(this);
        LinearLayout p = card(l.isEmpty() ? "Choose the app you work in" : l + " and your hub", "One tap, or \u201cJarvis, work mode\u201d, opens both side by side and starts the focus timer."); LinearLayout a = acts(p); if (!l.isEmpty()) add(a, "Start", true, () -> bismillah(() -> android.widget.Toast.makeText(this, Work.start(this), android.widget.Toast.LENGTH_LONG).show())); add(a, l.isEmpty() ? "Choose app" : "Change app", l.isEmpty(), this::workApp);
        head("How long"); LinearLayout t = new LinearLayout(this); for (int x : new int[]{25, 45, 60, 90}) add(t, x + " min", x == m, () -> { Mind.box(this).edit().putInt("workMinutes", x).commit(); draw(); }); page.addView(t);
    }
    private List<android.content.pm.ResolveInfo> installed() { List<android.content.pm.ResolveInfo> l = getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0); l.removeIf(x -> x.activityInfo.packageName.equals(getPackageName())); l.sort((x, y) -> x.loadLabel(getPackageManager()).toString().compareToIgnoreCase(y.loadLabel(getPackageManager()).toString())); return l; }
    private void workApp() { List<android.content.pm.ResolveInfo> l = installed(); String[] n = new String[l.size()]; for (int i = 0; i < n.length; i++) n[i] = l.get(i).loadLabel(getPackageManager()).toString(); new AlertDialog.Builder(this).setTitle("Which app do you work in?").setItems(n, (d, i) -> { Mind.box(this).edit().putString("workApp", l.get(i).activityInfo.packageName).commit(); draw(); }).setNegativeButton("Cancel", null).show(); }

    private void air() {
        head("Hand control"); boolean on = Mind.box(this).getBoolean("air", false), cam = has(Manifest.permission.CAMERA), going = Air.on != null; String no = Air.unfit(this);
        LinearLayout p = card(on ? going ? "The front camera is watching your hand" : "Hand control is ready" : "Move the tablet with your hand", "Point with one finger to move the ring. Pinch your thumb and finger to tap, hold the pinch to press and hold, or move while pinching to slide. Wave an open hand up or down to scroll. The camera picture stays on this tablet and is never saved. It uses a lot of battery, so turn it off when you're done." + (no.isEmpty() ? "" : " " + no));
        LinearLayout a = acts(p); if (on && no.isEmpty()) add(a, going ? "Stop" : "Start", !going, () -> { if (!cam) requestPermissions(new String[]{Manifest.permission.CAMERA}, 4); else wave(); });
        add(a, on ? "Turn off" : "Turn on", !on, () -> { Mind.box(this).edit().putBoolean("air", !on).commit(); if (on) stopService(new Intent(this, Air.class)); else if (!cam) requestPermissions(new String[]{Manifest.permission.CAMERA}, 4); draw(); });
    }

    private void happened() {
        head("What happened"); log = Look.text(this, 13, Look.SOFT); log.setLineSpacing(0, 1.25f); log.setText(Log.all()); LinearLayout box = Look.panel(this); box.addView(log); page.addView(box);
        LinearLayout copy = new LinearLayout(this); copy.setPadding(0, dp(10), 0, 0); add(copy, "Copy results", false, () -> { getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Jarvis", report())); Log.add("Copied"); }); page.addView(copy);
        quiet("\nThe results can show names and words from your screen. Check them before you share.");
    }

    /** Lets you hear the voices, keep the ones you like, and say which language you speak. */
    private void sound() {
        head("Voice");
        LinearLayout p = Look.panel(this);
        p.setOrientation(LinearLayout.VERTICAL);
        android.content.SharedPreferences box = Mind.box(this);
        boolean id = box.getString("speak", "en-US").equals("id-ID");
        TextView now = Look.text(this, 13, Look.SOFT);
        now.setText("Turn up the media volume to hear it. It reads Indonesian with an Indonesian voice.");
        now.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        p.addView(set(Look.text(this, 15, Look.INK), "How it sounds")); p.addView(now);
        LinearLayout a = new LinearLayout(this); a.setPadding(0, Look.dp(this, 12), 0, Look.dp(this, 16));
        add(a, "Hear it", false, () -> hear(now, false, id));
        add(a, "Next English voice", false, () -> hear(now, true, false));
        add(a, "Next Indonesian voice", false, () -> hear(now, true, true));
        p.addView(a);
        p.addView(set(Look.text(this, 15, Look.INK), id ? "It listens for Indonesian" : "It listens for English"));
        p.addView(set(Look.text(this, 13, Look.SOFT), "Pick the one you speak most. You can also just ask Jarvis to switch."));
        LinearLayout e = new LinearLayout(this); e.setPadding(0, Look.dp(this, 12), 0, 0);
        add(e, id ? "Switch to English" : "Switch to Indonesian", false, () -> { box.edit().putString("speak", id ? "en-US" : "id-ID").apply(); draw(); });
        p.addView(e);
        page.addView(p);
    }

    private void hear(TextView now, boolean next, boolean id) {
        if (voice == null) { voice = new android.speech.tts.TextToSpeech(this, s -> runOnUiThread(() -> { if (s == android.speech.tts.TextToSpeech.SUCCESS) sample(now, next, id); else { now.setText("This tablet has no voice for speaking."); voice = null; } }), Voices.ENGINE); return; }
        sample(now, next, id);
    }

    private void sample(TextView now, boolean next, boolean id) {
        android.speech.tts.Voice v = next ? Voices.next(voice, this, id) : Voices.use(voice, this, id);
        now.setText(v == null ? "I can only find the tablet's normal voice. Install Speech Services by Google from the Play Store for more." : "Now playing " + v.getName() + (next ? ". It is saved." : ""));
        voice.speak(id ? "Selamat malam, bos. Jarvis di sini, siap membantu." : "Good evening, boss. Jarvis here, ready when you are.", android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "sample");
    }

    private void takeover() {
        if (!BuildConfig.HANDS) return;
        head("Takeover");
        android.content.SharedPreferences box = Mind.box(this);
        boolean on = box.getBoolean("takeover", false);
        LinearLayout p = Look.panel(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.addView(set(Look.text(this, 15, Look.INK), on ? "Jarvis may use your screen" : "Let Jarvis use your screen"));
        p.addView(set(Look.text(this, 13, Look.SOFT), "Say \u201cJarvis, take over\u201d and the job. It then sees your screen: pictures of it, and the words on it, go to Gemini when you ask for something, and Google may use it to improve its products, so don't use it with private things open. It asks before it sends, deletes, pays or calls, and stays out of banking and password apps. Touch the screen to take back control."));
        LinearLayout a = new LinearLayout(this); a.setPadding(0, Look.dp(this, 12), 0, 0);
        add(a, on ? "Turn off Takeover" : "Turn on Takeover", false, () -> { box.edit().putBoolean("takeover", !on).apply(); draw(); });
        p.addView(a);
        page.addView(p);
    }

    private void mind() {
        head("Gemini");
        android.content.SharedPreferences box = Mind.box(this);
        LinearLayout p = Look.panel(this);
        p.setOrientation(LinearLayout.VERTICAL);
        if (Mind.ready(this)) {
            p.addView(set(Look.text(this, 15, Look.INK), "Gemini is connected"));
            p.addView(set(Look.text(this, 13, Look.SOFT), "What you say after Hey Jarvis goes to Google, which may use it to improve its products. Don't say anything private."));
            java.util.List<String> f = Mind.facts(box);
            if (!f.isEmpty()) p.addView(set(Look.text(this, 13, Look.SOFT), "\nIt remembers:\n" + String.join("\n", f)));
            LinearLayout a = new LinearLayout(this); a.setPadding(0, Look.dp(this, 12), 0, 0);
            if (!f.isEmpty()) add(a, "Forget all", false, () -> { Mind.keep(box, new java.util.ArrayList<>()); draw(); });
            add(a, "Remove key", false, () -> { box.edit().remove("key").apply(); draw(); });
            p.addView(a);
        } else {
            p.addView(set(Look.text(this, 15, Look.INK), "Add your free Gemini key"));
            p.addView(set(Look.text(this, 13, Look.SOFT), "Without it, Jarvis only knows a few fixed phrases. Get a key from Google AI Studio, copy it, then paste it here. It stays on this tablet."));
            EditText k = new EditText(this);
            k.setHint("Gemini key"); k.setTextColor(Look.INK); k.setHintTextColor(Look.SOFT); k.setTextSize(16); k.setSingleLine(true); k.setBackground(Look.box(this, Look.BACK, Look.LINE, 10)); k.setPadding(Look.dp(this, 12), Look.dp(this, 11), Look.dp(this, 12), Look.dp(this, 11));
            k.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); k.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
            LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(-1, -2); kp.topMargin = Look.dp(this, 12); p.addView(k, kp);
            CheckBox free = new CheckBox(this); free.setText("The key says Free tier, and I have not set up billing for it"); free.setTextColor(Look.INK); free.setTextSize(14); free.setMinHeight(Look.dp(this, 48)); p.addView(free);
            TextView err = Look.text(this, 14, Look.BLUE); err.setVisibility(View.GONE); err.setPadding(0, 0, 0, Look.dp(this, 10)); err.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); p.addView(err);
            LinearLayout a = new LinearLayout(this);
            add(a, "Save key", true, () -> {
                String key = k.getText().toString().trim();
                err.setVisibility(View.VISIBLE);
                if (!key.matches("[\\w.-]{10,300}")) { err.setText("Paste the whole key, with no spaces."); return; }
                if (!free.isChecked()) { err.setText("Check that it says Free tier first, so it can never cost you money."); return; }
                err.setText("Checking");
                new Thread(() -> { String bad = Mind.check(key); runOnUiThread(() -> { if (bad != null) { err.setText(bad); return; } box.edit().putString("key", key).apply(); Log.add("Gemini is connected"); draw(); }); }).start();
            });
            add(a, "Get a free key", false, () -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey"))));
            p.addView(a);
        }
        page.addView(p);
    }

    private LinearLayout card(String title, String about) {
        LinearLayout p = Look.panel(this); p.setOrientation(LinearLayout.VERTICAL);
        p.addView(set(Look.text(this, 15, Look.INK), title)); if (!about.isEmpty()) p.addView(set(Look.text(this, 13, Look.SOFT), about)); page.addView(p); return p;
    }
    private LinearLayout acts(LinearLayout p) { LinearLayout a = new LinearLayout(this); a.setPadding(0, Look.dp(this, 12), 0, 0); p.addView(a); return a; }

    private void reminders() {
        head("Reminders");
        java.util.List<Remind.One> l = Remind.all(this); java.time.ZonedDateTime now = java.time.ZonedDateTime.now();
        LinearLayout p = card(l.isEmpty() ? "Nothing to remember right now" : l.size() == 1 ? "1 reminder" : l.size() + " reminders", "Say \u201cJarvis, remind me to call mum tomorrow at 9\u201d, or type it here.");
        for (Remind.One x : l) {
            LinearLayout r = new LinearLayout(this), t = new LinearLayout(this); r.setGravity(android.view.Gravity.CENTER_VERTICAL); r.setPadding(0, Look.dp(this, 12), 0, 0); t.setOrientation(LinearLayout.VERTICAL);
            t.addView(set(Look.text(this, 15, Look.INK), x.text)); t.addView(set(Look.text(this, 13, Look.SOFT), When.say(x.when(), now) + (x.repeat.isEmpty() ? "" : x.repeat.equals("day") ? ", every day" : x.repeat.equals("week") ? ", every week" : ", every weekday")));
            r.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); TextView d = Look.button(this, "Delete", false); d.setContentDescription("Delete " + x.text); d.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("Delete this reminder?").setMessage(x.text).setPositiveButton("Delete", (q, w) -> { Remind.remove(this, x.id); draw(); }).setNegativeButton("Keep it", null).show()); r.addView(d); p.addView(r);
        }
        EditText e = new EditText(this); e.setHint("Submit the ERD on Friday at 5 pm"); e.setTextColor(Look.INK); e.setHintTextColor(Look.SOFT); e.setTextSize(16); e.setSingleLine(true); e.setBackground(Look.box(this, Look.BACK, Look.LINE, 10)); e.setPadding(Look.dp(this, 14), Look.dp(this, 12), Look.dp(this, 14), Look.dp(this, 12));
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-1, -2); ep.topMargin = Look.dp(this, 14); p.addView(e, ep);
        TextView err = Look.text(this, 14, Look.BLUE); err.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); err.setVisibility(View.GONE); err.setPadding(0, Look.dp(this, 8), 0, 0); p.addView(err);
        add(acts(p), "Add reminder", true, () -> {
            When w = When.read("remind me " + e.getText(), java.time.ZonedDateTime.now()); String no = w.what.isEmpty() ? "Write what to remember." : w.over ? "That time has already passed." : w.at == null ? "Add a time, such as tomorrow at 9 am." : "";
            if (!no.isEmpty()) { err.setText(no); err.setVisibility(View.VISIBLE); return; }
            Remind.add(this, w.what, w.at, w.repeat); draw();
        });
    }

    private void focus() {
        head("Focus");
        int left = Focus.left(this), n = Focus.blocked(this).size();
        LinearLayout p = card(left > 0 ? left + (left == 1 ? " minute left" : " minutes left") : "Focus timer", n == 0 ? "Choose the apps that distract you. They close by themselves while focus is on." : (n == 1 ? "1 app is" : n + " apps are") + " blocked while focus is on." + (Hands.on == null ? " Turn on Jarvis hands first, or it can't close them." : ""));
        LinearLayout a = acts(p);
        if (left > 0) add(a, "End focus", true, () -> { Focus.stop(this); draw(); }); else for (int m : new int[]{25, 45, 60}) add(a, m + " min", m == 25, () -> { android.widget.Toast.makeText(this, Focus.start(this, m), android.widget.Toast.LENGTH_LONG).show(); draw(); });
        add(a, "Choose apps", false, this::distracting);
    }
    private void distracting() {
        java.util.List<android.content.pm.ResolveInfo> l = getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0); l.removeIf(x -> x.activityInfo.packageName.equals(getPackageName()) || x.activityInfo.packageName.equals("com.android.settings"));
        java.util.Set<String> on = Focus.blocked(this); l.sort((x, y) -> { boolean a = on.contains(x.activityInfo.packageName), b = on.contains(y.activityInfo.packageName); return a != b ? a ? -1 : 1 : x.loadLabel(getPackageManager()).toString().compareToIgnoreCase(y.loadLabel(getPackageManager()).toString()); });
        String[] names = new String[l.size()]; boolean[] tick = new boolean[l.size()]; for (int i = 0; i < names.length; i++) { names[i] = l.get(i).loadLabel(getPackageManager()).toString(); tick[i] = on.contains(l.get(i).activityInfo.packageName); }
        new AlertDialog.Builder(this).setTitle("Block while I focus").setMultiChoiceItems(names, tick, (d, i, y) -> { if (y) on.add(l.get(i).activityInfo.packageName); else on.remove(l.get(i).activityInfo.packageName); }).setPositiveButton("Save", (d, w) -> { Mind.box(this).edit().putStringSet("distracting", on).apply(); draw(); }).setNegativeButton("Cancel", null).show();
    }

    private void chats() {
        head("WhatsApp filter");
        android.content.SharedPreferences b = Mind.box(this); boolean may = getSystemService(android.app.NotificationManager.class).isNotificationListenerAccessGranted(new android.content.ComponentName(this, Chats.class)), on = may && b.getBoolean("chatFilter", false);
        java.util.Map<String, Boolean> known = Chats.known(this); java.util.Map<String, Integer> held = Chats.held(this); int sum = 0; for (int x : held.values()) sum += x;
        LinearLayout p = card(on ? "Groups are held back" : "Quiet the group chats", !may ? "People still come through. Groups don't, unless you choose them. Held messages stay unread in WhatsApp. Jarvis only looks at WhatsApp's notifications, and nothing leaves this tablet." : on ? (sum == 0 ? "Nothing held back yet." : sum + (sum == 1 ? " message" : " messages") + " held back: " + held.toString().replaceAll("[{}]", "").replace("=", " ")) : "It is off. All notifications come through.");
        LinearLayout a = acts(p);
        if (!may) { add(a, "Allow it", false, () -> new AlertDialog.Builder(this).setTitle("Let Jarvis see notifications?").setMessage("On the next page, turn on Jarvis WhatsApp filter.\n\nIf Android says the setting is restricted: open Settings, Apps, Jarvis, the three dots, Allow restricted settings. Then come back.").setPositiveButton("Open settings", (d, w) -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))).setNegativeButton("Not now", null).show()); return; }
        add(a, on ? "Turn off" : "Turn on", !on, () -> { b.edit().putBoolean("chatFilter", !on).apply(); draw(); });
        if (!known.isEmpty()) add(a, "Choose chats", false, () -> {
            String[] names = known.keySet().toArray(new String[0]), show = new String[names.length]; boolean[] tick = new boolean[names.length]; for (int i = 0; i < names.length; i++) { show[i] = names[i] + (known.get(names[i]) ? " (group)" : ""); tick[i] = Chats.comes(b, names[i], known.get(names[i])); }
            new AlertDialog.Builder(this).setTitle("Who may come through?").setMultiChoiceItems(show, tick, (d, i, y) -> Chats.choose(b, names[i], y)).setPositiveButton("Done", (d, w) -> draw()).show();
        });
        if (sum > 0) add(a, "Clear the count", false, () -> { Chats.clear(this); draw(); });
    }

    /** Its own ears, which run on the tablet. */
    private void ears() {
        head("Its own ears");
        LinearLayout p = Look.panel(this); p.setOrientation(LinearLayout.VERTICAL);
        android.content.SharedPreferences box = Mind.box(this);
        LinearLayout a = new LinearLayout(this); a.setPadding(0, Look.dp(this, 12), 0, 0);
        boolean here = Ears.here(this), on = box.getBoolean("ears", true), going = box.getLong("earsFetch", -1) >= 0;
        p.addView(set(Look.text(this, 15, Look.INK), !here ? "Give Jarvis better ears" : on ? "It listens with its own ears" : "Its own ears are off"));
        TextView now = Look.text(this, 13, Look.SOFT); now.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); p.addView(now);
        if (here) {
            now.setText(!Ears.trouble.isEmpty() ? Ears.trouble : !box.getString("speak", "en-US").startsWith("en") ? "They only know English, so the tablet's speech service is listening while you use Indonesian." : "They know the names on your screen and in your contacts, and no sound leaves this tablet." + (Ears.took > 0 ? String.format(java.util.Locale.US, " The last sentence took %.1f s.", Ears.took) : ""));
            add(a, on ? "Turn off" : "Turn on", !on, () -> { Ears.trouble = ""; box.edit().putBoolean("ears", !on).remove("earsTrying").apply(); if (on) new Thread(Ears::close).start(); draw(); });
            add(a, "Delete them", false, () -> new AlertDialog.Builder(this).setTitle("Delete its ears?").setMessage("This frees 650 MB. You can download them again later.").setPositiveButton("Delete", (d, w) -> new Thread(() -> { Ears.delete(this); runOnUiThread(this::draw); }).start()).setNegativeButton("Keep them", null).show());
        } else if (going) { followEars(now); add(a, "Stop the download", false, () -> { Ears.cancel(this); draw(); }); }
        else {
            String no = Ears.unfit(this);
            now.setText(!no.isEmpty() ? no : (Ears.trouble.isEmpty() ? "" : Ears.trouble + " ") + "A free 650 MB download over Wi-Fi, once. It hears English and names much better than the tablet does, and works without internet.");
            if (no.isEmpty()) add(a, "Download them", true, () -> { Ears.download(this); draw(); });
        }
        p.addView(a); page.addView(p);
    }
    private void followEars(TextView now) {
        now.setText(Ears.progress(this, () -> runOnUiThread(() -> { if (!isDestroyed()) draw(); })));
        if (Mind.box(this).getLong("earsFetch", -1) < 0) { draw(); return; }
        now.postDelayed(() -> { if (now.isAttachedToWindow()) followEars(now); }, 1500);
    }

    /** Its own brain, which runs on the tablet. */
    private void brain() {
        head("Its own brain");
        LinearLayout p = Look.panel(this); p.setOrientation(LinearLayout.VERTICAL);
        android.content.SharedPreferences box = Mind.box(this);
        LinearLayout a = new LinearLayout(this); a.setPadding(0, Look.dp(this, 12), 0, 0);
        boolean here = Local.here(this), on = box.getBoolean("local", true), going = box.getLong("fetch", -1) >= 0;
        p.addView(set(Look.text(this, 15, Look.INK), !here ? "Give Jarvis a brain on this tablet" : on ? "It thinks on this tablet" : "Its own brain is off"));
        TextView now = Look.text(this, 13, Look.SOFT); now.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); p.addView(now);
        if (here) {
            now.setText(Local.trouble.isEmpty() ? "The backup, for when there is no internet or Gemini's free messages run out. Gemini is much cleverer, so it goes first. What the backup hears stays on this tablet." : Local.trouble);
            if (on) add(a, "Test its speed", false, () -> { now.setText("Waking it up. The first time it tries both chips of your tablet, which can take a few minutes. If Jarvis closes by itself, open it and tap this again."); speed(now); });
            add(a, on ? "Turn off" : "Turn on", !on, () -> { Local.trouble = ""; box.edit().putBoolean("local", !on).apply(); if (on) new Thread(Local::close).start(); draw(); });
            add(a, "Delete it", false, () -> new AlertDialog.Builder(this).setTitle("Delete its brain?").setMessage("This frees 2.5 GB. You can download it again later.").setPositiveButton("Delete", (d, w) -> { new Thread(() -> { Local.delete(this); runOnUiThread(this::draw); }).start(); }).setNegativeButton("Keep it", null).show());
        } else if (going) { follow(now); add(a, "Stop the download", false, () -> { Local.cancel(this); draw(); }); }
        else {
            String no = Local.unfit(this);
            now.setText(!no.isEmpty() ? no : (Local.trouble.isEmpty() ? "" : Local.trouble + " ") + "A free 2.5 GB download over Wi-Fi, once. After that it works without internet, has no daily limit, and what you say to it stays here.");
            if (no.isEmpty()) add(a, "Download it", true, () -> { Local.download(this); draw(); });
        }
        p.addView(a); page.addView(p);
    }
    private void follow(TextView now) {
        String s = Local.progress(this, () -> runOnUiThread(() -> { if (!isDestroyed()) draw(); }));
        now.setText(s);
        if (Mind.box(this).getLong("fetch", -1) < 0) { draw(); return; }
        now.postDelayed(() -> { if (now.isAttachedToWindow()) follow(now); }, 1500);
    }
    private void speed(TextView now) {
        Local.wake(getApplicationContext(), !Mind.box(this).contains("chip"));
        new Thread(() -> {
            for (int i = 0; i < 480 && Local.loading; i++) android.os.SystemClock.sleep(500);
            String s; try { Local.Answer x = Local.think("what is a primary key"), y = Local.think("turn the volume down a bit"); s = String.format(java.util.Locale.US, "A command takes %.1f s and an answer %.1f s. It runs on the %s and can%s see the screen. It said: %s", y.seconds, x.seconds, Local.fast ? "graphics chip" : "main chip", Local.sight ? "" : "not", x.words); Log.add("Own brain speed: command " + y.seconds + " s, answer " + x.seconds + " s, " + (Local.fast ? "graphics" : "main") + " chip, eyes " + (Local.sight ? "on" : "off")); } catch (Throwable e) { s = Local.trouble.isEmpty() ? "It isn't awake yet. Try again in a moment." : Local.trouble; }
            String t = s; runOnUiThread(() -> now.setText(t));
        }).start();
    }

    private void hands() {
        new AlertDialog.Builder(this).setTitle("Let Jarvis see and tap?")
            .setMessage(getString(R.string.hands_about) + "\n\nOn the next page, tap Installed apps, then Jarvis hands, and turn it on.\n\nIf Android says the setting is restricted: open Settings, Apps, Jarvis, tap the three dots at the top, choose Allow restricted settings, then try again.")
            .setPositiveButton("Open settings", (d, w) -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).setNegativeButton("Not now", null).show();
    }

    private String report() {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(m);
        String w; try { w = getPackageManager().getPackageInfo(Calls.WHATSAPP, 0).versionName; } catch (PackageManager.NameNotFoundException e) { w = "not installed"; }
        return "Jarvis " + (BuildConfig.HANDS ? "full" : "lite") + " " + BuildConfig.VERSION_NAME + "\n" + Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + "\nRAM: " + Math.round(m.totalMem / 1e9) + " GB, chip: " + (Build.VERSION.SDK_INT >= 31 ? Build.SOC_MODEL : Build.HARDWARE)
            + "\nSpeech service: " + (SpeechRecognizer.isRecognitionAvailable(this) ? "yes" : "no") + (Build.VERSION.SDK_INT >= 31 ? ", offline: " + (SpeechRecognizer.isOnDeviceRecognitionAvailable(this) ? "yes" : "no") : "") + "\nWhatsApp: " + w
            + "\nMicrophone " + has(Manifest.permission.RECORD_AUDIO) + ", over apps " + Settings.canDrawOverlays(this) + ", contacts " + has(Manifest.permission.READ_CONTACTS) + ", hands " + (Hands.on != null)
            + "\nOwn brain: " + (!Local.here(this) ? "not downloaded" : !Mind.box(this).getBoolean("local", true) ? "off" : Local.ready() ? "awake" : "asleep") + (Local.trouble.isEmpty() ? "" : ", " + Local.trouble) + ", free memory " + Math.round(m.availMem / 1e8) / 10.0 + " GB\n\n" + Log.all();
    }

    private static TextView set(TextView t, String s) { t.setText(s); return t; }
    private void head(String s) { head(s, false); }
    /** The first heading on a settings page is its title. */
    private void head(String s, boolean top) { boolean title = first && !at.equals("Home"); first = false; TextView t = set(title ? Look.text(this, 24, Look.INK) : Look.text(this, 14, Look.SOFT), s); t.setPadding(0, title ? dp(18) : top ? 0 : dp(26), 0, title ? dp(14) : dp(8)); if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true); page.addView(t); }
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
