package io.github.rampakmayesha95.jarvis;

import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class CommandTest {
    private static void is(String said, Command.Kind k, String what) { Command c = Command.parse(said); assertEquals(said, k, c.kind); assertEquals(said, what, c.what); }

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
}
