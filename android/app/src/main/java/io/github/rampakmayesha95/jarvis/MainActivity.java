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

/** The test screen: turn things on one at a time, try them, and copy the result. */
public class MainActivity extends Activity {
    private LinearLayout page;
    private TextView log;
    private android.speech.tts.TextToSpeech voice;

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
    @Override protected void onDestroy() { if (voice != null) voice.shutdown(); super.onDestroy(); }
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

        reminders();
        focus();
        chats();
        mind();
        ears(); brain();
        takeover();
        sound();
        head("Try it");
        boolean on = JarvisService.on != null;
        LinearLayout acts = new LinearLayout(this);
        add(acts, on ? "Turn off Hey Jarvis" : "Turn on Hey Jarvis", !on, () -> { if (!mic) { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1); return; } if (JarvisService.on != null) stopService(new Intent(this, JarvisService.class)); else startForegroundService(new Intent(this, JarvisService.class)); page.postDelayed(this::draw, 700); });
        add(acts, "Talk now", false, () -> { if (!mic) requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1); else startForegroundService(new Intent(this, JarvisService.class).setAction(JarvisService.TALK)); });
        page.addView(acts);
        TextView tips = Look.text(this, 15, Look.INK);
        tips.setLineSpacing(0, 1.35f);
        tips.setPadding(0, Look.dp(this, 14), 0, Look.dp(this, 12));
        tips.setText("\u201cJarvis\u201d, \u201cHey Jarvis\u201d or \u201cGood morning, Jarvis\u201d, then:\n\u201cOpen YouTube\u201d\n" + (BuildConfig.HANDS ? "\u201cWhat's on my screen?\u201d\n\u201cScroll down\u201d\n\u201cTap search\u201d\n" : "") + "\u201cCall (name) on WhatsApp\u201d, then \u201cyes\u201d or \u201cno\u201d" + (Mind.ready(this) ? "\n\nOr just talk:\n\u201cI have three assignments and no energy. What do I do?\u201d\n\u201cExplain normalisation like I'm five\u201d\n\u201cTell Ahmad I'm running late\u201d\n\u201cRemember my supervisor is Dr Lim\u201d" : ""));
        page.addView(tips);
        page.addView(set(Look.text(this, 13, Look.SOFT), "You can close this from recent apps. It keeps listening while its notification is showing. After a restart, open this once and turn it on again.\n"));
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

    /** Lets you hear the voices, keep the ones you like, and say which language you speak. */
    private void sound() {
        head("Its voice and ears");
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
        head("Its mind");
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
        if (!may) { add(a, "Allow it", false, () -> new AlertDialog.Builder(this).setTitle("Let Jarvis see notifications?").setMessage("On the next page, turn on Jarvis WhatsApp filter.\n\nIf Android says the setting is restricted: open Settings, Apps, Jarvis test, the three dots, Allow restricted settings. Then come back.").setPositiveButton("Open settings", (d, w) -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))).setNegativeButton("Not now", null).show()); return; }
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
            + "\nMicrophone " + has(Manifest.permission.RECORD_AUDIO) + ", over apps " + Settings.canDrawOverlays(this) + ", contacts " + has(Manifest.permission.READ_CONTACTS) + ", hands " + (Hands.on != null)
            + "\nOwn brain: " + (!Local.here(this) ? "not downloaded" : !Mind.box(this).getBoolean("local", true) ? "off" : Local.ready() ? "awake" : "asleep") + (Local.trouble.isEmpty() ? "" : ", " + Local.trouble) + ", free memory " + Math.round(m.availMem / 1e8) / 10.0 + " GB\n\n" + Log.all();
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
