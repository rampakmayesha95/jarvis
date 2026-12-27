package io.github.rampakmayesha95.jarvis;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** The eyes and hands. It looks at the screen only when you ask, and keeps nothing. */
public class Hands extends AccessibilityService {
    static Hands on;

    @Override protected void onServiceConnected() { on = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }
    @Override public boolean onUnbind(android.content.Intent i) { on = null; return super.onUnbind(i); }
    @Override public void onDestroy() { on = null; super.onDestroy(); }

    /** The app in front, or null when it is one Jarvis must stay out of. */
    AccessibilityNodeInfo screen() { AccessibilityNodeInfo r = getRootInActiveWindow(); return r == null || Command.offLimits(r.getPackageName()) ? null : r; }

    String app() { AccessibilityNodeInfo r = screen(); return r == null ? "" : String.valueOf(r.getPackageName()); }

    private static void walk(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> out, int deep) {
        if (n == null || deep > 60 || out.size() > 3000) return;
        if (n.isVisibleToUser()) out.add(n);
        for (int i = 0; i < n.getChildCount(); i++) walk(n.getChild(i), out, deep + 1);
    }

    private List<AccessibilityNodeInfo> all() { List<AccessibilityNodeInfo> l = new ArrayList<>(); walk(screen(), l, 0); return l; }

    static String label(AccessibilityNodeInfo n) {
        if (n.isPassword()) return "";
        CharSequence t = n.getText() != null && n.getText().length() > 0 ? n.getText() : n.getContentDescription();
        return t == null ? "" : t.toString().trim();
    }

    List<String> words(int most) {
        LinkedHashSet<String> s = new LinkedHashSet<>();
        for (AccessibilityNodeInfo n : all()) { String t = label(n); if (t.length() > 1 && t.length() < 200) s.add(t.length() > 60 ? t.substring(0, 60) : t); if (s.size() >= most) break; }
        return new ArrayList<>(s);
    }

    AccessibilityNodeInfo find(String... wanted) {
        List<AccessibilityNodeInfo> l = all();
        List<String> names = new ArrayList<>();
        for (AccessibilityNodeInfo n : l) names.add(label(n));
        for (String w : wanted) { List<Integer> m = Command.match(w, names); if (!m.isEmpty()) return l.get(m.get(0)); }
        return null;
    }

    /** A picture button by its exact name. Chat messages are text, so an old "Voice call" message never matches. */
    AccessibilityNodeInfo icon(String... names) {
        for (String w : names) for (AccessibilityNodeInfo n : all()) if (n.isEnabled() && (n.getText() == null || n.getText().length() == 0) && n.getContentDescription() != null && w.equalsIgnoreCase(n.getContentDescription().toString().trim())) return n;
        return null;
    }

    String icons() {
        LinkedHashSet<String> s = new LinkedHashSet<>();
        for (AccessibilityNodeInfo n : all()) if (n.isClickable() && n.getContentDescription() != null && s.size() < 12) s.add(n.getContentDescription().toString());
        return String.join(", ", s);
    }

    String textOf(String id) { AccessibilityNodeInfo r = screen(); if (r == null) return ""; List<AccessibilityNodeInfo> l = r.findAccessibilityNodeInfosByViewId(id); return l.isEmpty() ? "" : label(l.get(0)); }

    boolean tap(AccessibilityNodeInfo n) {
        if (n == null) return false;
        for (AccessibilityNodeInfo x = n; x != null; x = x.getParent()) if (x.isClickable() && x.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        if (r.isEmpty() || r.left < 0 || r.top < 0) return false;
        Path p = new Path();
        p.moveTo(r.exactCenterX(), r.exactCenterY());
        return dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p, 0, 60)).build(), null, null);
    }

    boolean scroll(boolean down) {
        for (AccessibilityNodeInfo n : all()) if (n.isScrollable() && n.performAction(down ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) return true;
        return false;
    }
}
