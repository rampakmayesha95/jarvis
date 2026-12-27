package io.github.rampakmayesha95.jarvis;

import static org.junit.Assert.*;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Assume;
import org.junit.Test;

/** Set WAVS to a folder of 16 kHz recordings named yes_*.wav and no_*.wav. */
public class WakeWordTest {
    @Test public void hearsItsNameAndNothingElse() throws Exception {
        File[] all = new File(System.getProperty("wavs")).listFiles();
        Assume.assumeTrue(all != null && all.length > 0);
        Path a = Path.of("src/main/assets");
        try (WakeWord w = new WakeWord(Files.readAllBytes(a.resolve("melspectrogram.onnx")), Files.readAllBytes(a.resolve("embedding_model.onnx")), Files.readAllBytes(a.resolve("hey_jarvis.onnx")), Files.readAllBytes(a.resolve("jarvis.onnx")))) {
            for (File f : all) {
                byte[] b = Files.readAllBytes(f.toPath());
                float best = 0;
                w.reset();
                for (int i = 0; i < 25; i++) w.hear(new short[WakeWord.STEP]);
                for (int at = 44; at + 2 * WakeWord.STEP <= b.length; at += 2 * WakeWord.STEP) { short[] s = new short[WakeWord.STEP]; for (int i = 0; i < s.length; i++) s[i] = (short) ((b[at + 2 * i] & 255) | b[at + 2 * i + 1] << 8); best = Math.max(best, w.hear(s)); }
                for (int i = 0; i < 4; i++) best = Math.max(best, w.hear(new short[WakeWord.STEP]));
                System.out.println(f.getName() + " " + best);
                assertEquals(f.getName() + " " + best, f.getName().startsWith("yes"), best > .5f);
            }
        }
    }
}
