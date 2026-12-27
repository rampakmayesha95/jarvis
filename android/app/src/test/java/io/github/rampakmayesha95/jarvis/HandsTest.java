package io.github.rampakmayesha95.jarvis;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.graphics.Rect;
import android.os.Looper;
import android.view.accessibility.AccessibilityNodeInfo;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** A pretend tablet screen with several lists side by side, like YouTube. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class HandsTest {
    public static class Fake extends Hands {
        AccessibilityNodeInfo root; List<Rect> swipes = new ArrayList<>(); Runnable onSwipe = () -> { };
        @Override AccessibilityNodeInfo root() { return root; }
        @Override public boolean drag(android.graphics.Path p) { android.graphics.RectF r = new android.graphics.RectF(); p.computeBounds(r, true); Rect q = new Rect(); r.round(q); swipes.add(q); onSwipe.run(); return true; }
    }
    private static AccessibilityNodeInfo node(AccessibilityNodeInfo parent, String text, int l, int t, int r, int b, boolean scroll) {
        AccessibilityNodeInfo n = AccessibilityNodeInfo.obtain(); n.setText(text); n.setBoundsInScreen(new Rect(l, t, r, b)); n.setScrollable(scroll); n.setVisibleToUser(true); n.setPackageName("com.google.android.youtube");
        if (parent != null) shadowOf(parent).addChild(n); return n;
    }
    private final Fake h = Robolectric.buildService(Fake.class).get();
    private Boolean result;
    private void go(boolean down, int floor) { go(down ? "scroll down" : "scroll up", floor); }
    private void go(String said, int floor) { Command c = Command.parse(said); result = null; h.scroll(Hands.Way.valueOf(c.kind.name()), c.what, c.allTheWay, floor, ok -> result = ok); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(40)); }

    @Test public void movesTheBigListNotTheFirstOne() {
        h.root = node(null, "", 0, 0, 2000, 1250, false);
        AccessibilityNodeInfo chips = node(h.root, "", 0, 1020, 560, 1090, true), big = node(h.root, "", 1400, 40, 2000, 1170, true), item = node(big, "Video", 1420, 600, 1980, 900, false);
        List<String> used = new ArrayList<>();
        shadowOf(chips).setOnPerformActionListener((a, b) -> { used.add("chips"); return true; });
        shadowOf(big).setOnPerformActionListener((a, b) -> { used.add("big"); item.setBoundsInScreen(new Rect(1420, 100, 1980, 400)); return true; });
        go(true, 830); assertTrue(result); assertEquals(java.util.Arrays.asList("big"), used); assertTrue(h.swipes.isEmpty());
    }

    @Test public void swipesWhenTheAppOnlyPretends() {
        h.root = node(null, "", 0, 0, 2000, 1250, false);
        AccessibilityNodeInfo big = node(h.root, "", 1400, 40, 2000, 1170, true), item = node(big, "Video", 1420, 600, 1980, 900, false);
        shadowOf(big).setOnPerformActionListener((a, b) -> true);
        h.onSwipe = () -> item.setBoundsInScreen(new Rect(1420, 100, 1980, 400));
        go(true, 830); assertTrue(result); assertEquals(1, h.swipes.size());
        Rect s = h.swipes.get(0); assertTrue("stays in the list and above the pop-up " + s, s.left >= 1400 && s.right <= 2000 && s.top >= 40 && s.bottom < 830);
    }

    @Test public void neverTouchesTheCategoryRow() {
        h.root = node(null, "", 0, 0, 2000, 1250, false);
        AccessibilityNodeInfo row = node(h.root, "", 0, 130, 2000, 210, true), main = node(h.root, "", 0, 210, 2000, 1170, true); node(row, "Music", 100, 140, 300, 200, false); node(main, "Video", 0, 300, 900, 800, false);
        List<String> used = new ArrayList<>();
        shadowOf(row).setOnPerformActionListener((a, b) -> { used.add("row"); return true; });
        shadowOf(main).setOnPerformActionListener((a, b) -> { used.add("main"); return false; }); // already at the end
        go(true, 830); assertFalse(result); assertEquals(java.util.Arrays.asList("main"), used);
        for (Rect s : h.swipes) assertTrue("swipes only on the main page", s.top >= 210);
    }

    /** WhatsApp on a tablet: sliding tabs hold the chat list, next to an empty chat. */
    @Test public void scrollsTheChatsAndNotTheTabs() {
        for (String kind : new String[]{"androidx.viewpager.widget.ViewPager", "android.view.ViewGroup"}) {
            h.root = node(null, "", 0, 0, 2000, 1250, false); AccessibilityNodeInfo tabs = node(h.root, "", 130, 40, 800, 1170, true), chats = node(tabs, "", 130, 300, 800, 1170, true), row = node(chats, "Study group", 150, 900, 780, 1000, false);
            tabs.setClassName(kind); List<String> did = new ArrayList<>();
            shadowOf(tabs).setOnPerformActionListener((a, b) -> { did.add("changed tab"); row.setText("Updates"); return true; });
            shadowOf(chats).setOnPerformActionListener((a, b) -> { did.add("chats"); row.setBoundsInScreen(new Rect(150, 400, 780, 500)); return true; });
            go("scroll down", 900); assertTrue(result); assertEquals(kind, java.util.Arrays.asList("chats"), did);
        }
    }

    @Test public void allTheWayDownKeepsGoing() {
        h.root = node(null, "", 0, 0, 2000, 1250, false); AccessibilityNodeInfo big = node(h.root, "", 0, 40, 2000, 1170, true), item = node(big, "Video", 0, 1000, 1980, 1100, false); int[] n = {0};
        shadowOf(big).setOnPerformActionListener((a, b) -> { if (n[0] == 7) return false; n[0]++; item.setBoundsInScreen(new Rect(0, 1000 - 100 * n[0], 1980, 1100 - 100 * n[0])); return true; });
        go("scroll to the bottom", 1200); assertTrue(result); assertEquals("until it can't go further", 7, n[0]);
    }

    @Test public void saysSoWhenNothingMoves() { h.root = node(null, "", 0, 0, 2000, 1250, false); node(node(h.root, "", 0, 0, 2000, 1170, true), "x", 0, 0, 50, 50, false); go(true, 830); assertFalse(result); }

    @Test public void staysOutOfBanks() { h.root = node(null, "", 0, 0, 2000, 1250, true); h.root.setPackageName("com.maybank2u.life"); go(true, 830); assertFalse(result); assertTrue(h.swipes.isEmpty()); }

    /** A video page: comments on the left, a bigger list of videos on the right, and a row of filters. */
    private final List<String> used = new ArrayList<>();
    private AccessibilityNodeInfo part(AccessibilityNodeInfo p, String name, String text, int l, int t, int r, int b) {
        AccessibilityNodeInfo n = node(p, "", l, t, r, b, true), x = node(n, text, l + 5, t + 5, r - 5, t + 50, false);
        shadowOf(n).setOnPerformActionListener((a, z) -> { used.add(name); int d = used.size(); x.setBoundsInScreen(new Rect(l + 5, t + 5 + d, r - 5, t + 50 + d)); return true; });
        return n;
    }
    private String first(String said) { used.clear(); go(said, 2000); return used.isEmpty() ? "none" : used.get(0); }

    @Test public void picksWhatMakesSense() {
        h.root = node(null, "", 0, 0, 2000, 1250, false);
        AccessibilityNodeInfo comments = part(h.root, "comments", "Comments 412", 0, 800, 1380, 1170);
        part(h.root, "videos", "Up next", 1400, 40, 2000, 1170); part(h.root, "filters", "Music", 0, 700, 1380, 770);
        assertEquals("videos", first("scroll down"));
        assertEquals("comments", first("scroll the comments")); assertEquals("carries on with the one just used", "comments", first("scroll down more"));
        assertEquals("videos", first("scroll down the right side")); assertEquals("comments", first("scroll the left side down"));
        assertEquals("videos", first("scroll the right side up")); assertEquals("filters", first("scroll right"));
        h.used(comments); assertEquals("follows your finger", "comments", first("scroll down"));
        used.clear(); go("scroll all the way down", 2000); assertTrue(used.size() > 5);
    }

    private static void is(String said, Command.Kind k, String where, boolean end) { Command c = Command.parse(said); assertEquals(said, k, c.kind); assertEquals(said, where, c.what); assertEquals(said, end, c.allTheWay); }
    @Test public void worksOutWhichPartYouMean() {
        is("scroll the comments down", Command.Kind.DOWN, "comments", false); is("scroll down in the chat", Command.Kind.DOWN, "chat", false);
        is("scroll to the top", Command.Kind.UP, "", true); is("go all the way down", Command.Kind.DOWN, "", true); is("scroll the right side down", Command.Kind.DOWN, "right", false);
        is("scroll right", Command.Kind.RIGHT, "", false); is("scroll the categories to the left", Command.Kind.LEFT, "categories", false); is("geser ke atas", Command.Kind.UP, "", false);
        assertEquals(Command.Kind.OPEN, Command.parse("go to Settings").kind);
    }

    @Test public void understandsLooseWords() {
        for (String w : new String[]{"scroll", "scroll down", "scroll down a bit", "scroll down more", "scroll the page down", "keep scrolling", "ke bawah"}) assertEquals(w, Command.Kind.DOWN, Command.parse(w).kind);
        for (String w : new String[]{"scroll up", "scroll back up", "scroll up a little", "scroll the page up", "ke atas"}) assertEquals(w, Command.Kind.UP, Command.parse(w).kind);
    }
}
