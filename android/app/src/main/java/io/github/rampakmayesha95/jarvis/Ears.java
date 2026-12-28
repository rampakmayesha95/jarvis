package io.github.rampakmayesha95.jarvis;

import android.annotation.SuppressLint;
import android.app.DownloadManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.SpeechRecognizer;
import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig;
import com.k2fsa.sherpa.onnx.SileroVadModelConfig;
import com.k2fsa.sherpa.onnx.Vad;
import com.k2fsa.sherpa.onnx.VadModelConfig;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/** Jarvis's own ears: NVIDIA's open Parakeet model, on the tablet. It gets told the names on your screen and of people you know, so it can hear them right. English only. No sound is saved or leaves the tablet. */
final class Ears {
    static final String SITE = "https://huggingface.co/csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8/resolve/c71fb9dd741f3f98f5149db796c59affd29341f3/encoder.int8.onnx";
    static final long SIZE = 652282309L;
    static final String PRINT = "928beda4b0aeebed5f577a60d7047a798228073fc3d32782ed3e7526f5760353";
    static final int RATE = 16000, FRAME = 512;
    /** How strongly names are preferred. Tried on real speech: more than this and it starts hearing names nobody said. */
    private static final float LIKE = 1f;
    /** A pause this long ends a sentence. Whether you are really done is decided from the words, not here. */
    private static final int PAUSE = RATE * 7 / 10, LEAD = RATE * 4 / 10, MOST = RATE * 28;

    private static final Handler ui = new Handler(Looper.getMainLooper());
    private static final Object lock = new Object();
    private static OfflineRecognizer model; // only touched while holding the lock
    static volatile boolean loading; static volatile String trouble = "";
    static volatile double took; // how long the last sentence needed

    /* ---------- getting them onto the tablet ---------- */

    static File file(Context c) { return new File(c.getExternalFilesDir(null), "ears.onnx"); }
    private static File part(Context c) { return new File(c.getExternalFilesDir(null), "ears.part"); }
    static boolean here(Context c) { return Mind.box(c).getBoolean("earsHere", false) && file(c).length() == SIZE; }
    /** English only, so for Indonesian the tablet's own speech service still listens. */
    static boolean use(Context c) { SharedPreferences b = Mind.box(c); return b.getBoolean("ears", true) && trouble.isEmpty() && b.getString("speak", "en-US").startsWith("en") && here(c); }
    static String unfit(Context c) {
        android.app.ActivityManager.MemoryInfo m = new android.app.ActivityManager.MemoryInfo(); c.getSystemService(android.app.ActivityManager.class).getMemoryInfo(m);
        if (m.totalMem < 3_500_000_000L) return "This tablet has too little memory for it.";
        File d = c.getExternalFilesDir(null); return d == null || d.getUsableSpace() < SIZE + 300_000_000L ? "It needs 1 GB of free space." : "";
    }
    static void download(Context c) {
        cancel(c); part(c).delete(); trouble = "";
        DownloadManager.Request r = new DownloadManager.Request(Uri.parse(SITE)).setTitle("Jarvis's own ears").setAllowedOverMetered(false).setAllowedOverRoaming(false).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE).setDestinationInExternalFilesDir(c, null, "ears.part");
        Mind.box(c).edit().putLong("earsFetch", c.getSystemService(DownloadManager.class).enqueue(r)).commit();
    }
    static void cancel(Context c) { long id = Mind.box(c).getLong("earsFetch", -1); if (id >= 0) c.getSystemService(DownloadManager.class).remove(id); Mind.box(c).edit().remove("earsFetch").commit(); }
    static void delete(Context c) { cancel(c); close(); Mind.box(c).edit().remove("earsHere").remove("earsTrying").commit(); file(c).delete(); part(c).delete(); trouble = ""; }

    private static volatile boolean checking;
    static String progress(Context c, Runnable changed) {
        long id = Mind.box(c).getLong("earsFetch", -1);
        if (id < 0) return trouble;
        if (checking) return "Checking the download";
        try (android.database.Cursor q = c.getSystemService(DownloadManager.class).query(new DownloadManager.Query().setFilterById(id))) {
            if (q == null || !q.moveToFirst()) { Mind.box(c).edit().remove("earsFetch").commit(); return "The download was stopped."; }
            int how = q.getInt(q.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)), why = q.getInt(q.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));
            long got = q.getLong(q.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
            if (how == DownloadManager.STATUS_FAILED) { cancel(c); return trouble = why == DownloadManager.ERROR_INSUFFICIENT_SPACE ? "There isn't enough free space." : "The download failed (" + why + "). Try again."; }
            if (how == DownloadManager.STATUS_SUCCESSFUL) { checking = true; new Thread(() -> { check(c); checking = false; changed.run(); }, "check").start(); return "Checking the download"; }
            return String.format(Locale.US, "%s %.0f%% of 650 MB", how == DownloadManager.STATUS_PAUSED ? (why == DownloadManager.PAUSED_QUEUED_FOR_WIFI ? "Waiting for Wi-Fi at" : "Waiting for the connection at") : "Downloading", got * 100.0 / SIZE);
        }
    }
    /** The file must be exactly the one I tested, down to the last byte. */
    static void check(Context c) {
        File p = part(c); boolean good = p.length() == SIZE && PRINT.equals(Local.print(p));
        if (good) { file(c).delete(); good = p.renameTo(file(c)); }
        SharedPreferences.Editor e = Mind.box(c).edit().remove("earsFetch").remove("earsTrying");
        if (good) { e.putBoolean("earsHere", true).commit(); trouble = ""; Log.add("Its own ears are on the tablet"); wake(c); } else { p.delete(); e.commit(); trouble = "The file arrived damaged, so it was deleted. Try again."; }
    }

    /* ---------- waking them up ---------- */

    static void wake(Context c0) {
        Context c = c0.getApplicationContext();
        if (loading || !use(c)) return;
        loading = true;
        new Thread(() -> { try { load(c); } catch (Throwable e) { broken(e); } finally { loading = false; } }, "ears").start();
    }
    private static void broken(Throwable e) { trouble = "Its own ears had a problem, so the tablet's speech service is listening instead: " + e.getClass().getSimpleName(); Log.add("Own ears: " + e); }

    private static OfflineRecognizer load(Context c) throws IOException {
        synchronized (lock) {
            if (model != null) return model;
            SharedPreferences b = Mind.box(c);
            if (b.getBoolean("earsTrying", false)) { b.edit().remove("earsTrying").putBoolean("ears", false).commit(); throw new IllegalStateException("they closed the app last time"); }
            b.edit().putBoolean("earsTrying", true).commit(); // if the app dies while loading, it won't try again by itself
            long t = System.nanoTime();
            OfflineTransducerModelConfig n = new OfflineTransducerModelConfig(); n.setEncoder(file(c).getPath()); n.setDecoder(put(c, "decoder.int8.onnx")); n.setJoiner(put(c, "joiner.int8.onnx"));
            OfflineModelConfig m = new OfflineModelConfig(); m.setTransducer(n); m.setTokens(put(c, "tokens.txt")); m.setModelType("nemo_transducer"); m.setModelingUnit("bpe"); m.setBpeVocab(put(c, "bpe.vocab"));
            m.setNumThreads(Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)));
            OfflineRecognizerConfig o = new OfflineRecognizerConfig(); o.setModelConfig(m); o.setDecodingMethod("modified_beam_search"); o.setMaxActivePaths(4); o.setHotwordsScore(LIKE);
            model = new OfflineRecognizer(null, o);
            hear(new float[RATE], ""); // the first one is always slow
            b.edit().remove("earsTrying").commit();
            Log.add(String.format(Locale.US, "Own ears are ready, %.1f s", (System.nanoTime() - t) / 1e9));
            return model;
        }
    }
    static void close() { synchronized (lock) { if (model != null) { model.release(); model = null; } } }

    private static String put(Context c, String name) throws IOException {
        File d = new File(c.getFilesDir(), "ears"), f = new File(d, name); d.mkdirs(); byte[] all;
        try (InputStream in = c.getAssets().open("ears/" + name)) { java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream(); byte[] x = new byte[65536]; for (int n; (n = in.read(x)) > 0; ) b.write(x, 0, n); all = b.toByteArray(); }
        if (f.length() != all.length) try (FileOutputStream o = new FileOutputStream(f)) { o.write(all); }
        return f.getPath();
    }

    /** Turns sound into words. Must hold the lock. */
    private static String hear(float[] sound, String names) {
        OfflineStream s = names.isEmpty() ? model.createStream() : model.createStream(names);
        try { s.acceptWaveform(sound, RATE); model.decode(s); return tidy(model.getResult(s).getText()); } finally { s.release(); }
    }

    /** It writes full stops and question marks after single words, which nobody says. */
    static String tidy(String s) {
        s = s.trim().replaceAll("\\s+", " ");
        if (s.split(" ").length <= 8) s = s.replaceAll("[.?!](?= )", "");
        return s.replaceAll("[.,!-]+$", "").replaceAll("(?i)^(\\S+(?: \\S+)?)\\?$", "$1").trim();
    }

    private static final java.util.regex.Pattern MARK = java.util.regex.Pattern.compile("\\p{M}"), ODD = java.util.regex.Pattern.compile("[^A-Za-z' ]+"), SPACE = java.util.regex.Pattern.compile("\\s+");
    /** Names worth listening for, in the form the model writes them. */
    static String names(List<String> screen, List<String> apps, List<String> people) {
        LinkedHashSet<String> all = new LinkedHashSet<>(Collections.singletonList("Jarvis"));
        for (List<String> l : Arrays.asList(screen, apps, people)) {
            int n = 0;
            for (String s : l) {
                String x = SPACE.matcher(ODD.matcher(MARK.matcher(java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)).replaceAll("")).replaceAll(" ").trim()).replaceAll(" ");
                if (x.length() < 3 || x.split(" ").length > 4) continue;
                StringBuilder b = new StringBuilder(); for (String w : x.split(" ")) b.append(b.length() == 0 ? "" : " ").append(w.equals(w.toLowerCase(Locale.ENGLISH)) ? w.substring(0, 1).toUpperCase(Locale.ENGLISH) + w.substring(1) : w);
                if (all.add(b.toString()) && ++n >= 100) break;
            }
        }
        return String.join("/", all);
    }

    /* ---------- listening ---------- */

    private static final class Talk { BooleanSupplier live; RecognitionListener to; String names; }
    private static Talk next; private static Thread mic; // both guarded by the class
    /** Only a script sets this: a recording to listen to instead of the microphone. */
    static volatile File play;

    /** Listens until live says no. The microphone stays open between two sentences, so no first word gets lost. */
    static synchronized void listen(Context c, BooleanSupplier live, RecognitionListener to, String names) {
        Talk t = new Talk(); t.live = live; t.to = to; t.names = names; next = t;
        if (mic != null) return;
        Context app = c.getApplicationContext(); mic = new Thread(() -> run(app), "own ears"); mic.start();
    }
    private static synchronized Talk now() { return next; }
    private static synchronized boolean over(Talk t) { if (next != t) return false; mic = null; next = null; return true; }

    private interface Sound extends AutoCloseable { boolean read(short[] b) throws IOException; @Override void close(); }
    @SuppressLint("MissingPermission")
    private static Sound open() throws IOException {
        File f = play;
        if (f != null) { InputStream in = new java.io.BufferedInputStream(new java.io.FileInputStream(f)); in.skip(44); long[] at = {System.nanoTime()};
            return new Sound() { public boolean read(short[] b) throws IOException { at[0] += 32_000_000L; long w = at[0] - System.nanoTime(); if (w > 0) try { Thread.sleep(w / 1_000_000); } catch (InterruptedException e) { throw new IOException("microphone stopped"); } for (int i = 0; i < b.length; i++) { int l = in.read(), h = in.read(); b[i] = h < 0 ? 0 : (short) (l | h << 8); } return true; } public void close() { try { in.close(); } catch (IOException ignored) { } } }; }
        AudioRecord m = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(RATE * 8, AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)));
        m.startRecording();
        if (m.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) { m.release(); throw new IOException("microphone busy"); }
        return new Sound() { public boolean read(short[] b) throws IOException { int got = 0; while (got < b.length) { int n = m.read(b, got, b.length - got); if (n < 0) throw new IOException("microphone " + n); got += n; } return true; } public void close() { try { m.stop(); } catch (IllegalStateException ignored) { } m.release(); } };
    }

    private static void run(Context c) {
        Vad vad = null; Talk t = now(); Sound in = null;
        try {
            SileroVadModelConfig v = new SileroVadModelConfig(); v.setModel(put(c, "vad.onnx")); v.setThreshold(.35f); v.setMinSilenceDuration(.2f); v.setMinSpeechDuration(.1f); v.setWindowSize(FRAME); v.setMaxSpeechDuration(60);
            VadModelConfig g = new VadModelConfig(); g.setSileroVadModelConfig(v); g.setSampleRate(RATE); g.setNumThreads(1);
            vad = new Vad(null, g); in = open();
            short[] s = new short[FRAME]; float[] f = new float[FRAME], keep = new float[MOST];
            Talk was = null; int n = 0, last = 0, asked = 0, quiet = 0, idle = 0; boolean talking = false; float loud = .06f; Guess guess = null;
            while (true) {
                in.read(s); t = now();
                if (t != was) { was = t; talking = false; quiet = 0; guess = null; Talk x = t; tell(x, () -> x.to.onReadyForSpeech(new Bundle())); if (n > LEAD) { System.arraycopy(keep, n - LEAD, keep, 0, LEAD); n = LEAD; } }
                if (t == null || !t.live.getAsBoolean()) { idle += FRAME; if (idle > LEAD && over(t)) return; } else idle = 0;
                float top = 0, sum = 0; for (short x : s) { float y = Math.abs(x / 32768f); top = Math.max(top, y); sum += y * y; }
                loud = Math.max(top, Math.max(.03f, loud * .997f)); float gain = Math.min(8, .6f / loud); // a quiet voice is made louder, the same way for a whole sentence
                for (int i = 0; i < FRAME; i++) f[i] = Math.max(-1, Math.min(1, s[i] / 32768f * gain));
                vad.acceptWaveform(f); boolean voice = vad.isSpeechDetected(); while (!vad.empty()) vad.pop();
                if (idle > 0) { talking = false; n = 0; continue; }
                Talk me = t; float db = (float) (20 * Math.log10(Math.sqrt(sum / FRAME) * gain + 1e-4)) / 3 + 14; tell(me, () -> me.to.onRmsChanged(db));
                if (!talking && n + FRAME > LEAD * 2) { System.arraycopy(keep, n - LEAD, keep, 0, LEAD); n = LEAD; }
                System.arraycopy(f, 0, keep, n, FRAME); n += FRAME;
                if (voice && !talking) { talking = true; asked = n; quiet = 0; tell(me, () -> me.to.onBeginningOfSpeech()); }
                if (!talking) { quiet += FRAME; if (quiet > RATE * 5) { quiet = 0; tell(me, () -> me.to.onError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT)); } continue; }
                if (voice) last = n;
                boolean done = n - last >= PAUSE || n + FRAME > MOST;
                if (guess != null && guess.text != null && !guess.told) { guess.told = true; String w = guess.text; if (!w.isEmpty() && !done) tell(me, () -> me.to.onPartialResults(words(w))); }
                if (done) {
                    Guess end = guess != null && guess.upTo >= last ? guess : new Guess(c, Arrays.copyOf(keep, n), n, me.names); String w = end.get(); talking = false; n = 0; guess = null; quiet = 0;
                    if (tooSlow(took)) Log.add("Own ears: too slow here, so the tablet's speech service takes over");
                    if (!w.isEmpty()) { Log.add(String.format(Locale.US, "Own ears, %.1f s: %s", took, w)); tell(me, () -> me.to.onResults(words(w))); }
                } else if ((guess == null || guess.text != null) && (n - asked >= RATE * 45 / 100 || !voice && (guess == null || guess.upTo < last))) { asked = n; guess = new Guess(c, Arrays.copyOf(keep, n), n, me.names); }
            }
        } catch (Throwable e) {
            if (!String.valueOf(e.getMessage()).startsWith("microphone")) broken(e); else Log.add("Own ears: " + e.getMessage());
            Talk x = now(); synchronized (Ears.class) { mic = null; next = null; }
            tell(x, () -> x.to.onError(SpeechRecognizer.ERROR_CLIENT));
        } finally { if (in != null) in.close(); if (vad != null) vad.release(); }
    }
    private static int slow;
    /** Waiting seconds for every sentence is worse than hearing a bit less well. Three slow ones in a row and it stops using them. */
    static boolean tooSlow(double seconds) {
        slow = seconds > 2.5 ? slow + 1 : 0; if (slow < 3) return false;
        slow = 0; trouble = String.format(Locale.US, "Its own ears need %.1f seconds for a sentence on this tablet. That is too slow, so the tablet's speech service is listening instead.", seconds); return true;
    }
    private static void tell(Talk t, Runnable r) { if (t != null) ui.post(() -> { if (t.live.getAsBoolean()) r.run(); }); }
    private static Bundle words(String s) { Bundle b = new Bundle(); b.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, new ArrayList<>(Collections.singletonList(s))); return b; }

    /** What was said so far, worked out beside the microphone. */
    private static final class Guess {
        final int upTo; volatile String text; volatile boolean told; private volatile Throwable bad; private final Thread by;
        Guess(Context c, float[] sound, int upTo, String names) {
            this.upTo = upTo;
            by = new Thread(() -> { try { synchronized (lock) { load(c); long t = System.nanoTime(); String w = hear(sound, names); took = (System.nanoTime() - t) / 1e9; text = w; } } catch (Throwable e) { bad = e; text = ""; } }, "words"); by.start();
        }
        String get() throws Throwable { by.join(); if (bad != null) throw bad; return text; }
    }
}
