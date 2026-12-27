package io.github.rampakmayesha95.jarvis;

import java.nio.file.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** Writes down what the word rules make of every sentence in PHRASES, to compare with the same list on a real Android. */
@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.Config(sdk = 34)
public class SameTest {
    @Test public void writeItDown() throws Exception {
        Assume.assumeTrue(System.getenv("PHRASES") != null); StringBuilder b = new StringBuilder();
        for (String l : Files.readAllLines(Paths.get(System.getenv("PHRASES")))) b.append(Rig.meaning(l)).append('\n');
        Files.write(Paths.get(System.getenv("PHRASES") + ".pc"), b.toString().getBytes("UTF-8"));
    }
}
