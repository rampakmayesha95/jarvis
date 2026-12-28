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

    @Override protected void onServiceConnected() { on = this; Bubble.fresh(this); }
    @Override public void onInterrupt() { }
    @Override public boolean onUnbind(android.content.Intent i) { on = null; Bubble.fresh(this); return super.onUnbind(i); }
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

    String textOf(String id) { for (AccessibilityNodeInfo n : all()) if (id.equals(n.getViewIdResourceName())) return label(n); return ""; }

    /** The thing on the screen that you most likely mean by these words. Sure means it only answers when there is little doubt. */
    AccessibilityNodeInfo target(String words, boolean sure) {
        AccessibilityNodeInfo n = aim(Command.plain(words), sure);
        if (n != null) return n;
        String less = Command.plain(words).replaceFirst(" (chat|tab|page|group|button|icon|file|folder|channel|menu|section|box|bar|field|one)$", "").replaceFirst(" s$", "").replaceFirst("^(the|my|to|on|a|chat with|chat) ", "");
        return less.isEmpty() ? null : aim(less, sure);
    }
    private AccessibilityNodeInfo aim(String w, boolean sure) {
        AccessibilityNodeInfo best = null; int top = sure ? 64 : 29;
        if (w.length() < 2) return null;
        for (AccessibilityNodeInfo n : all()) {
            if (n.isPassword()) continue;
            boolean press = n.isEditable();
            for (AccessibilityNodeInfo x = n; x != null && !press; x = x.getParent()) press = x.isClickable();
            if (sure && !press) continue;
            int v = 0;
            for (CharSequence c : new CharSequence[]{n.getText(), n.getContentDescription(), n.getHintText()}) if (c != null) v = Math.max(v, fit(w, Command.plain(c.toString())));
            String id = n.getViewIdResourceName();
            if (v == 0 && id != null && id.contains("/")) v = Math.min(38, fit(w, Command.plain(id.substring(id.indexOf('/') + 1).replace('_', ' '))));
            if (v == 0) continue;
            if (!press) v -= 25;
            if (v > top) { top = v; best = n; }
        }
        return best;
    }
    private static int fit(String w, String t) {
        if (t.isEmpty()) return 0;
        if (t.equals(w) || t.replace(" ", "").equals(w.replace(" ", ""))) return 100;
        int extra = Math.min(30, (t.length() - w.length()) / 5), v = 0;
        if (t.startsWith(w + " ")) v = 88; else if ((" " + t + " ").contains(" " + w + " ")) v = 74;
        else {
            boolean start = true, close = true;
            for (String a : w.split(" ")) { boolean s = false, c = false; for (String b : t.split(" ")) { s |= a.length() >= 3 && b.startsWith(a) || a.equals(b); c |= Command.near(a, b); } start &= s; close &= s || c; }
            v = start ? 66 : close ? 52 : 0;
        }
        return v == 0 ? 0 : Math.max(1, v - extra);
    }

    /** Presses and holds, the way you select a file or a message. */
    boolean hold(AccessibilityNodeInfo n) {
        if (n == null) return false;
        for (AccessibilityNodeInfo x = n; x != null; x = x.getParent()) if (x.isLongClickable() && x.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)) return true;
        Rect r = box(n);
        if (r.isEmpty() || r.left < 0 || r.top < 0) return false;
        Path p = new Path(); p.moveTo(r.exactCenterX(), r.exactCenterY());
        return finger(p, 700);
    }

    boolean tap(AccessibilityNodeInfo n) {
        if (n == null) return false;
        for (AccessibilityNodeInfo x = n; x != null; x = x.getParent()) if (x.isClickable() && x.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        if (r.isEmpty() || r.left < 0 || r.top < 0) return false;
        Path p = new Path();
        p.moveTo(r.exactCenterX(), r.exactCenterY());
        return finger(p, 60);
    }

    interface Done { void done(boolean ok); }

    private Rect lastBox; private String lastApp = ""; private long lastTime; // where a finger or Jarvis last scrolled, nothing else

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) { Focus.guard(this, e.getPackageName()); return; }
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
        if (String.valueOf(n.getClassName()).matches("(?i).*(pager|horizontal|carousel|tablayout|gallery).*")) return true; // tabs you slide between, such as Chats and Updates
        Rect r = box(n);
        return r.width() > 2.5 * r.height() && r.height() < 200 * getResources().getDisplayMetrics().density ? true : null;
    }

    /** Whether what you said has a name in it that is on the screen now. */
    /** Names on the screen. The microphone listens for these a little harder. */
    ArrayList<String> hints() { java.util.LinkedHashSet<String> s = new java.util.LinkedHashSet<>(); if (screen() != null) for (AccessibilityNodeInfo n : all()) { String t = n.isPassword() || n.isEditable() ? "" : Mind.tidy(label(n)); if (t.length() > 2 && t.length() <= 60 && t.matches(".*\\p{L}.*")) s.add(t); if (s.size() >= 60) break; } return new ArrayList<>(s); }
    boolean speaksOf(String said) {
        String[] w = Command.plain(said).split(" ");
        for (AccessibilityNodeInfo n : all()) { String t = Command.plain(label(n)); if (t.isEmpty() || t.length() > 40) continue; for (String x : t.split(" ")) if (x.length() >= 4) for (String y : w) if (y.length() >= 4 && Command.near(x, y)) return true; }
        return false;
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
        // a page that merely holds the real list, such as sliding tabs without a clear name, comes after what is inside it
        for (AccessibilityNodeInfo out : l) for (AccessibilityNodeInfo in : l) if (in != out && inside(in, out) && area(in) * 10 >= area(out) * 3 && s.get(in) <= s.get(out)) s.put(in, s.get(out) + .01);
        l.sort((x, y) -> Double.compare(s.get(y), s.get(x)));
        return l.size() > 4 ? new ArrayList<>(l.subList(0, 4)) : l;
    }

    private static boolean inside(AccessibilityNodeInfo in, AccessibilityNodeInfo out) { for (AccessibilityNodeInfo x = in.getParent(); x != null; x = x.getParent()) if (x.equals(out)) return true; return false; }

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
            lifted(0, () -> { if (!places(n).equals(before)) ok.run(); else no.run(); });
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


    boolean drag(Path p) { return finger(p, 350); }

    /* ---------- typing ---------- */

    private static final java.util.regex.Pattern DOOR = java.util.regex.Pattern.compile("(?i)\\b(type|message|write|search|ask|comment|reply|note|cari|telusuri|ketik|pesan|tulis|komentar|balas)\\b");
    private volatile long downAt = -1, upAt = -1; // when Jarvis itself last touched the screen, and when that ended
    private volatile int fingers;

    /** Every touch Jarvis makes goes through here, so it can be told apart from yours. */
    private boolean finger(Path p, long ms) {
        int me = ++fingers; downAt = android.os.SystemClock.uptimeMillis(); upAt = -1;
        boolean ok = dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p, 0, ms)).build(), new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription g) { end(); }
            @Override public void onCancelled(GestureDescription g) { end(); }
            private void end() { if (me == fingers) upAt = android.os.SystemClock.uptimeMillis(); }
        }, null);
        if (!ok) upAt = downAt; else ui.postDelayed(() -> { if (me == fingers && upAt < 0) upAt = android.os.SystemClock.uptimeMillis(); }, ms + 3000); // in case Android never says it ended
        return ok;
    }
    /** Whether a touch at that moment was Jarvis's own. A slow tablet reports touches late, so it goes by when they happened. */
    boolean mine(long when) { return downAt >= 0 && when >= downAt - 50 && (upAt < 0 || when <= upAt + 250); }
    /** Goes on once its own finger is off the screen and the page had a moment to move. */
    private void lifted(int tries, Runnable then) { ui.postDelayed(() -> { if (upAt < 0 && tries < 20) lifted(tries + 1, then); else ui.postDelayed(then, 450); }, 150); }

    private static boolean canType(AccessibilityNodeInfo n) { return n.isEditable() && n.isEnabled() && !n.isPassword(); }

    /** The best place to type: the box you named, then the one with the cursor, then the message box at the bottom or the biggest one. */
    AccessibilityNodeInfo field(String where) {
        AccessibilityNodeInfo best = null, r = screen();
        if (r == null) return null;
        double top = -1; Rect whole = box(r);
        for (AccessibilityNodeInfo n : all()) {
            if (!canType(n)) continue;
            Rect b = box(n);
            double v = 1 + (double) b.width() / Math.max(1, whole.width()) + .5 * (b.exactCenterY() - whole.top) / Math.max(1, whole.height()) + (n.isFocused() ? 5 : 0);
            if (!where.isEmpty() && named(n, where)) v += 10;
            if (v > top) { top = v; best = n; }
        }
        return best;
    }
    static boolean named(AccessibilityNodeInfo n, String where) {
        String all = Command.plain(label(n) + " " + n.getHintText() + " " + n.getContentDescription() + " " + n.getViewIdResourceName());
        for (String w : Command.plain(where).split(" ")) if (w.length() > 2 && !w.matches("box|field|bar|the|kolom") && all.contains(w)) return true;
        return false;
    }

    /** Something that opens a place to type when none is showing yet, such as a search icon. */
    AccessibilityNodeInfo door(String where) {
        AccessibilityNodeInfo best = null; int size = 999;
        for (AccessibilityNodeInfo n : all()) {
            String t = label(n);
            if (t.isEmpty() || t.length() > 40 || Command.risky(t) || !(where.isEmpty() ? DOOR.matcher(t).find() : named(n, where))) continue;
            boolean can = false; for (AccessibilityNodeInfo x = n; x != null && !can; x = x.getParent()) can = x.isClickable();
            if (can && t.length() < size) { size = t.length(); best = n; }
        }
        return best;
    }

    /** Types without sending. The answer is empty when it worked, or says what went wrong. */
    void type(String text, String where, java.util.function.Consumer<String> d) { type(text, where, false, 0, d); }
    void retype(String text, String where, java.util.function.Consumer<String> d) { type(text, where, true, 0, d); }
    private void type(String text, String where, boolean fresh, int tries, java.util.function.Consumer<String> d) {
        AccessibilityNodeInfo n = field(where);
        if (n != null) { d.accept(put(n, text, fresh) ? "" : "That box didn't let me type."); return; }
        if (tries >= 4) { d.accept("I can't find a place to type here."); return; }
        if (tries > 0 && write(text)) { d.accept(""); return; }
        if (tries == 1) { AccessibilityNodeInfo o = door(where); if (o != null) tap(o); }
        ui.postDelayed(() -> type(text, where, fresh, tries + 1, d), 450);
    }

    boolean put(AccessibilityNodeInfo n, String text, boolean replace) {
        if (n == null || !canType(n)) return false;
        String old = n.getText() == null || n.isShowingHintText() || replace ? "" : n.getText().toString();
        n.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        android.os.Bundle b = new android.os.Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, old.isEmpty() || Character.isWhitespace(old.charAt(old.length() - 1)) ? old + text : old + " " + text);
        return n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b) || write(text);
    }

    /** Types at the cursor like a keyboard does, for apps that draw their own page, such as Google Docs. Android 13 and newer. */
    boolean write(String text) {
        if (android.os.Build.VERSION.SDK_INT < 33 || getInputMethod() == null) return false;
        android.accessibilityservice.InputMethod.AccessibilityInputConnection c = getInputMethod().getCurrentInputConnection();
        android.view.inputmethod.EditorInfo e = getInputMethod().getCurrentInputEditorInfo();
        if (c == null || e == null || screen() == null || (e.inputType & 0xfff) == 0x81 || (e.inputType & 0xfff) == 0x91 || (e.inputType & 0xfff) == 0xe1 || (e.inputType & 0xfff) == 0x12) return false; // never into a password
        c.commitText(text, 1, null);
        return true;
    }

    boolean inChat() { return Calls.WHATSAPP.equals(app()) && writing() != null; }

    /** Whether the chat with this name is already the open one: its name sits at the top, above the message box. */
    boolean chatOpen(String who) { return !chatName(who).isEmpty(); }

    /** The name at the top of the open chat when it fits the one you said, also when it was heard a little wrong. Empty when another chat, or none, is open. */
    String chatName(String who) {
        AccessibilityNodeInfo f = writing(), r = screen();
        if (f == null || r == null) return "";
        Rect m = box(f), whole = box(r);
        for (AccessibilityNodeInfo n : all()) { Rect b = box(n); if (b.top < whole.top + whole.height() * .14 && b.right > m.left && b.bottom < m.top && fit(Command.plain(who), Command.plain(label(n))) >= 45) return label(n); }
        return "";
    }

    /** Who the open chat is with, whatever name you said. Empty when that can't be seen. */
    String chatWith() {
        AccessibilityNodeInfo f = writing(), r = screen(), best = null;
        if (f == null || r == null) return "";
        Rect m = box(f), whole = box(r);
        for (AccessibilityNodeInfo n : all()) {
            CharSequence c = n.getText(); Rect b = box(n);
            if (c == null || c.toString().trim().isEmpty() || n.isEditable() || b.top >= whole.top + whole.height() * .14 || b.right <= m.left || b.bottom >= m.top) continue;
            if (String.valueOf(n.getViewIdResourceName()).endsWith("contact_name")) return c.toString().trim();
            if (best == null || b.top < box(best).top - 4 || Math.abs(b.top - box(best).top) <= 4 && b.left < box(best).left) best = n;
        }
        return best == null ? "" : best.getText().toString().trim();
    }

    /** What is written in the message box and not sent yet. */
    String draft() { AccessibilityNodeInfo f = writing(); if (f == null || android.os.Build.VERSION.SDK_INT >= 26 && f.isShowingHintText()) return ""; CharSequence c = f.getText(); String t = c == null ? "" : c.toString().trim(); return t.equals(String.valueOf(f.getHintText())) || t.equals("Message") || t.equals("Pesan") ? "" : t; }

    /** Whether a chat with exactly this name is in the list or open. */
    boolean chatHere(String who) { String w = Command.plain(who); if (!Calls.WHATSAPP.equals(app())) return false; AccessibilityNodeInfo n = chatRow(who); if (n == null) return false; CharSequence c = n.getText() != null ? n.getText() : n.getContentDescription(); return Command.plain(String.valueOf(c)).equals(w); }

    /** The box where a chat message goes. Never a search box. */
    AccessibilityNodeInfo writing() { AccessibilityNodeInfo f = field("message"); return f != null && (named(f, "message") || named(f, "pesan") || String.valueOf(f.getViewIdResourceName()).endsWith(":id/entry")) ? f : null; }

    /** The chat with this name in the list. The name itself has to fit, not the words of a message under it. */
    AccessibilityNodeInfo chatRow(String who) {
        String w = Command.plain(who); AccessibilityNodeInfo best = null; int top = 44;
        for (AccessibilityNodeInfo n : all()) {
            CharSequence c = n.getText() != null ? n.getText() : n.getContentDescription();
            if (c == null || n.isEditable() || c.length() > 60) continue;
            AccessibilityNodeInfo row = n; while (row != null && !row.isClickable()) row = row.getParent();
            if (row == null) continue;
            if (row != n && box(n).top > box(row).top + box(row).height() * .45) continue; // the lower line is the last message, not the name
            int v = fit(w, Command.plain(c.toString()));
            if (v > top) { top = v; best = n; }
        }
        return best;
    }

    /** The names in the chat list, without the messages under them. */
    List<String> chats() {
        List<String> l = new ArrayList<>(); if (!Calls.WHATSAPP.equals(app())) return l; AccessibilityNodeInfo f = writing(); int edge = f == null ? Integer.MAX_VALUE : box(f).left; // the open chat is to the right of the list on a wide screen
        for (AccessibilityNodeInfo n : all()) {
            CharSequence c = n.getText(); if (c == null || n.isEditable() || c.length() > 60 || box(n).left >= edge) continue;
            AccessibilityNodeInfo row = n; while (row != null && !row.isClickable()) row = row.getParent();
            if (row != null && row != n && box(n).top <= box(row).top + box(row).height() * .45) l.add(c.toString());
        }
        String open = chatWith(); if (!open.isEmpty()) l.add(open);
        return l;
    }

    int boxes() { int n = 0; for (AccessibilityNodeInfo x : all()) if (canType(x)) n++; return n; }

    /** Presses the keyboard's go or search button. */
    boolean enter() { AccessibilityNodeInfo n = field(""); return n != null && android.os.Build.VERSION.SDK_INT >= 30 && n.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId()); }

    /* ---------- for Takeover ---------- */

    private List<AccessibilityNodeInfo> seen = new ArrayList<>();
    private String seenApp = "";

    /** The screen as a short numbered list. Passwords are never in it. */
    String look() {
        AccessibilityNodeInfo r = screen();
        lookedAt = r == null ? "" : content();
        seen = new ArrayList<>(); seenApp = app(); marks = new ArrayList<>(); List<int[]> big = new ArrayList<>();
        if (r == null) return "SCREEN: not allowed in this app. Stay out of it and say so.";
        StringBuilder b = new StringBuilder("SCREEN of " + seenApp + "\n");
        java.util.HashSet<String> had = new java.util.HashSet<>();
        for (AccessibilityNodeInfo n : all()) {
            boolean type = n.isEditable(), press = n.isClickable() || n.isCheckable();
            String t = n.isPassword() ? "(password, leave alone)" : label(n);
            if (press && t.isEmpty()) t = inside(n);
            if (t.isEmpty() && !type) continue;
            if (!type && !press) for (AccessibilityNodeInfo x = n.getParent(); x != null && !press; x = x.getParent()) if (x.isClickable()) press = true;
            t = t.replaceAll("\\s+", " "); if (t.length() > 160) t = t.substring(0, 160) + "\u2026";
            if (!had.add(t + type + box(n).toShortString())) continue;
            if (!type && press && had.contains("press " + t)) continue;
            if (press) had.add("press " + t);
            seen.add(n); Rect at = box(n); boolean large = press && at.width() * (long) at.height() > box(r).width() * (long) box(r).height() / 40 && at.height() > box(r).height() / 12;
            if (large) { if (big.isEmpty() || Math.abs(big.get(big.size() - 1)[0] - at.top) > at.height() / 3) big.add(new int[]{at.top, 0}); big.get(big.size() - 1)[1]++; marks.add(new int[]{seen.size(), at.left, at.top}); }
            b.append(seen.size()).append(type ? " [type here" + (n.isFocused() ? ", cursor" : "") + "] " : press ? " [tap] " : " ").append(t.isEmpty() ? String.valueOf(n.getHintText()) : t);
            if (n.isCheckable()) b.append(n.isChecked() ? " (on)" : " (off)");
            if (large) b.append(" (row ").append(big.size()).append(", place ").append(big.get(big.size() - 1)[1]).append(')');
            b.append('\n');
            if (seen.size() >= 110 || b.length() > 9000) { b.append("(more below, scroll to see it)\n"); break; }
        }
        return b.toString();
    }
    private static String inside(AccessibilityNodeInfo n) { List<AccessibilityNodeInfo> l = new ArrayList<>(); walk(n, l, 0); StringBuilder b = new StringBuilder(); for (AccessibilityNodeInfo x : l) { String t = label(x); if (!t.isEmpty() && b.length() < 120) b.append(b.length() == 0 ? "" : ", ").append(t); } return b.toString(); }

    /** The thing with that number, if the same app is still in front and it is still there. */
    AccessibilityNodeInfo number(int i) { if (i < 1 || i > seen.size() || !app().equals(seenApp)) return null; AccessibilityNodeInfo n = seen.get(i - 1); return n.refresh() ? n : null; }
    static String name(AccessibilityNodeInfo n) { String t = label(n); return t.isEmpty() ? inside(n) : t; }

    /** Forgets what Android remembered about the screen, so the next look is a new one. */
    void fresh() { if (android.os.Build.VERSION.SDK_INT >= 33) try { clearCache(); } catch (RuntimeException ignored) { } }

    /** Waits until the screen stops changing, so the next step sees the finished page. */
    void settle(Runnable then) { settle("", 0, then); }
    private void settle(String before, int tries, Runnable then) {
        ui.postDelayed(() -> {
            String now = shape(); boolean old = !lookedAt.isEmpty() && tries < 5 && lookedAt.equals(content()); // exactly what it saw before the step, so the app is probably still busy with it
            if (old) fresh();
            if (tries >= 7 || tries > 0 && now.equals(before) && !old) then.run(); else settle(now, tries + 1, then);
        }, 220);
    }
    private String lookedAt = ""; // everything on the screen at the last look
    private String content() { StringBuilder b = new StringBuilder(shape()); for (AccessibilityNodeInfo n : all()) b.append(n.getText()).append(n.getContentDescription()).append(n.isChecked()).append(n.isSelected()).append(';'); return b.toString(); }
    private String shape() { List<AccessibilityNodeInfo> l = all(); StringBuilder b = new StringBuilder(app()).append(l.size()); for (int i = 0; i < l.size() && i < 60; i++) b.append(box(l.get(i)).toShortString()); return b.toString(); }

    /* ---------- real eyes: a picture of the screen ---------- */

    private volatile List<int[]> marks = new ArrayList<>(); // the big things on the list: number, left, top
    /** Writes the number of each big thing on the picture, so the picture and the list can't be mixed up. */
    static android.graphics.Bitmap mark(android.graphics.Bitmap b, Rect whole, List<int[]> marks) {
        if (marks.isEmpty()) return b;
        android.graphics.Canvas c = new android.graphics.Canvas(b); android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG); float s = Math.max(b.getWidth(), b.getHeight()) / 40f; p.setTextSize(s); p.setFakeBoldText(true);
        for (int[] m : marks) { String t = String.valueOf(m[0]); float x = Math.max(0, m[1] - whole.left), y = Math.max(0, m[2] - whole.top), w = p.measureText(t) + s * .5f; p.setColor(0xFFFF00C8); c.drawRect(x, y, x + w, y + s * 1.25f, p); p.setColor(0xFFFFFFFF); c.drawText(t, x + s * .25f, y + s, p); }
        return b;
    }
    private Rect pictured = new Rect(); // the part of the screen in the last picture

    /** Takes a picture of the app in front and gives it as JPEG text, or nothing when Android or privacy says no. */
    void see(java.util.function.Consumer<String> d) {
        AccessibilityNodeInfo r = screen();
        if (r == null || android.os.Build.VERSION.SDK_INT < 30) { d.accept(""); return; }
        for (AccessibilityNodeInfo n : all()) if (n.isPassword()) { Log.add("No picture: there is a password box here"); d.accept(""); return; }
        Rect whole = box(r);
        boolean[] done = {false};
        java.util.function.Consumer<String> once = t -> ui.post(() -> { if (!done[0]) { done[0] = true; d.accept(t); } });
        ui.postDelayed(() -> { if (!done[0]) { done[0] = true; Log.add("No picture: too slow"); d.accept(""); } }, 2000);
        shoot(r, 0, whole, once);
    }
    /** A picture of the app in front without the numbers and without Jarvis's own button in it. */
    void clean(java.util.function.Consumer<String> d) { Bubble.hide(this); ui.postDelayed(() -> { raw = true; see(p -> { raw = false; Bubble.fresh(this); d.accept(p); }); }, 300); }
    private volatile boolean raw;
    private void shoot(AccessibilityNodeInfo r, int tries, Rect whole, java.util.function.Consumer<String> d) {
        boolean window = android.os.Build.VERSION.SDK_INT >= 34; // newer Android can leave the pop-up out of the picture
        TakeScreenshotCallback c = new TakeScreenshotCallback() {
            @Override public void onSuccess(ScreenshotResult x) {
                try (android.hardware.HardwareBuffer b = x.getHardwareBuffer()) {
                    android.graphics.Bitmap hard = android.graphics.Bitmap.wrapHardwareBuffer(b, x.getColorSpace()), soft = hard.copy(android.graphics.Bitmap.Config.ARGB_8888, true);
                    pictured = window ? new Rect(whole) : new Rect(0, 0, soft.getWidth(), soft.getHeight());
                    d.accept(jpeg(raw ? soft : mark(soft, pictured, marks)));
                } catch (RuntimeException e) { Log.add("No picture: " + e.getClass().getSimpleName()); d.accept(""); }
            }
            @Override public void onFailure(int why) {
                if (why == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT && tries < 2) { ui.postDelayed(() -> shoot(r, tries + 1, whole, d), 450); return; }
                Log.add("No picture: Android said " + why); d.accept("");
            }
        };
        java.util.concurrent.Executor quiet = w -> new Thread(w, "eyes").start();
        try { if (window) takeScreenshotOfWindow(r.getWindowId(), quiet, c); else takeScreenshot(android.view.Display.DEFAULT_DISPLAY, quiet, c); } catch (RuntimeException e) { Log.add("No picture: " + e.getClass().getSimpleName()); d.accept(""); }
    }
    /** Small enough to send quickly, big enough to read. */
    static String jpeg(android.graphics.Bitmap b) {
        float k = Math.min(1, 1280f / Math.max(b.getWidth(), b.getHeight()));
        android.graphics.Bitmap s = k < 1 ? android.graphics.Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * k), Math.round(b.getHeight() * k), true) : b;
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        s.compress(android.graphics.Bitmap.CompressFormat.JPEG, 70, o);
        return android.util.Base64.encodeToString(o.toByteArray(), android.util.Base64.NO_WRAP);
    }

    /** Turns a spot in the picture, 0 to 1000 each way, into a place on the screen. */
    android.graphics.Point spot(int x, int y) { return pictured.isEmpty() || x < 0 || y < 0 || x > 1000 || y > 1000 ? null : new android.graphics.Point(pictured.left + Math.min(pictured.width() - 1, x * pictured.width() / 1000), pictured.top + Math.min(pictured.height() - 1, y * pictured.height() / 1000)); }

    /** What Android calls the thing at that place, if it has a name. */
    String nameAt(android.graphics.Point p) {
        AccessibilityNodeInfo best = null; long size = Long.MAX_VALUE;
        for (AccessibilityNodeInfo n : all()) { Rect b = box(n); long a = (long) b.width() * b.height(); if (b.contains(p.x, p.y) && a <= size && (n.isClickable() || !label(n).isEmpty())) { size = a; best = n; } }
        return best == null ? "" : name(best);
    }
    boolean poke(android.graphics.Point p, boolean hold) {
        Path w = new Path(); w.moveTo(p.x, p.y);
        return finger(w, hold ? 700 : 60);
    }

    /** Loads the page again: a refresh button if there is one, otherwise pulling the main list down from its top. */
    void refresh(int floor, Done d) {
        for (AccessibilityNodeInfo n : all()) if (n.isClickable() && Command.plain(label(n)).matches("(refresh|reload|muat ulang)( page| this page| tab)?")) { d.done(tap(n)); return; }
        List<AccessibilityNodeInfo> l = lists(false, "");
        if (l.isEmpty()) { d.done(false); return; }
        up(l.get(0), 30, () -> {
            Rect r = box(l.get(0)); int bottom = floor < r.top + 300 ? r.bottom : Math.min(r.bottom, floor); Path p = new Path();
            p.moveTo(r.exactCenterX(), r.top + (bottom - r.top) * .2f); p.lineTo(r.exactCenterX(), r.top + (bottom - r.top) * .85f);
            boolean ok = drag(p); ui.postDelayed(() -> d.done(ok), 700);
        });
    }
    private void up(AccessibilityNodeInfo n, int left, Runnable then) { if (left == 0 || !n.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) { ui.postDelayed(then, 250); return; } ui.postDelayed(() -> { n.refresh(); up(n, left - 1, then); }, 120); }
}
