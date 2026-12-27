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
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());

    @Override protected void onServiceConnected() { on = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }
    @Override public boolean onUnbind(android.content.Intent i) { on = null; return super.onUnbind(i); }
    @Override public void onDestroy() { on = null; super.onDestroy(); }

    /** The app in front, or null when it is one Jarvis must stay out of. */
    AccessibilityNodeInfo root() { return getRootInActiveWindow(); }
    AccessibilityNodeInfo screen() { AccessibilityNodeInfo r = root(); return r == null || Command.offLimits(r.getPackageName()) ? null : r; }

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

    interface Done { void done(boolean ok); }

    /** Lists that can go up and down, biggest first. Sideways rows are left out. */
    private List<AccessibilityNodeInfo> lists() {
        List<AccessibilityNodeInfo> l = new ArrayList<>();
        for (AccessibilityNodeInfo n : all()) {
            if (!n.isScrollable()) continue;
            List<AccessibilityNodeInfo.AccessibilityAction> a = n.getActionList();
            boolean side = a.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT) || a.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT);
            boolean tall = a.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP) || a.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN);
            Rect r = box(n);
            boolean strip = r.width() > 2.5 * r.height() && r.height() < 200 * getResources().getDisplayMetrics().density; // a row of categories or filters
            if (!strip && (!side || tall)) l.add(n);
        }
        l.sort((x, y) -> Long.compare(area(y), area(x)));
        return l.size() > 4 ? l.subList(0, 4) : l;
    }
    private static Rect box(AccessibilityNodeInfo n) { Rect r = new Rect(); n.getBoundsInScreen(r); return r; }
    private static long area(AccessibilityNodeInfo n) { Rect r = box(n); return (long) Math.max(0, r.width()) * Math.max(0, r.height()); }

    /** Where everything inside a list is right now, to tell whether it really moved. */
    private static String places(AccessibilityNodeInfo list) {
        list.refresh();
        List<AccessibilityNodeInfo> l = new ArrayList<>(); walk(list, l, 0);
        StringBuilder b = new StringBuilder();
        for (int i = 1; i < l.size() && i < 200; i++) b.append(box(l.get(i)).top).append(' ').append(label(l.get(i)).replaceAll("\\d+", "")).append('\n');
        return b.toString();
    }

    /** Scrolls the biggest list, checks that it moved, then tries a finger swipe, then the next list. floor is the top of the Jarvis pop-up. */
    void scroll(boolean down, int floor, Done d) { List<AccessibilityNodeInfo> l = lists(); if (l.isEmpty()) d.done(false); else scroll(l, 0, down, floor, d); }

    private void scroll(List<AccessibilityNodeInfo> l, int i, boolean down, int floor, Done d) {
        if (i >= l.size() || screen() == null) { d.done(false); return; }
        AccessibilityNodeInfo n = l.get(i);
        String before = places(n);
        boolean took = n.performAction(down ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        ui.postDelayed(() -> {
            if (took && !places(n).equals(before)) { d.done(true); return; }
            if (!swipe(box(n), down, floor)) { scroll(l, i + 1, down, floor, d); return; }
            ui.postDelayed(() -> { if (!places(n).equals(before)) d.done(true); else scroll(l, i + 1, down, floor, d); }, 900);
        }, took ? 600 : 0);
    }

    /** A finger swipe that stays inside the list and above the pop-up. */
    private boolean swipe(Rect r, boolean down, int floor) {
        r.bottom = Math.min(r.bottom, floor);
        if (r.height() < 160 || r.width() < 40 || r.left < 0 || r.top < 0) return false;
        float x = r.exactCenterX(), low = r.top + r.height() * .8f, high = r.top + r.height() * .25f;
        Path p = new Path();
        p.moveTo(x, down ? low : high); p.lineTo(x, down ? high : low);
        return drag(p);
    }

    boolean drag(Path p) { return dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p, 0, 350)).build(), null, null); }
}
