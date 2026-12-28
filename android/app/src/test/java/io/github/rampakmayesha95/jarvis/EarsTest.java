package io.github.rampakmayesha95.jarvis;

import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner.class) @org.robolectric.annotation.Config(sdk = 34)
public class EarsTest {
    @Test public void writesWhatYouSaidWithoutSchoolMarks() {
        String[][] all = {{"Jarvis?", "Jarvis"}, {"Text Rani. Hello.", "Text Rani Hello"}, {"Open WhatsApp.", "Open WhatsApp"}, {"play the video with the bald guy.", "play the video with the bald guy"}, {"What is a primary key?", "What is a primary key?"}, {"text Rani where are you?", "text Rani where are you?"}, {"set it to 1.5 hours.", "set it to 1.5 hours"}, {" ", ""}, {"", ""}, {"Yes.", "Yes"}, {"No, don't.", "No, don't"}};
        for (String[] a : all) assertEquals(a[1], Ears.tidy(a[0]));
    }

    @Test public void onlyListensForRealNames() {
        String n = Ears.names(Arrays.asList("farhan", "3:21 PM", "\uD83D\uDE00\uD83D\uDE00", "Dewi \uD83C\uDF38", "this whole line is a message and not a name", "Zo\u00eb", "ok"), Arrays.asList("WhatsApp", "My Files"), Collections.singletonList("Farhan"));
        assertEquals("Jarvis/Farhan/Dewi/Zoe/WhatsApp/My Files", n);
        java.util.List<String> many = new java.util.ArrayList<>(); for (int i = 0; i < 2000; i++) many.add("Name" + (char) ('a' + i % 26) + (char) ('a' + i / 26 % 26) + (char) ('a' + i / 676)); assertTrue(Ears.names(many, many, many).split("/").length <= 301);
    }

    @Test public void slowEarsStepAside() {
        try {
            for (double t : new double[]{3, 3, .4, 3, 3}) assertFalse(Ears.tooSlow(t));
            assertEquals("", Ears.trouble); assertTrue(Ears.tooSlow(4)); assertTrue(Ears.trouble, Ears.trouble.contains("4.0 seconds")); assertFalse(Ears.tooSlow(3));
        } finally { Ears.trouble = ""; Ears.tooSlow(0); }
    }
}
