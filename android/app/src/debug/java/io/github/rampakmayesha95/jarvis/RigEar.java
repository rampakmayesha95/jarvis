package io.github.rampakmayesha95.jarvis;

import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognitionService;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;
import java.util.Arrays;

/** A pretend speech service: it "hears" whatever the test script says. */
public class RigEar extends RecognitionService {
    static volatile Callback now;
    @Override protected void onStartListening(Intent i, Callback c) { now = c; try { c.readyForSpeech(new Bundle()); } catch (Exception ignored) { } }
    @Override protected void onStopListening(Callback c) { now = null; }
    @Override protected void onCancel(Callback c) { now = null; }

    /** Guesses are separated by a slash, the first being the one Android likes best. */
    static boolean say(String words) {
        Callback c = now; if (c == null) return false;
        now = null;
        Bundle b = new Bundle(); b.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, new ArrayList<>(Arrays.asList(words.split("/"))));
        try { c.beginningOfSpeech(); c.partialResults(b); c.endOfSpeech(); c.results(b); return true; } catch (Exception e) { return false; }
    }
}
