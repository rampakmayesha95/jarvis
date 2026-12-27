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
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.os.SystemClock;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.Gravity;
import android.view.KeyEvent;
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
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.json.JSONObject;

/** Waits for "Hey Jarvis", listens to one request, asks when it matters, then does it. */
public class JarvisService extends Service {
    static final String TALK = "talk", OFF = "off";
    static JarvisService on;
    private static final float SURE = .5f;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile Thread ear;
    private SpeechRecognizer speech;
    private TextToSpeech voice;
    private boolean looked; // true right after describing the screen, so "tell me more" means the screen
    private boolean voiceReady, busy, wakeOn, follow;
    private Mind mind;
    private int queued;
    private boolean allSaid;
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
        mind = new Mind(this);
        voice = new TextToSpeech(this, s -> { voiceReady = s == TextToSpeech.SUCCESS; if (voiceReady) newVoice(); Log.add(voiceReady ? "Voice ready" : "This tablet has no voice for speaking"); }, Voices.ENGINE);
        voice.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { }
            @Override public void onDone(String id) { ui.post(() -> spoken(id)); }
            @Override public void onError(String id) { ui.post(() -> spoken(id)); }
        });
    }

    /** Also called when you pick another voice in the app. */
    void newVoice() { if (!voiceReady) return; android.speech.tts.Voice v = Voices.use(voice, this); if (v != null) Log.add("Voice: " + v.getName()); }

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
        on = null; wakeOn = false; turn++; mind.stop();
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
        busy = false; pending = null; which = null; follow = false; looked = false;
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
        try (WakeWord w = new WakeWord(model("melspectrogram.onnx"), model("embedding_model.onnx"), model("hey_jarvis.onnx"), model("jarvis.onnx"))) {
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
                    Log.add("Waiting for \"Jarvis\"");
                }
                int got = 0;
                while (got < step.length && ear == me) { int n = mic.read(step, got, step.length - got); if (n < 0) throw new IllegalStateException("microphone " + n); got += n; }
                long t = System.nanoTime();
                float sure = w.hear(step);
                spent += System.nanoTime() - t;
                if (++steps == 250) Log.add(String.format(Locale.US, "Listening uses %.1f ms of every 80 ms", spent / 1e6 / steps));
                if (sure > .2f) Log.add(String.format(Locale.US, "Heard something like Jarvis: %.0f%%", sure * 100));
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

    void cancel() { turn++; mind.stop(); if (speech != null) speech.cancel(); voice.stop(); afterSpeaking = null; Log.add("Stopped"); rest(); }

    /** How long Jarvis waits for you to start talking. */
    static final long PATIENCE = 10000;
    private long until;

    private void hearWords() { until = SystemClock.elapsedRealtime() + PATIENCE; openEar(); }

    /** Android stops listening after a few quiet seconds, so this starts again until the time is up. */
    private void again() { int mine = turn; ui.postDelayed(() -> { if (mine == turn) openEar(); }, 250); }

    private void openEar() {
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
            @Override public void onResults(Bundle b) { if (mine != turn) return; turn++; String s = first(b); if (!s.isEmpty()) heard(s); else if (SystemClock.elapsedRealtime() < until) again(); else missed(); }
            @Override public void onError(int e) { if (mine != turn) return; turn++;
                boolean quiet = e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT, net = e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT || e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS;
                if (!net && SystemClock.elapsedRealtime() < until) { again(); return; }
                Log.add(quiet ? "Nobody spoke" : "Speech error " + e);
                if (quiet) missed(); else say(e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ? "I need internet to understand words." : "The speech service had a problem.", JarvisService.this::rest); }
        });
        speech.startListening(languages(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true).putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L).putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L).putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName())));
    }

    /** Listens for the language you picked, and asks newer Android to notice when you switch to the other one. */
    private Intent languages(Intent i) {
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Mind.box(this).getString("speak", "en-US"));
        if (Build.VERSION.SDK_INT >= 34) { ArrayList<String> both = new ArrayList<>(java.util.Arrays.asList("en-US", "id-ID")); i.putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH, RecognizerIntent.LANGUAGE_SWITCH_BALANCED).putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES, both).putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true).putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES, both); }
        return i;
    }

    private static String first(Bundle b) { ArrayList<String> l = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); return l == null || l.isEmpty() ? "" : l.get(0).trim(); }

    private void missed() { if (follow && pending == null) { rest(); return; } say(pending != null ? "I didn't hear a yes, so I won't do it." : "I didn't catch that.", this::rest); }

    void heard(String s) {
        Log.add("You said: " + s);
        if (line != null) line.setText(s);
        if (pending != null) {
            Runnable go = pending;
            pending = null;
            if (Command.yes(s)) go.run(); else say("Okay, I won't.", this::more);
            return;
        }
        Command c = Command.parse(s);
        if (which != null && c.kind != Command.Kind.STOP) { Command.Kind k = which; which = null; call(c.kind == Command.Kind.UNKNOWN ? c.what : Command.clean(s), k == Command.Kind.VIDEO); return; }
        which = null;
        if (Mind.ready(this) && !quick(c)) { think(s); return; }
        act(c);
    }

    /** Asks first, then waits for a clear yes. */
    private void ask(String question, Runnable go) { pending = go; say(question, () -> { if (pending != null) hearWords(); }); }

    /** The top edge of the pop-up, so a swipe never lands on it. */
    private int floor() { if (panel == null || panel.getHeight() == 0) return Integer.MAX_VALUE; int[] at = new int[2]; panel.getLocationOnScreen(at); return at[1] - 8; }

    private void act(Command c) {
        if (c.kind == Command.Kind.STOP) { say("Okay.", this::rest); return; }
        if (c.kind == Command.Kind.HELP) { say("I can call someone on WhatsApp, open an app, tap a button, scroll, go back, or tell you what's on the screen.", this::more); return; }
        if (c.kind == Command.Kind.UNKNOWN) { say("I only know simple commands until you add my Gemini key in the app.", this::more); return; }
        if (getSystemService(KeyguardManager.class).isKeyguardLocked()) { say("Please unlock the tablet first.", this::more); return; }
        if (c.kind == Command.Kind.OPEN) { open(c.what); return; }
        if (c.kind == Command.Kind.CALL || c.kind == Command.Kind.VIDEO) { call(c.what, c.kind == Command.Kind.VIDEO); return; }
        Hands h = Hands.on;
        looked = c.kind == Command.Kind.READ || c.kind == Command.Kind.MORE;
        if (h == null) { say(BuildConfig.HANDS ? "Turn on Jarvis hands first, so I can see the screen." : "This version can't see the screen.", this::more); return; }
        switch (c.kind) {
            case BACK: h.performGlobalAction(Hands.GLOBAL_ACTION_BACK); say("Done.", this::more); return;
            case HOME: h.performGlobalAction(Hands.GLOBAL_ACTION_HOME); say("Done.", this::more); return;
            default:
        }
        if (h.screen() == null) { say("I stay out of this app.", this::more); return; }
        switch (c.kind) {
            case DOWN: case UP: case LEFT: case RIGHT: {
                int mine = turn; Hands.Way way = Hands.Way.valueOf(c.kind.name());
                h.scroll(way, c.what, c.allTheWay, floor(), ok -> { Log.add("Scroll: " + (ok ? "worked" : "nothing moved")); if (mine != turn) return; if (ok) more(); else say("It won't go any further that way.", this::more); });
                return;
            }
            case READ: case MORE: {
                List<String> w = h.words(80);
                Log.add("Could read the screen: " + w.size() + " items");
                say(w.isEmpty() ? "I can't read anything on this screen." : c.kind == Command.Kind.MORE ? Scene.details(w) : Scene.brief(h.app(), appName(h.app()), w), this::more);
                return;
            }
            case TAP: {
                AccessibilityNodeInfo n = h.find(c.what);
                if (n == null) { say("I can't find " + c.what + " on the screen.", this::more); return; }
                String name = Hands.label(n), app = h.app();
                Runnable go = () -> { AccessibilityNodeInfo again = h.app().equals(app) ? h.find(name) : null; boolean ok = h.tap(again); Log.add("Tap: " + (ok ? "worked" : "failed")); say(ok ? "Done." : "That didn't work.", ok && Command.clean(name).matches(".*\\b(call|record|voice|mic|microphone)\\b.*") ? this::rest : this::more); };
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
    private boolean mayOpen() { if (Settings.canDrawOverlays(this)) return true; say("Turn on Show over other apps first, so I can open things.", this::more); return false; }

    private void open(String what) {
        if (!mayOpen()) return;
        List<ResolveInfo> apps = apps();
        List<String> names = new ArrayList<>();
        for (ResolveInfo a : apps) names.add(a.loadLabel(getPackageManager()).toString());
        List<Integer> m = Command.match(what, names);
        if (m.isEmpty()) { say("I can't find an app called " + what + ".", this::more); return; }
        ResolveInfo a = apps.get(m.get(0));
        boolean ok = start(launch(a));
        Log.add("Open app: " + (ok ? "asked Android to open it" : "failed"));
        say(ok ? "Opening " + names.get(m.get(0)) + "." : "Android wouldn't let me open it.", this::more);
    }

    /* ---------- WhatsApp calls. It always asks first. ---------- */

    private void call(String who, boolean video) {
        String kind = video ? "Video calling " : "Calling ";
        if (Command.THIS.equals(who)) {
            Hands h = Hands.on;
            String name = h != null && Calls.WHATSAPP.equals(h.app()) ? h.textOf(Calls.WHATSAPP + ":id/conversation_contact_name") : "";
            if (name.isEmpty()) { say("Open their WhatsApp chat first, or tell me the name.", this::more); return; }
            ask(kind + name + " on WhatsApp. Okay?", () -> press(video, name, 0));
            return;
        }
        if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) { say("Allow contacts first, so I can find people.", this::more); return; }
        if (!mayOpen()) return;
        List<Calls.Person> all = Calls.people(this, video);
        List<String> names = new ArrayList<>();
        int direct = 0;
        for (Calls.Person p : all) { names.add(p.name); if (p.row >= 0) direct++; }
        Log.add("Contacts: " + all.size() + ", ready for direct WhatsApp calls: " + direct);
        List<Integer> m = Command.match(who, names);
        if (m.isEmpty()) { say("I can't find " + who + " in your contacts.", this::more); return; }
        if (m.size() > 1) {
            List<String> some = new ArrayList<>();
            for (int i : m) if (some.size() < 4 && !some.contains(names.get(i))) some.add(names.get(i));
            if (some.size() > 1) { which = video ? Command.Kind.VIDEO : Command.Kind.CALL; say("Which one? " + String.join(", or ", some) + "?", () -> { if (which != null) hearWords(); }); return; }
        }
        Calls.Person p = all.get(m.get(0));
        ask(kind + p.name + " on WhatsApp. Okay?", () -> {
            if (p.row >= 0 && start(Calls.direct(p, video))) { Log.add("WhatsApp call: sent the direct way"); rest(); return; }
            if (p.number == null || Hands.on == null) { say("I couldn't start the call. Turn on Jarvis hands so I can press the button.", this::more); return; }
            if (!start(Calls.chat(p))) { say("I couldn't open WhatsApp.", this::more); return; }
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
        if (tries < 6) ui.postDelayed(() -> press(video, name, tries + 1), 700); else { Log.add("WhatsApp call: " + (there ? "no call button. Buttons here: " + h.icons() : "the right chat did not open")); say("I can't find the call button.", this::more); }
    }

    /* ---------- thinking with Gemini ---------- */

    /** Plain orders that fit an installed app or a contact are done at once. Everything else needs thought. */
    private boolean quick(Command c) {
        switch (c.kind) {
            case MORE: return Hands.on != null && (looked || c.what.isEmpty());
            case UNKNOWN: case HELP: return false;
            case OPEN: { List<String> n = new ArrayList<>(); for (ResolveInfo a : apps()) n.add(a.loadLabel(getPackageManager()).toString()); return !Command.match(c.what, n).isEmpty(); }
            case CALL: case VIDEO: {
                if (Command.THIS.equals(c.what)) return true;
                if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return false;
                List<String> n = new ArrayList<>(); for (Calls.Person p : Calls.people(this, c.kind == Command.Kind.VIDEO)) n.add(p.name); return !Command.match(c.what, n).isEmpty();
            }
            case STOP: return true;
            default: return Hands.on != null;
        }
    }

    /** After an answer, keep listening for a moment so you can just carry on talking. */
    private void more() { follow = true; if (sub != null) sub.setText("Your turn"); hearWords(); }

    private void think(String said) {
        looked = false;
        int mine = ++turn;
        queued = 0; allSaid = false;
        if (core != null) core.mode(CoreView.THINK);
        if (sub != null) sub.setText("Thinking");
        StringBuilder text = new StringBuilder(), shown = new StringBuilder();
        long began = System.currentTimeMillis();
        boolean[] spoke = {false};
        new Thread(() -> {
            try {
                boolean carryOn = mind.think(said, t -> ui.post(() -> {
                    if (mine != turn) return;
                    if (!spoke[0]) { spoke[0] = true; Log.add("Thought for " + (System.currentTimeMillis() - began) / 100 / 10.0 + " s"); }
                    text.append(t); shown.append(t);
                    if (line != null) { String s = Mind.tidy(shown.toString()); line.setText(s.length() > 260 ? "\u2026" + s.substring(s.length() - 260) : s); }
                    for (String s; (s = Mind.sentence(text, false)) != null; ) speak(s, mine);
                }), (name, args) -> onScreen(mine, name, args));
                ui.post(() -> { if (mine != turn || !carryOn) return; String s = Mind.sentence(text, true); if (s != null && !s.isEmpty()) speak(s, mine); Log.add("Jarvis: " + Mind.tidy(shown.toString())); allSaid = true; saidOne(mine, 0); });
            } catch (Mind.Problem e) { ui.post(() -> { if (mine == turn) say(e.getMessage(), this::more); });
            } catch (Exception e) { Log.add("Thinking failed: " + e); ui.post(() -> { if (mine == turn) say("Something went wrong in my head. Say it again?", this::more); }); }
        }, "mind").start();
    }

    private void speak(String s, int mine) {
        if (s.isEmpty()) return;
        queued++;
        if (core != null) core.mode(CoreView.SPEAK);
        if (sub != null) sub.setText("");
        if (voiceReady) Voices.fit(voice, this, s);
        if (!voiceReady || voice.speak(s, TextToSpeech.QUEUE_ADD, null, mine + ":s") != TextToSpeech.SUCCESS) ui.postDelayed(() -> saidOne(mine, 1), 1500);
    }

    private void saidOne(int mine, int n) { if (mine != turn) return; queued -= n; if (allSaid && queued <= 0) more(); }

    /** Tools run on the main thread, while the mind waits for the result. */
    private String onScreen(int mine, String name, JSONObject args) {
        if (name.equals("move_screen") && args.optString("action").startsWith("scroll")) {
            java.util.concurrent.CompletableFuture<Boolean> r = new java.util.concurrent.CompletableFuture<>();
            ui.post(() -> { if (mine != turn || Hands.on == null) r.complete(false); else Hands.on.scroll(Hands.Way.valueOf(args.optString("action").substring(7).toUpperCase(Locale.ROOT)), args.optString("where"), args.optBoolean("all_the_way"), floor(), r::complete); });
            try { return r.get(30, TimeUnit.SECONDS) ? "Scrolled." : "Nothing moved. It may be at the end, or Jarvis hands is off."; } catch (Exception e) { return "That failed."; }
        }
        FutureTask<String> f = new FutureTask<>(() -> mine != turn ? "Stopped" : use(name, args));
        ui.post(f);
        try { return f.get(20, TimeUnit.SECONDS); } catch (Exception e) { Log.add("Tool failed: " + name + " " + e); return "That failed."; }
    }

    private String use(String name, JSONObject a) {
        Log.add("Doing: " + name);
        if (name.equals("move_screen")) { if (Hands.on == null) return "Jarvis hands is off. They can turn it on in the Jarvis app."; return Hands.on.performGlobalAction(a.optString("action").equals("home") ? Hands.GLOBAL_ACTION_HOME : Hands.GLOBAL_ACTION_BACK) ? "Done." : "Android refused."; }
        if (name.equals("listen_for")) { boolean id = a.optString("language").equals("indonesian"); Mind.box(this).edit().putString("speak", id ? "id-ID" : "en-US").apply(); return "Now listening for " + (id ? "Indonesian" : "English") + "."; }
        if (name.equals("remember")) return mind.remember(a.optString("fact"));
        if (name.equals("forget")) return mind.forget(a.optString("about"));
        if (name.equals("music")) {
            int k = a.optString("action").equals("next") ? KeyEvent.KEYCODE_MEDIA_NEXT : a.optString("action").equals("previous") ? KeyEvent.KEYCODE_MEDIA_PREVIOUS : a.optString("action").equals("pause") ? KeyEvent.KEYCODE_MEDIA_PAUSE : KeyEvent.KEYCODE_MEDIA_PLAY;
            AudioManager m = getSystemService(AudioManager.class);
            m.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, k)); m.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, k));
            return "Sent to the player.";
        }
        if (getSystemService(KeyguardManager.class).isKeyguardLocked()) return "The tablet is locked. They need to unlock it first.";
        if (!Settings.canDrawOverlays(this)) return "Not allowed. They need to turn on Show over other apps in the Jarvis app.";
        Intent i;
        switch (name) {
            case "open_app": {
                List<ResolveInfo> l = apps(); List<String> n = new ArrayList<>(); for (ResolveInfo x : l) n.add(x.loadLabel(getPackageManager()).toString());
                List<Integer> m = Command.match(a.optString("name"), n);
                if (m.isEmpty()) return "No app with that name is installed.";
                ResolveInfo x = l.get(m.get(0));
                return start(launch(x)) ? "Opened " + n.get(m.get(0)) + "." : "Android refused.";
            }
            case "whatsapp_call": turn++; call(Command.clean(a.optString("name")), a.optBoolean("video")); return "";
            case "whatsapp_message": {
                if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Contacts are not allowed yet. They can turn it on in the Jarvis app.";
                List<Calls.Person> l = Calls.numbers(this); List<String> n = new ArrayList<>(); for (Calls.Person p : l) n.add(p.name);
                List<Integer> m = Command.match(a.optString("name"), n);
                if (m.isEmpty()) return "Nobody with that name and a phone number is in the contacts.";
                if (m.size() > 1) { List<String> s = new ArrayList<>(); for (int k : m) if (s.size() < 5) s.add(n.get(k)); return "More than one fits. Ask which: " + String.join(", ", s); }
                return start(Calls.message(l.get(m.get(0)), a.optString("text"))) ? "The chat with " + n.get(m.get(0)) + " is open with the message written. It is not sent until they press send." : "Could not open WhatsApp.";
            }
            case "set_timer": { int s = a.optInt("seconds"); if (s < 1 || s > 86400) return "A timer can be 1 second to 24 hours."; i = new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, s).putExtra(AlarmClock.EXTRA_MESSAGE, a.optString("label", "Jarvis")).putExtra(AlarmClock.EXTRA_SKIP_UI, true); break; }
            case "set_alarm": { int h = a.optInt("hour", -1), m = a.optInt("minute", 0); if (h < 0 || h > 23 || m < 0 || m > 59) return "That is not a time."; i = new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h).putExtra(AlarmClock.EXTRA_MINUTES, m).putExtra(AlarmClock.EXTRA_MESSAGE, a.optString("label", "Jarvis")).putExtra(AlarmClock.EXTRA_SKIP_UI, true); break; }
            case "add_event": {
                long t; try { t = java.time.LocalDateTime.parse(a.optString("start")).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(); } catch (java.time.format.DateTimeParseException e) { return "The start time must look like 2026-12-31T14:00."; }
                i = new Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE, a.optString("title")).putExtra(CalendarContract.Events.DESCRIPTION, a.optString("notes")).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, t).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, t + Math.max(5, a.optInt("minutes", 60)) * 60000L);
                return start(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) ? "The calendar is open with it filled in. They need to press save." : "No calendar app could open it.";
            }
            case "search": { String q = Uri.encode(a.optString("query")), w = a.optString("where"); i = new Intent(Intent.ACTION_VIEW, Uri.parse((w.equals("youtube") ? "https://www.youtube.com/results?search_query=" : w.equals("maps") ? "https://www.google.com/maps/search/?api=1&query=" : "https://www.google.com/search?q=") + q)); break; }
            case "open_jarvis": { String p = a.optString("page"); i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://rampakmayesha95.github.io/jarvis/#" + (p.matches("today|projects|internships|ask|spectrum|files|learn") ? p : "today"))); break; }
            default: return "There is no such tool.";
        }
        return start(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) ? "Done." : "No app on this tablet could do it.";
    }

    private List<ResolveInfo> apps() { return getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0); }
    private static Intent launch(ResolveInfo a) { return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(a.activityInfo.packageName, a.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); }

    /* ---------- talking and showing ---------- */

    private void say(String text, Runnable then) {
        Log.add("Jarvis: " + text);
        int mine = ++turn;
        afterSpeaking = () -> { if (mine == turn) { afterSpeaking = null; then.run(); } };
        if (line != null) { line.setText(text); sub.setText(""); core.mode(CoreView.SPEAK); }
        if (voiceReady) Voices.fit(voice, this, text);
        if (!voiceReady || voice.speak(text, TextToSpeech.QUEUE_FLUSH, null, String.valueOf(mine)) != TextToSpeech.SUCCESS) ui.postDelayed(() -> spoken(String.valueOf(mine)), 2500);
        else ui.postDelayed(() -> spoken(String.valueOf(mine)), 60000); // in case the voice never reports back
    }

    private void spoken(String id) { if (id.endsWith(":s")) { saidOne(Integer.parseInt(id.substring(0, id.length() - 2)), 1); return; } if (id.equals(String.valueOf(turn)) && afterSpeaking != null) afterSpeaking.run(); }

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
            line.setMaxLines(7);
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
