package io.github.rampakmayesha95.jarvis;

import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class CommandTest {
    private static void is(String said, Command.Kind k, String what) { Command c = Command.parse(said); assertEquals(said, k, c.kind); assertEquals(said, what, c.what); }

    @Test public void splitsWhoFromWhat() {
        java.util.List<String> n = java.util.Arrays.asList("Farhan", "Rani Putri", "Dr Lim", "Study Group 4");
        String[][] all = {{"text farhan hello", "farhan", "hello"}, {"Text Farhan I'm on my way", "Farhan", "I'm on my way"}, {"message rani putri happy birthday", "rani putri", "happy birthday"}, {"text rani where are you", "rani", "where are you"}, {"please text Dr Lim saying good morning", "Dr Lim", "good morning"}, {"wa farhan aku otw", "farhan", "aku otw"}};
        for (String[] a : all) { String[] r = Command.letter(a[0], n); org.junit.Assert.assertNotNull(a[0], r); org.junit.Assert.assertEquals(a[1], r[0]); org.junit.Assert.assertEquals(a[2], r[1]); }
        for (String x : new String[]{"text farhan", "text farhan that I am late", "text him hello", "text size bigger", "message the group hello", "text farhat hello", "open farhan", "what did farhan text"}) org.junit.Assert.assertNull(x, Command.letter(x, n));
    }

    @Test public void understandsWhichOne() {
        java.util.List<String> n = java.util.Arrays.asList("Farhan Kampus", "Farhan Alhadi Siregar Kampus", "farhan futsal");
        Object[][] all = {{"the first one", 0}, {"futsal", 2}, {"farhan futsal", 2}, {"the siregar one", 1}, {"yang kedua", 1}, {"the last one", 2}, {"farhan alhadi", 1}, {"the one on screen obviously", -1}, {"farhan", -1}, {"scroll down", -1}, {"hello", -1}};
        for (Object[] a : all) org.junit.Assert.assertEquals((String) a[0], a[1], Command.choose((String) a[0], n));
    }

    @Test public void understands() {
        is("Hey Jarvis, open WhatsApp and call Ahmad", Command.Kind.CALL, "ahmad");
        is("Call Ahmad Ali on WhatsApp please", Command.Kind.CALL, "ahmad ali");
        is("video call mum on WhatsApp", Command.Kind.VIDEO, "mum");
        is("call this guy", Command.Kind.CALL, Command.THIS);
        is("open whatsapp and call this guy", Command.Kind.CALL, Command.THIS);
        is("Can you open YouTube for me", Command.Kind.OPEN, "youtube");
        is("open WhatsApp", Command.Kind.OPEN, "whatsapp");
        is("tap the Search button", Command.Kind.TAP, "search");
        is("What's on my screen?", Command.Kind.READ, "");
        is("scroll down", Command.Kind.DOWN, ""); is("go back", Command.Kind.BACK, ""); is("go to the home screen", Command.Kind.HOME, "");
        is("never mind", Command.Kind.STOP, "");
        is("write my essay", Command.Kind.UNKNOWN, "write my essay");
    }

    @Test public void onlyAClearYesCounts() {
        for (String s : new String[]{"yes", "Yeah", "okay", "yes please", "do it", "yes call him"}) assertTrue(s, Command.yes(s));
        for (String s : new String[]{"no", "yes no wait", "don't call", "ok stop", "hmm", "Ahmad", "no no", "what"}) assertFalse(s, Command.yes(s));
    }

    @Test public void staysOutOfPrivateApps() {
        for (String s : new String[]{"com.maybank2u.life", "my.com.tngdigital.ewallet", "com.cimb.cimbocto", "com.openai.chatgpt", "com.google.android.apps.authenticator2", "com.google.android.apps.walletnfcrel"}) assertTrue(s, Command.offLimits(s));
        for (String s : new String[]{"com.whatsapp", "com.android.chrome", "com.google.android.youtube"}) assertFalse(s, Command.offLimits(s));
        assertTrue(Command.offLimits(null));
    }

    @Test public void asksBeforeRiskyTaps() { assertTrue(Command.risky("Send")); assertTrue(Command.risky("Delete chat")); assertTrue(Command.risky("Voice call")); assertFalse(Command.risky("Search")); }

    @Test public void findsPeople() {
        List<String> n = Arrays.asList("Ahmad Ali", "Ahmad Zaki", "Mum", "Siti Nurhaliza", "José", "Farah (UM)");
        assertEquals(Arrays.asList(0, 1), Command.match("ahmad", n));
        assertEquals(Arrays.asList(1), Command.match("ahmad zaki", n));
        assertEquals(Arrays.asList(2), Command.match("mum", n));
        assertEquals(Arrays.asList(4), Command.match("jose", n));
        assertEquals(Arrays.asList(5), Command.match("farah", n));
        assertEquals(Arrays.asList(3), Command.match("city nurhalisa".substring(5), n));
        assertTrue(Command.match("bob", n).isEmpty()); assertTrue(Command.match("", n).isEmpty());
    }

    @Test public void theQuickCleanerMatchesTheSlowOne() {
        java.util.Random r = new java.util.Random(7); String odd = "aZ09 .,!?'-_\u00e9\u0301\u0130\u00df\u4f60\u0661\u00bd\u2167\ud83d\ude00\ud835\udc00\u093f\n\t";
        for (int n = 0; n < 20000; n++) {
            StringBuilder b = new StringBuilder(); for (int i = r.nextInt(12); i > 0; i--) b.appendCodePoint(odd.codePoints().skip(r.nextInt((int) odd.codePoints().count())).findFirst().getAsInt()); String s = b.toString();
            String slow = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).toLowerCase(java.util.Locale.ENGLISH).replaceAll("\\p{M}", "").replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
            assertEquals(s, slow, Command.plain(s));
        }
    }

    @Test public void staysQuickWithManyNames() {
        List<String> names = new java.util.ArrayList<>(); for (int i = 0; i < 1500; i++) names.add("Person Number" + i + " Surname"); names.add("Farhan Kampus");
        long t = System.nanoTime(); for (int i = 0; i < 20; i++) assertEquals("hello there", Command.letter("text farhan hello there", names)[1]);
        assertTrue((System.nanoTime() - t) / 1e6 + " ms", System.nanoTime() - t < 1_000_000_000L);
    }

    @Test public void soundsAreStillTheSame() throws Exception {
        java.lang.reflect.Method m = Command.class.getDeclaredMethod("sound", String.class); m.setAccessible(true); java.util.Random r = new java.util.Random(3); String[] bits = {"a", "e", "ght", "ph", "ck", "l", "ll", "k", "t", "e", "ee"};
        for (int n = 0; n < 20000; n++) { StringBuilder b = new StringBuilder(); for (int i = r.nextInt(7); i > 0; i--) b.append(bits[r.nextInt(bits.length)]); String w = b.toString();
            assertEquals(w, w.replace("ght", "t").replace("ph", "f").replace("ck", "k").replaceAll("(.)\\1", "$1").replaceAll("(?<=..)e$", ""), m.invoke(null, w)); }
    }

    @Test public void knowsAnAnswerFromAChangeOfPlan() {
        String q = "Send \u201cI will be late\u201d to Farhan?";
        for (String s : new String[]{"yes", "Yes, send it.", "no", "no don't send it", "nope not him", "yes send I will be late to farhan", "okay boss", "ya kirim aja", "enggak jangan", "um no", "stop", "send it to farhan please", "no thank you"}) assertEquals(s, "", Command.change(s, q));
        String[][] more = {{"no not him, tell nadia", "tell nadia"}, {"No, Nadia.", "Nadia."}, {"yes but send it to nadia", "send it to nadia"}, {"no say I'm on my way", "say I'm on my way"}, {"tell nadia instead", "tell nadia instead"}, {"bukan, ke nadia", "ke nadia"}, {"wait actually call him in ten minutes", "call him in ten minutes"}};
        for (String[] m : more) assertEquals(m[1], Command.change(m[0], q));
        List<String> n = java.util.Arrays.asList("Farhan", "Nadia Putri", "Dimas");
        for (String s : new String[]{"tell nadia", "Nadia.", "send it to nadia", "tell nadia instead", "ke nadia", "it's for nadia", "I meant Nadia Putri"}) assertTrue(s, Command.plain(String.valueOf(Command.instead(s, n))).startsWith("nadia"));
        String[][] words = {{"say good morning instead", "good morning"}, {"say I'm on my way", "I'm on my way"}, {"change it to see you at 8.", "see you at 8"}, {"bilang aku telat aja", "aku telat"}};
        for (String[] w : words) assertEquals(w[1], Command.reworded(w[0])); for (String s : new String[]{"say it nicer", "say that I'm late", "make it shorter", "tell nadia", "Nadia"}) assertNull(s, Command.reworded(s));
        for (String s : new String[]{"say I'm on my way", "tell nadia I'm on my way", "call him in ten minutes", "zebra"}) assertNull(s, Command.instead(s, n));
    }
}
