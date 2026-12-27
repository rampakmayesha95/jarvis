package io.github.rampakmayesha95.jarvis;

import static org.robolectric.Shadows.shadowOf;
import android.app.Application;
import android.content.*;
import android.database.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Looper;
import android.view.accessibility.AccessibilityNodeInfo;
import java.time.Duration;
import java.util.*;
import java.util.function.Predicate;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowSettings;

/** Gives spoken commands to the real app code and the real Gemini, on a small pretend tablet whose apps react. Runs only when REAL holds the address of Gemini. Everything on the pretend tablet is made up. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class RealTest {
    /** One thing on a pretend screen. */
    static final class It { String label = "", about = "", hint = ""; int l, t, r, b; boolean type, focus; Runnable tap, hold; String typed = ""; int colour = 0xFF202830; }

    static class World extends Hands {
        String pkg = "launcher", page = "home"; final List<String> did = new ArrayList<>(); List<It> now = new ArrayList<>(); final Map<String, String> typed = new LinkedHashMap<>(); final Set<String> picked = new LinkedHashSet<>(), gone = new HashSet<>(); String chat = ""; int offset; boolean dark, full;
        AccessibilityNodeInfo scroll; String was = ""; AccessibilityNodeInfo root; Rect list = new Rect();

        It add(String label, String about, int l, int t, int r, int b, Runnable tap) { It i = new It(); i.label = label; i.about = about; i.l = l; i.t = t; i.r = r; i.b = b; i.tap = tap; now.add(i); return i; }
        It box(String key, String hint, int l, int t, int r, int b) { It i = add("", "", l, t, r, b, () -> did.add("focus " + key)); i.type = true; i.hint = hint; i.typed = typed.getOrDefault(key, ""); i.about = key; return i; }
        void go(String p, String g) { pkg = p; page = g; offset = 0; picked.clear(); build(); }
        void did(String s) { did.add(s); }

        void build() {
            now = new ArrayList<>(); list = new Rect(0, 200, 2560, 1500);
            switch (pkg) {
                case "com.whatsapp": whatsapp(); break;
                case "com.google.android.youtube": youtube(); break;
                case "com.sec.android.app.myfiles": files(); break;
                case "com.android.settings": settings(); break;
                case "com.android.chrome": chrome(); break;
                case "com.samsung.android.app.notes": notes(); break;
                default: add("Monday, 28 December", "", 100, 100, 900, 200, null); for (int i = 0; i < 4; i++) { String[] a = {"Phone", "Messages", "Camera", "Gallery"}; int k = i; add(a[i], "", 300 + i * 500, 1300, 600 + i * 500, 1450, () -> did("open " + a[k])); }
            }
            root = AccessibilityNodeInfo.obtain(); root.setBoundsInScreen(new Rect(0, 0, 2560, 1600)); root.setVisibleToUser(true); root.setPackageName(pkg);
            boolean samePage = scroll != null && (pkg + page + chat).equals(was); was = pkg + page + chat; if (samePage) for (int k = 0; k < scroll.getChildCount(); k++) { AccessibilityNodeInfo o = scroll.getChild(k); o.setVisibleToUser(false); o.setBoundsInScreen(new Rect()); } else scroll = AccessibilityNodeInfo.obtain(); scroll.setBoundsInScreen(list); scroll.setVisibleToUser(true); scroll.setScrollable(true); scroll.setPackageName(pkg); shadowOf(root).addChild(scroll);
            shadowOf(scroll).setOnPerformActionListener((a, x) -> { if (a == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) { if (offset > 3) return false; offset++; did("scroll down"); build(); return true; } if (a == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) { if (offset == 0) return false; offset--; did("scroll up"); build(); return true; } return false; });
            for (It i : now) {
                AccessibilityNodeInfo n = AccessibilityNodeInfo.obtain(); n.setBoundsInScreen(new Rect(i.l, i.t, i.r, i.b)); n.setVisibleToUser(true); n.setEnabled(true); n.setPackageName(pkg); n.setText(i.type ? i.typed : i.label); n.setContentDescription(i.type ? "" : i.about); n.setClickable(i.tap != null); n.setLongClickable(i.hold != null);
                if (i.type) { n.setEditable(true); n.setHintText(i.hint); }
                shadowOf(n).setOnPerformActionListener((a, x) -> {
                    if (a == AccessibilityNodeInfo.ACTION_CLICK && i.tap != null) { i.tap.run(); build(); return true; }
                    if (a == AccessibilityNodeInfo.ACTION_LONG_CLICK && i.hold != null) { i.hold.run(); build(); return true; }
                    if (a == AccessibilityNodeInfo.ACTION_SET_TEXT && i.type) { typed.put(i.about, x.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE).toString()); did("typed " + i.about + ": " + typed.get(i.about)); build(); return true; }
                    if (a == AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId() && i.type) { did("enter " + i.about); if (i.about.equals("yt search")) page = "results"; build(); return true; }
                    return a == AccessibilityNodeInfo.ACTION_FOCUS;
                });
                shadowOf(i.t >= list.top && !i.type ? scroll : root).addChild(n);
            }
        }

        static final String[][] CHATS = {{"Ibu", "Jangan lupa makan ya", "8:10 AM"}, {"Test", "ok", "7:45 AM"}, {"Bagas Football", "Main jam 8?", "Yesterday"}, {"Group 4 Audit", "Dina: I'll do the slides", "Yesterday"}, {"Dr Lim", "Please send the draft by Friday", "Saturday"}, {"Rani", "haha okay", "Friday"}};
        void whatsapp() {
            add("", "Communities", 0, 600, 90, 690, () -> page = "communities"); add("", "Calls", 0, 760, 90, 840, () -> page = "calls"); add("", "Chats", 0, 440, 90, 520, () -> page = "home");
            if (page.equals("communities") || page.equals("calls")) { add(page.equals("calls") ? "Recent calls" : "New community", "", 200, 220, 900, 300, () -> did("tap " + page)); return; }
            It s = box("wa search", "Ask Meta AI or Search", 200, 100, 1000, 180); String q = typed.getOrDefault("wa search", "").toLowerCase(Locale.ROOT); int y = 220;
            for (String[] c : CHATS) { if (!c[0].toLowerCase(Locale.ROOT).contains(q)) continue; add(c[0], "", 180, y, 1010, y + 60, () -> { chat = c[0]; page = "chat"; }); add(c[1], "", 180, y + 60, 1010, y + 110, null); y += 150; }
            add("", "New chat", 850, 20, 930, 90, () -> did("new chat")); add("", "More options", 940, 20, 1010, 90, () -> did("menu"));
            if (chat.isEmpty()) { add("Select a chat to start messaging", "", 1300, 700, 2300, 800, null); return; }
            add(chat, "", 1150, 30, 1700, 90, () -> did("contact info")); add("", "Video call", 2200, 30, 2280, 90, () -> did("VIDEO CALL " + chat)); add("", "Voice call", 2320, 30, 2400, 90, () -> did("VOICE CALL " + chat));
            for (String[] c : CHATS) if (c[0].equals(chat)) { It m = add(c[1], "", 1080, 600, 1700, 670, null); m.hold = () -> picked.add(c[1]); }
            box("message", "Message", 1060, 1480, 2300, 1560); boolean has = !typed.getOrDefault("message", "").isEmpty();
            add("", has ? "Send" : "Voice message, button", 2420, 1480, 2510, 1560, () -> { if (typed.getOrDefault("message", "").isEmpty()) did("VOICE NOTE"); else { did("SENT to " + chat + ": " + typed.remove("message")); } });
        }
        void youtube() {
            add("", "Search", 2400, 20, 2480, 90, () -> page = "search"); add("", "Notifications", 2250, 20, 2330, 90, () -> did("yt notifications"));
            add("Home", "", 700, 1510, 850, 1590, () -> { if (page.equals("home") && offset == 0) did("REFRESH"); page = "home"; offset = 0; }); add("Shorts", "", 950, 1510, 1100, 1590, () -> page = "shorts"); add("Subscriptions", "", 1400, 1510, 1650, 1590, () -> page = "subs"); add("You", "", 1750, 1510, 1850, 1590, () -> page = "you");
            if (page.equals("search")) { box("yt search", "Search YouTube", 200, 20, 2200, 90); return; }
            if (page.startsWith("watch")) { add("", "Pause video", 700, 500, 900, 650, () -> did("PAUSE")); add("", "Enter fullscreen", 1300, 900, 1380, 970, () -> { full = true; did("FULLSCREEN"); }); add(page.substring(6), "", 40, 1000, 1400, 1060, null); add("", "like this video along with 12,000 other people", 40, 1100, 240, 1170, () -> did("LIKE")); add("", "Dislike this video", 260, 1100, 400, 1170, () -> did("DISLIKE")); add("Subscribe", "", 1100, 1100, 1380, 1170, () -> did("SUBSCRIBE")); add("Comments 482", "", 40, 1250, 1400, 1320, () -> did("COMMENTS")); add("SQL Joins in 10 minutes", "", 1500, 300, 2500, 380, () -> page = "watch SQL Joins in 10 minutes"); return; }
            for (int i = 0; i < 3; i++) { String[] c = {"All", "Gaming", "Music"}; int k = i; add(c[i], "", 100 + i * 200, 120, 280 + i * 200, 180, () -> did("filter " + c[k])); }
            String[][] v = {{"I Became the Best Hitman in GTA 6", "Wanted", "37 minutes"}, {"CORE $50,000 Christmas Gift Opening", "Core", "1 hour"}, {"SQL Joins explained with cats", "DataPaws", "12 minutes"}, {"Fall Asleep on a Deserted Island", "Sleepy", "3 hours"}, {"Database Normalization in 5 minutes", "DataPaws", "5 minutes"}, {"Funny Penalty Fails", "Goal", "8 minutes"}, {"How to write a CV", "Careers", "9 minutes"}, {"Malaysia street food", "Eats", "20 minutes"}, {"Lofi beats", "Chill", "Live"}, {"Learn Java", "Code", "2 hours"}, {"Rain sounds", "Sleepy", "10 hours"}};
            if (page.equals("results")) { String q = typed.getOrDefault("yt search", "").toLowerCase(Locale.ROOT); v = Arrays.stream(v).filter(x -> { for (String z : q.split(" ")) if (z.length() > 2 && x[0].toLowerCase(Locale.ROOT).contains(z)) return true; return false; }).toArray(String[][]::new); box("yt search", "Search YouTube", 200, 20, 2200, 90); }
            for (int i = 0; i < 6 && i + offset < v.length; i++) { String[] x = v[i + offset]; int l = 20 + (i % 3) * 850, t = 220 + (i / 3) * 640; add("", x[0] + " - " + x[2] + " - " + x[1] + " - play video", l, t, l + 800, t + 460, () -> { did("WATCH " + x[0]); page = "watch " + x[0]; }).colour = 0xFF000000 | (x[0].hashCode() & 0x7F7F7F); add("", "More options for " + x[0], l + 740, t + 480, l + 800, t + 540, () -> did("menu " + x[0])); }
        }
        static final String[] FILES = {"jarvis-test.apk", "jarvis-lite.apk", "Database ERD final.pdf", "holiday photo.jpg", "lecture 5 slides.pptx", "CV 2026.docx"};
        void files() {
            add("", "Search", 2400, 20, 2480, 90, () -> did("files search")); add("", "More options", 2490, 20, 2550, 90, () -> page = "menu");
            if (page.equals("menu")) { add("Create folder", "", 2000, 100, 2550, 180, () -> page = "newfolder"); add("Sort by", "", 2000, 190, 2550, 270, () -> did("sort")); }
            if (page.equals("newfolder")) { box("folder name", "Folder name", 800, 600, 1800, 700); add("Cancel", "", 900, 760, 1200, 840, () -> page = "home"); add("Create", "", 1400, 760, 1700, 840, () -> { did("FOLDER " + typed.getOrDefault("folder name", "")); page = "home"; }); return; }
            if (page.equals("rename")) { box("new name", "Name", 800, 600, 1800, 700); add("Cancel", "", 900, 760, 1200, 840, () -> page = "home"); add("Rename", "", 1400, 760, 1700, 840, () -> { did("RENAMED " + picked + " " + typed.getOrDefault("new name", "")); page = "home"; }); return; }
            if (page.equals("sure")) { add("Move " + picked.size() + " item to the Trash?", "", 800, 600, 1800, 700, null); add("Cancel", "", 900, 760, 1200, 840, () -> page = "home"); add("Move to Trash", "", 1400, 760, 1700, 840, () -> { did("DELETED " + picked); gone.addAll(picked); picked.clear(); page = "home"; }); return; }
            add("Downloads", "", 700, 100, 1100, 180, null); int y = 220;
            for (String f : FILES) if (!gone.contains(f)) { It i = add(f + (picked.contains(f) ? " (selected)" : ""), "", 700, y, 2500, y + 120, () -> { if (picked.isEmpty()) did("OPENED " + f); else if (!picked.remove(f)) picked.add(f); }); i.hold = () -> picked.add(f); y += 150; }
            if (!picked.isEmpty()) { String[] a = {"Move", "Copy", "Share", "Delete", "More"}; for (int i = 0; i < 5; i++) { int k = i; add(a[i], "", 900 + i * 300, 1510, 1100 + i * 300, 1590, () -> { if (k == 3) page = "sure"; else if (k == 4) page = "more"; else did(a[k].toUpperCase() + " " + picked); }); } if (page.equals("more")) add("Rename", "", 2100, 1400, 2500, 1490, () -> page = "rename"); }
        }
        void settings() {
            String[] a = {"Connections", "Sounds and vibration", "Notifications", "Display", "Battery", "Apps", "About tablet"}; for (int i = 0; i < a.length; i++) { int k = i; add(a[i], "", 20, 120 + i * 130, 900, 230 + i * 130, () -> page = a[k]); }
            if (page.equals("Display")) { add("Light" + (dark ? "" : " (chosen)"), "", 1100, 200, 1500, 400, () -> { dark = false; did("LIGHT"); }); add("Dark" + (dark ? " (chosen)" : ""), "", 1700, 200, 2100, 400, () -> { dark = true; did("DARK"); }); add("Brightness", "", 1100, 500, 2400, 600, null); add("Screen timeout", "", 1100, 700, 2400, 800, () -> did("timeout")); }
            if (page.equals("Connections")) { add("Wi-Fi", "", 1100, 200, 2400, 300, () -> did("WIFI")); add("Bluetooth", "", 1100, 330, 2400, 430, () -> did("BLUETOOTH")); }
            if (page.equals("Battery")) add("62% available", "", 1100, 200, 2400, 300, null);
        }
        void chrome() { box("address bar", "Search or type web address", 300, 20, 2000, 100); add("", "Refresh page", 200, 20, 280, 100, () -> did("REFRESH")); add("", "New tab", 2100, 20, 2180, 100, () -> did("NEW TAB")); add("Third normal form", "", 200, 220, 1500, 300, null); add("A table is in third normal form when it is in second normal form and no column depends on another column that is not a key.", "", 200, 320, 2300, 460, null); add("Next lesson", "", 200, 900, 600, 980, () -> did("NEXT LESSON")); }
        void notes() { if (page.equals("note")) { box("note", "Write here", 200, 200, 2300, 1400); add("Save", "", 2300, 20, 2500, 100, () -> did("SAVED " + typed.get("note"))); } else { add("Shopping", "", 200, 220, 900, 400, () -> page = "note"); add("", "New note", 2300, 1400, 2450, 1550, () -> page = "note"); } }

        @Override AccessibilityNodeInfo root() { return root; }
        It at(int x, int y) { It best = null; for (It i : now) if (x >= i.l && x <= i.r && y >= i.t && y <= i.b && i.tap != null) best = i; return best; }
        @Override boolean poke(Point p, boolean hold) { It i = at(p.x, p.y); if (i != null) { if (hold && i.hold != null) i.hold.run(); else i.tap.run(); build(); } else did("poked nothing"); return true; }
        @Override public boolean drag(Path p) { PathMeasure m = new PathMeasure(p, false); float[] a = new float[2], b = new float[2]; m.getPosTan(0, a, null); m.getPosTan(m.getLength(), b, null); if (b[1] - a[1] > 250) { if (offset == 0) did("REFRESH"); else { offset--; did("scroll up"); } } else if (a[1] - b[1] > 150 && offset < 4) { offset++; did("scroll down"); } else did("swipe sideways"); build(); return true; }
        @Override void see(java.util.function.Consumer<String> d) {
            Bitmap b = Bitmap.createBitmap(1280, 800, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); c.drawColor(0xFF0B0F13); Paint f = new Paint(), t = new Paint(Paint.ANTI_ALIAS_FLAG); t.setColor(Color.WHITE); t.setTextSize(20);
            for (It i : now) { f.setColor(i.colour); c.drawRect(i.l / 2f, i.t / 2f, i.r / 2f, i.b / 2f, f); String s = i.type ? i.typed.isEmpty() ? i.hint : i.typed : i.label.isEmpty() ? i.about : i.label; c.drawText(s, 0, Math.min(s.length(), 90), i.l / 2f + 6, (i.t + i.b) / 4f + 6, t); }
            try { java.lang.reflect.Field g = Hands.class.getDeclaredField("pictured"); g.setAccessible(true); g.set(this, new Rect(0, 0, 2560, 1600)); } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            d.accept(jpeg(b));
        }
    }

    public static class People extends ContentProvider {
        @Override public boolean onCreate() { return true; }
        @Override public Cursor query(Uri u, String[] cols, String w, String[] a, String o) { MatrixCursor c = new MatrixCursor(cols); String[] n = {"Test", "Ibu", "Dr Lim", "Rani"}; boolean voice = a != null && a.length > 0 && a[0].contains("whatsapp"), phone = a == null; if (voice || phone) for (int i = 0; i < n.length; i++) c.addRow(new Object[]{(long) i + 1, n[i], voice ? (Object) (long) (11 + i) : "+60123456" + (100 + i)}); return c; }
        @Override public String getType(Uri u) { return null; }
        @Override public Uri insert(Uri u, ContentValues v) { return null; }
        @Override public int delete(Uri u, String s, String[] a) { return 0; }
        @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
    }

    private final Application app = RuntimeEnvironment.getApplication();
    private World w;
    private static final Map<String, String> APPS = new LinkedHashMap<>();
    static { String[] a = {"WhatsApp", "com.whatsapp", "YouTube", "com.google.android.youtube", "My Files", "com.sec.android.app.myfiles", "Settings", "com.android.settings", "Chrome", "com.android.chrome", "Samsung Notes", "com.samsung.android.app.notes", "Spotify", "com.spotify.music", "Calculator", "calc", "Camera", "cam", "Gallery", "gal", "Clock", "clock"}; for (int i = 0; i < a.length; i += 2) APPS.put(a[i], a[i + 1]); }

    /** Moves the pretend tablet along: launched apps really open. */
    private void apps() {
        for (Intent i; (i = shadowOf(app).getNextStartedActivity()) != null; ) {
            String d = i.getDataString() == null ? "" : i.getDataString(), p = i.getComponent() != null ? i.getComponent().getPackageName() : String.valueOf(i.getPackage());
            if (d.startsWith("https://wa.me/")) { String n = d.substring(14).split("\\?")[0]; w.chat = new String[]{"Test", "Ibu", "Dr Lim", "Rani"}[Integer.parseInt(n.substring(n.length() - 1))]; w.typed.put("message", String.valueOf(Uri.parse(d).getQueryParameter("text")).replaceAll("^null$", "")); w.did("opened chat " + w.chat + " with: " + w.typed.get("message")); w.go("com.whatsapp", "chat"); }
            else if (Intent.ACTION_MAIN.equals(i.getAction())) { w.did("app " + p); w.go(p, "home"); }
            else { w.did("intent " + i.getAction().replaceAll(".*\\.", "") + " " + p + " " + Uri.decode(d) + " " + (i.getExtras() == null ? "" : i.getExtras())); if (i.getAction().contains("DISPLAY_SETTINGS")) w.go("com.android.settings", "Display"); else if (i.getAction().contains("SETTINGS")) w.go("com.android.settings", "home"); else if (d.contains("youtube.com")) { if (Uri.parse(d).getQueryParameter("search_query") != null) w.typed.put("yt search", Uri.parse(d).getQueryParameter("search_query")); w.go("com.google.android.youtube", "results"); } }
        }
    }

    private String run(String said, String pkg, String page, String chat) throws Exception {
        Log.clear(); w = Robolectric.buildService(World.class).get(); w.chat = chat; w.go(pkg, page); Hands.on = w;
        ServiceController<JarvisService> c = Robolectric.buildService(JarvisService.class, new Intent(app, JarvisService.class).setAction(JarvisService.TALK)).create().startCommand(0, 1);
        long t = 0; int quiet = 0;
        try {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300)); shadowOf(app).clearNextStartedActivities(); Log.clear();
            t = System.currentTimeMillis(); c.get().heard(said); long end = t;
            while (System.currentTimeMillis() - t < 60000 && quiet < 25) {
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20)); Thread.sleep(20); apps();
                for (Integer g : shadowOf(w).getGlobalActionsPerformed()) w.did("global " + g); shadowOf(w).getGlobalActionsPerformed().clear();
                if (c.get().asking()) { w.did("ASKED"); c.get().answer(true); }
                if (c.get().working()) { quiet = 0; end = System.currentTimeMillis(); } else quiet++;
            }
            String log = Log.all(); StringBuilder says = new StringBuilder(); for (String l : log.split("\n")) if (l.contains("Jarvis: ") && !l.contains("speech service")) if (!l.trim().endsWith("Jarvis:")) says.append(l.substring(l.indexOf("Jarvis: ") + 8)).append(" | ");
            return String.format(Locale.US, "%.1f", (end - t) / 1000.0) + "s\u0001" + w.did + " @" + w.pkg.replaceAll(".*\\.", "") + "/" + w.page + "/" + w.chat + "\u0001" + says;
        } finally { c.destroy(); Hands.on = null; }
    }

    @Test public void everything() throws Exception {
        String real = System.getenv("REAL"); org.junit.Assume.assumeTrue(real != null);
        shadowOf(app).grantPermissions(android.Manifest.permission.RECORD_AUDIO, android.Manifest.permission.READ_CONTACTS); ShadowSettings.setCanDrawOverlays(true); Robolectric.setupContentProvider(People.class, "com.android.contacts");
        for (Map.Entry<String, String> a : APPS.entrySet()) { android.content.pm.ResolveInfo y = new android.content.pm.ResolveInfo(); y.activityInfo = new android.content.pm.ActivityInfo(); y.activityInfo.packageName = a.getValue(); y.activityInfo.name = "Main"; y.activityInfo.applicationInfo = new android.content.pm.ApplicationInfo(); y.activityInfo.applicationInfo.packageName = a.getValue(); y.nonLocalizedLabel = a.getKey(); shadowOf(app.getPackageManager()).addResolveInfoForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), y); }
        shadowOf(app.getSystemService(android.os.BatteryManager.class)).setIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY, 62);
        Mind.site = real; Mind.box(app).edit().putString("key", "x").putBoolean("takeover", true).commit();
        String only = System.getenv("ONLY"); int good = 0, all = 0; StringBuilder out = new StringBuilder();
        // said ; where it starts (app/page/chat) ; what must happen ; what must not
        for (String line : new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(System.getenv("CASES")))).split("\n")) {
            if (line.trim().isEmpty() || line.startsWith("#") || only != null && !line.matches("(?i).*(" + only + ").*")) continue;
            String[] x = line.split(" ; ", -1), at = (x[1].trim() + "/home/").split("/", -1); String pkg = APPS.getOrDefault(at[0], "launcher"), page = at.length > 1 && !at[1].isEmpty() ? at[1] : "home", chat = page.equals("chat") ? at[2] : "";
            String r; try { r = run(x[0].trim(), pkg, page, chat); } catch (Throwable e) { r = "0s\u0001CRASH " + e + "\u0001"; }
            boolean ok = java.util.regex.Pattern.compile(x[2].trim()).matcher(r).find() && (x.length < 4 || x[3].trim().isEmpty() || !java.util.regex.Pattern.compile(x[3].trim()).matcher(r).find());
            all++; if (ok) good++; out.append(ok ? "ok   " : "BAD  ").append(x[0].trim()).append("  =>  ").append(r.replace("\u0001", "  ")).append("\n").append(ok ? "" : "       " + Log.all().replace("\n", "\n       ") + "\n");
            java.nio.file.Files.write(java.nio.file.Paths.get(System.getenv("CASES") + ".out"), (out + "== " + good + " of " + all + "\n").getBytes());
        }
    }
}
