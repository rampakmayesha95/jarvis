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
    private void go(boolean down, int floor) { result = null; h.scroll(down, floor, ok -> result = ok); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(12)); }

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

    @Test public void saysSoWhenNothingMoves() { h.root = node(null, "", 0, 0, 2000, 1250, false); node(node(h.root, "", 0, 0, 2000, 1170, true), "x", 0, 0, 50, 50, false); go(true, 830); assertFalse(result); }

    @Test public void staysOutOfBanks() { h.root = node(null, "", 0, 0, 2000, 1250, true); h.root.setPackageName("com.maybank2u.life"); go(true, 830); assertFalse(result); assertTrue(h.swipes.isEmpty()); }

    @Test public void understandsLooseWords() {
        for (String w : new String[]{"scroll", "scroll down", "scroll down a bit", "scroll down more", "scroll the page down", "keep scrolling", "ke bawah"}) assertEquals(w, Command.Kind.DOWN, Command.parse(w).kind);
        for (String w : new String[]{"scroll up", "scroll back up", "scroll up a little", "scroll the page up", "ke atas"}) assertEquals(w, Command.Kind.UP, Command.parse(w).kind);
    }
}
