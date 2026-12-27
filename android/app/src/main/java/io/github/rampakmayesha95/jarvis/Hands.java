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

/** The eyes and hands. It reads the screen only when you ask. Between times it only notes which list was scrolled last, never what is in it. */
public class Hands extends AccessibilityService {
    static Hands on;
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());

    @Override protected void onServiceConnected() { on = this; }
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

    private Rect lastBox; private String lastApp = ""; private long lastTime; // where a finger or Jarvis last scrolled, nothing else

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_VIEW_SCROLLED || Command.offLimits(e.getPackageName())) return;
        AccessibilityNodeInfo n = e.getSource();
        if (n != null && sideways(n) == null) used(n);
    }
    void used(AccessibilityNodeInfo n) { lastBox = box(n); lastApp = String.valueOf(n.getPackageName()); lastTime = android.os.SystemClock.elapsedRealtime(); }

    /** True or false when a list says which way it goes, or its shape makes it plain. Null when it goes up and down as usual. */
    private Boolean sideways(AccessibilityNodeInfo n) {
        List<AccessibilityNodeInfo.AccessibilityAction> a = n.getActionList();
        boolean side = a.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT) || a.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT);
        boolean tall = a.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP) || a.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN);
        if (side != tall) return side ? true : null;
        Rect r = box(n);
        return r.width() > 2.5 * r.height() && r.height() < 200 * getResources().getDisplayMetrics().density ? true : null;
    }

    /** Everything that can scroll that way, best guess first: the one you named, then the one you were just using, then the big one in the middle. */
    List<AccessibilityNodeInfo> lists(boolean side, String where) {
        AccessibilityNodeInfo r = screen();
        List<AccessibilityNodeInfo> l = new ArrayList<>();
        if (r == null) return l;
        for (AccessibilityNodeInfo n : all()) if (n.isScrollable() && (sideways(n) != null) == side) l.add(n);
        Rect whole = box(r);
        java.util.Map<AccessibilityNodeInfo, Double> s = new java.util.IdentityHashMap<>();
        for (AccessibilityNodeInfo n : l) s.put(n, score(n, whole, where));
        l.sort((x, y) -> Double.compare(s.get(y), s.get(x)));
        return l.size() > 4 ? new ArrayList<>(l.subList(0, 4)) : l;
    }

    private double score(AccessibilityNodeInfo n, Rect whole, String where) {
        Rect b = box(n);
        double v = (double) area(n) / Math.max(1, (long) whole.width() * whole.height());
        if (b.contains(whole.centerX(), whole.centerY())) v *= 1.5;
        boolean fresh = lastBox != null && lastApp.equals(String.valueOf(n.getPackageName())) && android.os.SystemClock.elapsedRealtime() - lastTime < 120000;
        if (fresh && Rect.intersects(b, lastBox) && Math.abs(b.left - lastBox.left) < 40 && Math.abs(b.width() - lastBox.width()) < 80) v += 3;
        if (!where.isEmpty()) {
            double x = (b.exactCenterX() - whole.left) / Math.max(1, whole.width()), y = (b.exactCenterY() - whole.top) / Math.max(1, whole.height());
            if (where.matches(".*\\b(left|kiri)\\b.*")) v += 10 * (1 - x);
            else if (where.matches(".*\\b(right|kanan)\\b.*")) v += 10 * x;
            else if (where.matches(".*\\b(top|upper|atas)\\b.*")) v += 10 * (1 - y);
            else if (where.matches(".*\\b(bottom|lower|bawah)\\b.*")) v += 10 * y;
            else if (!where.matches(".*\\b(main|page|screen|middle|layar|halaman)\\b.*") && about(n, where)) v += 10 / (1 + 4 * v); // the smallest list that mentions it fits best
        }
        return v;
    }

    /** Whether a list, or the heading just above it, mentions what you said. */
    private static boolean about(AccessibilityNodeInfo n, String where) {
        String want = Command.plain(where).replaceAll("(s|es)$", "");
        if (want.length() < 3) return false;
        List<AccessibilityNodeInfo> l = new ArrayList<>(); walk(n, l, 0);
        AccessibilityNodeInfo up = n.getParent();
        if (up != null) for (int i = 0; i < up.getChildCount(); i++) if (up.getChild(i) != null && !up.getChild(i).isScrollable()) l.add(up.getChild(i));
        for (int i = 0; i < l.size() && i < 300; i++) if (Command.plain(label(l.get(i)) + " " + l.get(i).getViewIdResourceName()).contains(want)) return true;
        return false;
    }
    private static Rect box(AccessibilityNodeInfo n) { Rect r = new Rect(); n.getBoundsInScreen(r); return r; }
    private static long area(AccessibilityNodeInfo n) { Rect r = box(n); return (long) Math.max(0, r.width()) * Math.max(0, r.height()); }

    /** Where everything inside a list is right now, to tell whether it really moved. */
    private static String places(AccessibilityNodeInfo list) {
        list.refresh();
        List<AccessibilityNodeInfo> l = new ArrayList<>(); walk(list, l, 0);
        StringBuilder b = new StringBuilder();
        for (int i = 1; i < l.size() && i < 200; i++) b.append(box(l.get(i)).top).append(' ').append(box(l.get(i)).left).append(' ').append(label(l.get(i)).replaceAll("\\d+", "")).append('\n');
        return b.toString();
    }

    enum Way { DOWN, UP, RIGHT, LEFT; boolean on() { return this == DOWN || this == RIGHT; } boolean side() { return this == RIGHT || this == LEFT; } }

    /** Scrolls the best guess, checks that it moved, then tries a finger swipe, then the next guess. floor is the top of the Jarvis pop-up. */
    void scroll(Way way, String where, boolean allTheWay, int floor, Done d) {
        List<AccessibilityNodeInfo> l = lists(way.side(), where);
        if (l.isEmpty()) d.done(false); else scroll(l, 0, way, allTheWay ? 25 : 1, false, floor, d);
    }

    private void scroll(List<AccessibilityNodeInfo> l, int i, Way way, int times, boolean moved, int floor, Done d) {
        if (i >= l.size() || times == 0 || screen() == null) { d.done(moved); return; }
        AccessibilityNodeInfo n = l.get(i);
        String before = places(n);
        boolean took = n.performAction(way.on() ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        Runnable ok = () -> { used(n); scroll(l, i, way, times - 1, true, floor, d); }, no = () -> { if (moved) d.done(true); else scroll(l, i + 1, way, times, false, floor, d); };
        ui.postDelayed(() -> {
            if (took && !places(n).equals(before)) { ok.run(); return; }
            if (!swipe(box(n), way, floor)) { no.run(); return; }
            ui.postDelayed(() -> { if (!places(n).equals(before)) ok.run(); else no.run(); }, 900);
        }, took ? 500 : 0);
    }

    /** A finger swipe that stays inside the list and above the pop-up. */
    private boolean swipe(Rect r, Way way, int floor) {
        r.bottom = Math.min(r.bottom, floor);
        if ((way.side() ? r.width() : r.height()) < 160 || Math.min(r.width(), r.height()) < 40 || r.left < 0 || r.top < 0) return false;
        float x = r.exactCenterX(), y = r.exactCenterY(), low = r.top + r.height() * .8f, high = r.top + r.height() * .25f, far = r.left + r.width() * .8f, near = r.left + r.width() * .25f;
        Path p = new Path();
        if (way.side()) { p.moveTo(way.on() ? far : near, y); p.lineTo(way.on() ? near : far, y); } else { p.moveTo(x, way.on() ? low : high); p.lineTo(x, way.on() ? high : low); }
        return drag(p);
    }

    boolean drag(Path p) { return dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p, 0, 350)).build(), null, null); }
}
