package io.github.rampakmayesha95.jarvis;

import android.annotation.SuppressLint;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Waits for "Hey Jarvis", listens to one request, asks when it matters, then does it. */
public class JarvisService extends Service {
    static final String TALK = "talk", OFF = "off";
    static JarvisService on;
    private static final float SURE = .5f;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile Thread ear;
    private SpeechRecognizer speech;
    private TextToSpeech voice;
    private boolean voiceReady, busy, wakeOn;
    private Runnable afterSpeaking, pending;
    private Command.Kind which; // set while waiting for you to say which person
    private int turn;
    private LinearLayout panel;
    private CoreView core;
    private TextView line, sub;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        on = this;
        voice = new TextToSpeech(this, s -> { voiceReady = s == TextToSpeech.SUCCESS; if (voiceReady) voice.setLanguage(Locale.US); Log.add(voiceReady ? "Voice ready" : "This tablet has no voice for speaking"); });
        voice.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { }
            @Override public void onDone(String id) { ui.post(() -> spoken(id)); }
            @Override public void onError(String id) { ui.post(() -> spoken(id)); }
        });
    }

    @Override public int onStartCommand(Intent i, int f, int id) {
        String a = i == null ? null : i.getAction();
        if (OFF.equals(a)) { stopSelf(); return START_NOT_STICKY; }
        try {
            if (Build.VERSION.SDK_INT >= 30) startForeground(1, note(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE); else startForeground(1, note());
        } catch (RuntimeException e) { Log.add("Android did not allow the microphone: " + e.getClass().getSimpleName()); stopSelf(); return START_NOT_STICKY; }
        if (TALK.equals(a)) wake(); else { wakeOn = true; rest(); }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        on = null; wakeOn = false; turn++;
        deaf(); hide();
        if (speech != null) speech.destroy();
        voice.shutdown();
        ui.removeCallbacksAndMessages(null);
        Log.add("Hey Jarvis is off. The microphone is off.");
        super.onDestroy();
    }

    private Notification note() {
        NotificationManager m = getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel("ear", "Hey Jarvis", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE), talk = PendingIntent.getService(this, 1, new Intent(this, JarvisService.class).setAction(TALK), PendingIntent.FLAG_IMMUTABLE), off = PendingIntent.getService(this, 2, new Intent(this, JarvisService.class).setAction(OFF), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "ear").setSmallIcon(R.drawable.ic_core).setContentTitle("Say \"Hey Jarvis\"").setContentText("Listening on this tablet only").setContentIntent(open).setOngoing(true).setColor(0xFF0B6A94)
            .addAction(new Notification.Action.Builder(null, "Talk now", talk).build()).addAction(new Notification.Action.Builder(null, "Turn off", off).build()).build();
    }

    /* ---------- waiting for its name ---------- */

    private void rest() {
        busy = false; pending = null; which = null;
        hide();
        if (!wakeOn) { stopSelf(); return; }
        if (ear != null) return;
        Thread t = new Thread(this::listen, "ear");
        ear = t;
        t.start();
    }

    private void deaf() {
        Thread t = ear;
        ear = null;
        if (t != null) try { t.join(600); } catch (InterruptedException ignored) { }
    }

    private byte[] model(String name) throws IOException {
        try (InputStream in = getAssets().open(name)) { ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[65536]; int n; while ((n = in.read(x)) > 0) b.write(x, 0, n); return b.toByteArray(); }
    }

    @SuppressLint("MissingPermission")
    private void listen() {
        Thread me = Thread.currentThread();
        AudioManager am = getSystemService(AudioManager.class);
        AudioRecord mic = null;
        boolean called = false;
        try (WakeWord w = new WakeWord(model("melspectrogram.onnx"), model("embedding_model.onnx"), model("hey_jarvis.onnx"))) {
            short[] step = new short[WakeWord.STEP];
            long spent = 0, steps = 0;
            while (ear == me) {
                if (am.getMode() != AudioManager.MODE_NORMAL) { // you are on a call, so let go of the microphone
                    if (mic != null) { mic.stop(); mic.release(); mic = null; Log.add("On a call, so not listening"); }
                    Thread.sleep(1500);
                    continue;
                }
                if (mic == null) {
                    mic = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, WakeWord.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(AudioRecord.getMinBufferSize(WakeWord.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), WakeWord.STEP * 16));
                    mic.startRecording();
                    if (mic.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) throw new IllegalStateException("microphone busy");
                    w.reset();
                    Log.add("Waiting for \"Hey Jarvis\"");
                }
                int got = 0;
                while (got < step.length && ear == me) { int n = mic.read(step, got, step.length - got); if (n < 0) throw new IllegalStateException("microphone " + n); got += n; }
                long t = System.nanoTime();
                float sure = w.hear(step);
                spent += System.nanoTime() - t;
                if (++steps == 250) Log.add(String.format(Locale.US, "Listening uses %.1f ms of every 80 ms", spent / 1e6 / steps));
                if (sure > .2f) Log.add(String.format(Locale.US, "Heard something like Hey Jarvis: %.0f%%", sure * 100));
                if (sure > SURE && ear == me) { ear = null; called = true; break; }
            }
        } catch (InterruptedException ignored) {
        } catch (Exception | UnsatisfiedLinkError e) {
            Log.add("Listening stopped: " + e.getClass().getSimpleName() + " " + e.getMessage());
            if (ear == me) { ear = null; ui.post(this::stopSelf); }
        } finally { if (mic != null) { try { mic.stop(); } catch (IllegalStateException ignored) { } mic.release(); } if (called) ui.post(() -> { if (on == this) wake(); }); }
    }

    /* ---------- one conversation ---------- */

    void wake() {
        if (busy) return;
        busy = true; pending = null; which = null;
        deaf();
        Log.add("Awake");
        show("Yes, boss?", "");
        hearWords();
    }

    void cancel() { turn++; if (speech != null) speech.cancel(); voice.stop(); afterSpeaking = null; Log.add("Stopped"); rest(); }

    private void hearWords() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { say("This tablet has no speech service, so I can't understand words yet.", this::rest); return; }
        int mine = ++turn;
        if (core != null) core.mode(CoreView.LISTEN);
        if (speech != null) speech.destroy();
        speech = SpeechRecognizer.createSpeechRecognizer(this);
        speech.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle b) { if (mine == turn && sub != null) sub.setText("Listening"); }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float db) { if (mine == turn && core != null) core.level((db + 2) / 12); }
            @Override public void onBufferReceived(byte[] b) { }
            @Override public void onEndOfSpeech() { if (mine == turn && core != null) core.mode(CoreView.THINK); }
            @Override public void onPartialResults(Bundle b) { if (mine == turn) { String s = first(b); if (!s.isEmpty() && line != null) line.setText(s); } }
            @Override public void onEvent(int t, Bundle b) { }
            @Override public void onResults(Bundle b) { if (mine != turn) return; turn++; String s = first(b); if (s.isEmpty()) missed(); else heard(s); }
            @Override public void onError(int e) { if (mine != turn) return; turn++; Log.add("Speech error " + e); if (e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) missed(); else say(e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ? "I need internet to understand words." : "The speech service had a problem.", JarvisService.this::rest); }
        });
        speech.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true).putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName()));
    }

    private static String first(Bundle b) { ArrayList<String> l = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); return l == null || l.isEmpty() ? "" : l.get(0).trim(); }

    private void missed() { say(pending != null ? "I didn't hear a yes, so I won't do it." : "I didn't catch that.", this::rest); }

    void heard(String s) {
        Log.add("You said: " + s);
        if (line != null) line.setText(s);
        if (pending != null) {
            Runnable go = pending;
            pending = null;
            if (Command.yes(s)) go.run(); else say("Okay, I won't.", this::rest);
            return;
        }
        Command c = Command.parse(s);
        if (which != null && c.kind != Command.Kind.STOP) { Command.Kind k = which; which = null; call(c.kind == Command.Kind.UNKNOWN ? c.what : Command.clean(s), k == Command.Kind.VIDEO); return; }
        which = null;
        act(c);
    }

    /** Asks first, then waits for a clear yes. */
    private void ask(String question, Runnable go) { pending = go; say(question, () -> { if (pending != null) hearWords(); }); }

    private void act(Command c) {
        if (c.kind == Command.Kind.STOP) { say("Okay.", this::rest); return; }
        if (c.kind == Command.Kind.HELP) { say("I can call someone on WhatsApp, open an app, tap a button, scroll, go back, or tell you what's on the screen.", this::rest); return; }
        if (c.kind == Command.Kind.UNKNOWN) { say("I can't do that one yet.", this::rest); return; }
        if (getSystemService(KeyguardManager.class).isKeyguardLocked()) { say("Please unlock the tablet first.", this::rest); return; }
        if (c.kind == Command.Kind.OPEN) { open(c.what); return; }
        if (c.kind == Command.Kind.CALL || c.kind == Command.Kind.VIDEO) { call(c.what, c.kind == Command.Kind.VIDEO); return; }
        Hands h = Hands.on;
        if (h == null) { say(BuildConfig.HANDS ? "Turn on Jarvis hands first, so I can see the screen." : "This version can't see the screen.", this::rest); return; }
        switch (c.kind) {
            case BACK: h.performGlobalAction(Hands.GLOBAL_ACTION_BACK); say("Done.", this::rest); return;
            case HOME: h.performGlobalAction(Hands.GLOBAL_ACTION_HOME); say("Done.", this::rest); return;
            default:
        }
        if (h.screen() == null) { say("I stay out of this app.", this::rest); return; }
        switch (c.kind) {
            case DOWN: case UP: say(h.scroll(c.kind == Command.Kind.DOWN) ? "Done." : "I can't scroll here.", this::rest); return;
            case READ: {
                List<String> w = h.words(8);
                Log.add("Could read the screen: " + w.size() + " items");
                say(w.isEmpty() ? "I can't read anything on this screen." : "You're in " + appName(h.app()) + ". I can see: " + String.join(", ", w) + ".", this::rest);
                return;
            }
            case TAP: {
                AccessibilityNodeInfo n = h.find(c.what);
                if (n == null) { say("I can't find " + c.what + " on the screen.", this::rest); return; }
                String name = Hands.label(n), app = h.app();
                Runnable go = () -> { AccessibilityNodeInfo again = h.app().equals(app) ? h.find(name) : null; boolean ok = h.tap(again); Log.add("Tap: " + (ok ? "worked" : "failed")); say(ok ? "Done." : "That didn't work.", this::rest); };
                if (Command.risky(name) || Command.risky(c.what)) ask("Tap " + name + ". Okay?", go); else go.run();
                return;
            }
            default: rest();
        }
    }

    private String appName(String pkg) { try { return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString(); } catch (android.content.pm.PackageManager.NameNotFoundException e) { return "an app"; } }

    private boolean start(Intent i) {
        try { startActivity(i); return true; } catch (RuntimeException e) { Log.add("Could not open: " + e.getClass().getSimpleName()); return false; }
    }

    /** Android blocks apps from opening things in the background without this permission. */
    private boolean mayOpen() { if (Settings.canDrawOverlays(this)) return true; say("Turn on Show over other apps first, so I can open things.", this::rest); return false; }

    private void open(String what) {
        if (!mayOpen()) return;
        List<ResolveInfo> apps = getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        List<String> names = new ArrayList<>();
        for (ResolveInfo a : apps) names.add(a.loadLabel(getPackageManager()).toString());
        List<Integer> m = Command.match(what, names);
        if (m.isEmpty()) { say("I can't find an app called " + what + ".", this::rest); return; }
        ResolveInfo a = apps.get(m.get(0));
        boolean ok = start(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(a.activityInfo.packageName, a.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        Log.add("Open app: " + (ok ? "asked Android to open it" : "failed"));
        say(ok ? "Opening " + names.get(m.get(0)) + "." : "Android wouldn't let me open it.", this::rest);
    }

    /* ---------- WhatsApp calls. It always asks first. ---------- */

    private void call(String who, boolean video) {
        String kind = video ? "Video calling " : "Calling ";
        if (Command.THIS.equals(who)) {
            Hands h = Hands.on;
            String name = h != null && Calls.WHATSAPP.equals(h.app()) ? h.textOf(Calls.WHATSAPP + ":id/conversation_contact_name") : "";
            if (name.isEmpty()) { say("Open their WhatsApp chat first, or tell me the name.", this::rest); return; }
            ask(kind + name + " on WhatsApp. Okay?", () -> press(video, name, 0));
            return;
        }
        if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) { say("Allow contacts first, so I can find people.", this::rest); return; }
        if (!mayOpen()) return;
        List<Calls.Person> all = Calls.people(this, video);
        List<String> names = new ArrayList<>();
        int direct = 0;
        for (Calls.Person p : all) { names.add(p.name); if (p.row >= 0) direct++; }
        Log.add("Contacts: " + all.size() + ", ready for direct WhatsApp calls: " + direct);
        List<Integer> m = Command.match(who, names);
        if (m.isEmpty()) { say("I can't find " + who + " in your contacts.", this::rest); return; }
        if (m.size() > 1) {
            List<String> some = new ArrayList<>();
            for (int i : m) if (some.size() < 4 && !some.contains(names.get(i))) some.add(names.get(i));
            if (some.size() > 1) { which = video ? Command.Kind.VIDEO : Command.Kind.CALL; say("Which one? " + String.join(", or ", some) + "?", () -> { if (which != null) hearWords(); }); return; }
        }
        Calls.Person p = all.get(m.get(0));
        ask(kind + p.name + " on WhatsApp. Okay?", () -> {
            if (p.row >= 0 && start(Calls.direct(p, video))) { Log.add("WhatsApp call: sent the direct way"); rest(); return; }
            if (p.number == null || Hands.on == null) { say("I couldn't start the call. Turn on Jarvis hands so I can press the button.", this::rest); return; }
            if (!start(Calls.chat(p))) { say("I couldn't open WhatsApp.", this::rest); return; }
            ui.postDelayed(() -> press(video, p.name, 0), 1500);
        });
    }

    /** Presses the call button in the open chat. Tries for a few seconds while WhatsApp loads, and stops if the chat changed. */
    private void press(boolean video, String name, int tries) {
        Hands h = Hands.on;
        if (!busy || h == null) return;
        boolean there = Calls.WHATSAPP.equals(h.app()) && name.equals(h.textOf(Calls.WHATSAPP + ":id/conversation_contact_name"));
        AccessibilityNodeInfo n = !there ? null : video ? h.icon("video call") : h.icon("voice call", "audio call");
        if (n != null && h.tap(n)) {
            Log.add("WhatsApp call: pressed the button");
            ui.postDelayed(() -> { AccessibilityNodeInfo ok = Calls.WHATSAPP.equals(h.app()) ? h.find("call") : null; if (ok != null && "call".equalsIgnoreCase(Hands.label(ok))) h.tap(ok); rest(); }, 900);
            return;
        }
        if (tries < 6) ui.postDelayed(() -> press(video, name, tries + 1), 700); else { Log.add("WhatsApp call: " + (there ? "no call button. Buttons here: " + h.icons() : "the right chat did not open")); say("I can't find the call button.", this::rest); }
    }

    /* ---------- talking and showing ---------- */

    private void say(String text, Runnable then) {
        Log.add("Jarvis: " + text);
        int mine = ++turn;
        afterSpeaking = () -> { if (mine == turn) { afterSpeaking = null; then.run(); } };
        if (line != null) { line.setText(text); sub.setText(""); core.mode(CoreView.SPEAK); }
        if (!voiceReady || voice.speak(text, TextToSpeech.QUEUE_FLUSH, null, String.valueOf(mine)) != TextToSpeech.SUCCESS) ui.postDelayed(() -> spoken(String.valueOf(mine)), 2500);
        else ui.postDelayed(() -> spoken(String.valueOf(mine)), 60000); // in case the voice never reports back
    }

    private void spoken(String id) { if (id.equals(String.valueOf(turn)) && afterSpeaking != null) afterSpeaking.run(); }

    private void show(String a, String b) {
        if (panel == null && Settings.canDrawOverlays(this)) {
            float d = getResources().getDisplayMetrics().density;
            panel = Look.panel(this);
            core = new CoreView(this);
            panel.addView(core, new LinearLayout.LayoutParams((int) (56 * d), (int) (56 * d)));
            LinearLayout words = new LinearLayout(this);
            words.setOrientation(LinearLayout.VERTICAL);
            words.setPadding((int) (14 * d), 0, (int) (10 * d), 0);
            line = Look.text(this, 16, Look.INK);
            line.setMaxLines(4);
            sub = Look.text(this, 13, Look.SOFT);
            words.addView(line); words.addView(sub);
            panel.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
            TextView stop = Look.button(this, "Stop", false);
            stop.setOnClickListener(v -> cancel());
            panel.addView(stop);
            int w = (int) Math.min(520 * d, getResources().getDisplayMetrics().widthPixels - 32 * d);
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT);
            p.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            p.y = (int) (28 * d);
            try { getSystemService(WindowManager.class).addView(panel, p); } catch (RuntimeException e) { panel = null; core = null; line = sub = null; Log.add("Could not show the core"); }
        }
        if (line != null) { line.setText(a); sub.setText(b); }
    }

    private void hide() {
        if (panel != null) try { ((WindowManager) getSystemService(Context.WINDOW_SERVICE)).removeView(panel); } catch (RuntimeException ignored) { }
        panel = null; core = null; line = sub = null;
    }
}
