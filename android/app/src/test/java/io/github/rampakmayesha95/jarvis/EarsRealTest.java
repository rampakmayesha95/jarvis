package io.github.rampakmayesha95.jarvis;

import android.content.Context;
import android.os.Bundle;
import android.os.SystemClock;
import android.speech.RecognitionListener;
import android.speech.SpeechRecognizer;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Plays recordings, at the speed they were spoken, to the real ears. Needs EARS (native library folder), EARS_MODEL, EARS_WAVS (comma list) and EARS_NAMES. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 34)
public class EarsRealTest {
    @Test public void hears() throws Exception {
        Context c = RuntimeEnvironment.getApplication(); Files.createSymbolicLink(Ears.file(c).toPath(), new File(System.getenv("EARS_MODEL")).toPath()); Mind.box(c).edit().putBoolean("earsHere", true).commit();
        String names = Ears.names(Arrays.asList(System.getenv("EARS_NAMES").split(",")), Arrays.asList("WhatsApp", "YouTube", "Spotify", "Settings", "My Files"), new ArrayList<>()); StringBuilder out = new StringBuilder();
        Ears.wake(c); while (Ears.loading) Thread.sleep(50);
        for (String w : System.getenv("EARS_WAVS").split(",")) {
            File f = new File(w); long long0 = (f.length() - 44) / 32; Ears.play = f; long t0 = System.nanoTime(); boolean[] live = {true}; long[] shown = {0};
            RecognitionListener l = new RecognitionListener() {
                private String at() { return String.format("%s %5.1f ", f.getName(), (System.nanoTime() - t0) / 1e9); }
                public void onReadyForSpeech(Bundle b) { } public void onBeginningOfSpeech() { } public void onRmsChanged(float v) { } public void onBufferReceived(byte[] b) { } public void onEndOfSpeech() { } public void onEvent(int i, Bundle b) { }
                public void onError(int e) { out.append(at()).append("(quiet ").append(e).append(")\n"); }
                public void onPartialResults(Bundle b) { if (System.getenv("EARS_ALL") != null) out.append(at()).append("  ... ").append(b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).get(0)).append('\n'); }
                public void onResults(Bundle b) { out.append(at()).append("= ").append(b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).get(0)).append(String.format("   (%.2f s)\n", Ears.took)); if (live[0]) Ears.listen(c, () -> live[0], this, names); }
            };
            Ears.listen(c, () -> live[0], l, names);
            while ((System.nanoTime() - t0) / 1e6 < long0 + 1500) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(20); }
            live[0] = false; Thread.sleep(1000); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        }
        Files.write(new File(System.getenv("EARS_OUT")).toPath(), (out + "\nLOG\n" + Log.all()).getBytes("UTF-8"));
    }
}
