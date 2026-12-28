package io.github.rampakmayesha95.jarvis;

import static org.junit.Assert.*;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/** The parts around Jarvis's voice: Spectrum in the background, screenshot to task, and what is coming up. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 35)
public class WholeTest {
    private final Context c = RuntimeEnvironment.getApplication(); private ServerSocket s; private final Map<String, String> says = new HashMap<>(); private final List<String> asked = new ArrayList<>(); private final String was = Spectrum.site; private static final String KEY = "0123456789abcdef0123456789abcdef";
    private final long now = System.currentTimeMillis() / 1000;

    @Before public void start() throws Exception {
        s = new ServerSocket(0, 20, java.net.InetAddress.getByName("127.0.0.1"));
        Thread t = new Thread(() -> { while (!s.isClosed()) try (Socket x = s.accept()) { serve(x); } catch (java.io.IOException e) { return; } }); t.setDaemon(true); t.start(); Spectrum.site = "http://127.0.0.1:" + s.getLocalPort(); Spectrum.box(c).edit().clear().commit();
        says.put("core_webservice_get_site_info", "{\"userid\":7,\"fullname\":\"Bagas\"}"); says.put("core_enrol_get_users_courses", "[{\"id\":3,\"fullname\":\"Databases &amp; SQL\",\"enddate\":0},{\"id\":4,\"fullname\":\"Old\",\"enddate\":100}]"); says.put("mod_forum_get_forums_by_courses", "[{\"id\":9,\"course\":3,\"type\":\"news\"}]");
        says.put("mod_forum_get_forum_discussions", "{\"discussions\":[]}"); says.put("message_popup_get_popup_notifications", "{\"notifications\":[]}"); events(event(1, "ER diagram", 30));
    }
    private void serve(Socket x) throws java.io.IOException {
        java.io.InputStream in = x.getInputStream(); StringBuilder h = new StringBuilder(); while (h.indexOf("\r\n\r\n") < 0) h.append((char) in.read()); int n = Integer.parseInt(h.toString().toLowerCase().replaceAll("(?s).*content-length: (\\d+).*", "$1")); String q = java.net.URLDecoder.decode(new String(in.readNBytes(n), StandardCharsets.UTF_8), "UTF-8"), f = q.replaceAll(".*wsfunction=([a-z_]+).*", "$1"); asked.add(f);
        byte[] o = (q.contains("wstoken=" + KEY) ? says.getOrDefault(f, "{\"exception\":\"x\",\"errorcode\":\"nope\",\"message\":\"Not here\"}") : "{\"exception\":\"moodle_exception\",\"errorcode\":\"invalidtoken\",\"message\":\"Invalid token\"}").getBytes(StandardCharsets.UTF_8);
        x.getOutputStream().write(("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Length: " + o.length + "\r\n\r\n").getBytes()); x.getOutputStream().write(o); x.getOutputStream().flush();
    }
    @After public void stop() throws Exception { s.close(); Spectrum.site = was; }
    private String event(int id, String name, int hours) { return "{\"id\":" + id + ",\"activityname\":\"" + name + "\",\"timesort\":" + (now + hours * 3600L) + ",\"course\":{\"fullname\":\"Databases &amp; SQL\"},\"url\":\"" + Spectrum.site + "/mod/assign/view.php?id=" + id + "\"}"; }
    private void events(String... e) { says.put("core_calendar_get_action_events_by_timesort", "{\"events\":[" + String.join(",", e) + "]}"); }
    private void join() throws Exception { Spectrum.keep(c, KEY, Spectrum.who(KEY)); }
    private List<String> notes() { List<String> l = new ArrayList<>(); for (Notification n : Shadows.shadowOf(c.getSystemService(NotificationManager.class)).getAllNotifications()) l.add(n.extras.getString("android.title")); return l; }

    @Test public void theLinkFromSpectrumIsChecked() throws Exception {
        String pass = Spectrum.signIn(c).getQueryParameter("passport"), md5 = md5(Spectrum.site + pass); assertEquals(pass, Spectrum.box(c).getString("passport", ""));
        String good = "jarvis://token=" + Base64.getEncoder().encodeToString((md5 + ":::" + KEY + ":::private").getBytes()); assertArrayEquals(new String[]{KEY, "ours"}, Spectrum.read(good, pass));
        assertEquals("a sign-in someone else started is not taken", "", Spectrum.read(good, "another")[1]); assertEquals("", Spectrum.read(good, "")[1]);
        for (String bad : new String[]{null, "", "jarvis://token=", "jarvis://token=%%%", "jarvis://hello", "jarvis://token=" + Base64.getEncoder().encodeToString("a:::b".getBytes())}) assertNull(bad, Spectrum.read(bad, pass));
    }
    private static String md5(String s) throws Exception { StringBuilder b = new StringBuilder(); for (byte x : java.security.MessageDigest.getInstance("MD5").digest(s.getBytes())) b.append(String.format("%02x", x)); return b.toString(); }

    @Test public void theFirstCheckIsQuietAndLaterOnesTellYou() throws Exception {
        join(); assertEquals("", Spectrum.check(c)); assertEquals("nothing is new the first time", List.of(), notes()); assertEquals("ER diagram", Spectrum.ahead(c).get(0).name); assertEquals("Databases & SQL", Spectrum.ahead(c).get(0).course);
        assertEquals("", Spectrum.check(c)); assertEquals(List.of(), notes());
        events(event(1, "ER diagram", 50), event(2, "Quiz <b>2</b>", 80)); says.put("mod_forum_get_forum_discussions", "{\"discussions\":[{\"discussion\":5,\"name\":\"Class moved\",\"message\":\"<p>To room 4<\\/p>\",\"created\":" + (now - 60) + "}]}");
        assertEquals("", Spectrum.check(c)); List<String> n = notes(); assertTrue(n.toString(), n.contains("Date changed: ER diagram") && n.contains("New deadline: Quiz 2") && n.contains("Class moved")); assertEquals(3, n.size()); assertEquals("", Spectrum.check(c)); assertEquals("told once", 3, notes().size());
        String w = Spectrum.words(c); assertTrue(w, w.contains("Quiz 2") && w.contains("To room 4") && !w.contains("<")); assertTrue(Spectrum.spoken(c).startsWith("ER diagram, ")); assertFalse("it never hands in or signs out", asked.toString().contains("submit") || asked.toString().contains("logout"));
    }
    @Test public void warnsADayAndThreeHoursBeforeButOnlyOnce() throws Exception {
        events(event(1, "Far", 30), event(2, "Tomorrow", 20), event(3, "Very soon", 2)); join(); Spectrum.check(c); Spectrum.warn(c); List<String> n = notes(); assertEquals(n.toString(), 2, n.size()); assertTrue(n.toString().contains("Tomorrow") && n.toString().contains("Very soon")); c.getSystemService(NotificationManager.class).cancelAll(); Spectrum.warn(c); assertEquals(List.of(), notes());
        long next = Shadows.shadowOf(c.getSystemService(android.app.AlarmManager.class)).getNextScheduledAlarm().getTriggerAtMs(); assertEquals("the next warning is a day before Far", (now + 6 * 3600) * 1000.0, next, 5000);
    }
    @Test public void aBadAnswerNeverWipesWhatItKnew() throws Exception {
        join(); Spectrum.check(c); for (String bad : new String[]{"<html>Busy</html>", "{\"exception\":\"x\",\"errorcode\":\"servererror\",\"message\":\"Try later\"}", ""}) { says.put("core_calendar_get_action_events_by_timesort", bad); assertFalse(Spectrum.check(c).isEmpty()); assertEquals(1, Spectrum.ahead(c).size()); }
        events(event(1, "ER diagram", 30)); says.remove("mod_forum_get_forums_by_courses"); assertEquals("deadlines still come through without the posts", "", Spectrum.check(c));
    }
    @Test public void anEndedConnectionAsksYouToConnectAgain() throws Exception { join(); Spectrum.check(c); Spectrum.box(c).edit().putString("key", "ffffffffffffffffffffffffffffffff").commit(); assertTrue(Spectrum.check(c).contains("Connect it again")); assertFalse(Spectrum.connected(c)); assertEquals(1, Spectrum.ahead(c).size()); assertEquals(List.of("Connect Spectrum again"), notes()); }
    @Test public void disconnectingForgets() throws Exception { join(); Spectrum.check(c); assertNotNull(c.getSystemService(android.app.job.JobScheduler.class).getPendingJob(41)); Spectrum.disconnect(c); assertFalse(Spectrum.connected(c)); assertEquals(0, Spectrum.due(c).size()); assertNull(c.getSystemService(android.app.job.JobScheduler.class).getPendingJob(41)); assertTrue(Spectrum.words(c).contains("not connected")); }

    @Test public void deadlinesAndRemindersInOneList() throws Exception {
        join(); Spectrum.check(c); Remind.add(c, "Call mum", ZonedDateTime.now().plusHours(2), ""); List<Coming> l = Coming.list(c); assertEquals("Call mum", l.get(0).text); assertEquals("ER diagram", l.get(1).text); assertEquals(2, Wall.soon(c)); assertEquals("1 h", Tools.soon(System.currentTimeMillis() + 119 * 60000)); assertEquals("", Tools.soon(System.currentTimeMillis() + 72 * 3600000L)); Remind.remove(c, Remind.all(c).get(0).id);
    }

    @Test public void aTaskFromAPictureIsNeverGuessed() {
        assertArrayEquals(new String[]{"Submit the form", "2026-12-30", "17:00"}, Task.parse("```json\n{\"title\":\"Submit the form\",\"date\":\"2026-12-30\",\"time\":\"17:00\"}\n```"));
        assertArrayEquals(new String[]{"Read chapter 4", "", ""}, Task.parse("{\"title\":\"Read chapter 4\",\"date\":\"next week\",\"time\":\"25:99\"}")); assertArrayEquals("a time without a day is dropped", new String[]{"Go", "", ""}, Task.parse("{\"title\":\"Go\",\"date\":\"\",\"time\":\"09:00\"}"));
        for (String s : new String[]{null, "", "no", "{\"title\":\"\"}", "{broken", "{\"date\":\"2026-12-30\"}"}) assertNull(s, Task.parse(s));
    }
    @Test public void theHubGetsTheTaskInTheLink() { android.net.Uri u = Hub.page(Hub.task("Read 4/5 & #2", "2026-12-30 17:00")); assertEquals("add/Read%204%2F5%20%26%20%232/2026-12-30%2017%3A00", u.getEncodedFragment()); assertEquals("add/Go", Hub.page(Hub.task("Go", "")).getEncodedFragment()); }

    @Test public void workModeNeedsAnAppAndNeverBlocksIt() {
        assertTrue(Work.start(c).contains("Choose your work app")); android.content.ComponentName n = new android.content.ComponentName("com.code", "com.code.Main"); org.robolectric.shadows.ShadowPackageManager p = Shadows.shadowOf(c.getPackageManager()); p.addActivityIfNotPresent(n); android.content.IntentFilter f = new android.content.IntentFilter(Intent.ACTION_MAIN); f.addCategory(Intent.CATEGORY_LAUNCHER); try { p.addIntentFilterForActivity(n, f); } catch (Exception e) { throw new RuntimeException(e); }
        Mind.box(c).edit().putString("workApp", "com.code").putStringSet("distracting", new java.util.HashSet<>(List.of("com.code", "com.games"))).commit(); Work.start(c); assertTrue(Focus.until(c) > 0); assertEquals(java.util.Set.of("com.games"), Focus.blocked(c)); assertEquals("com.code", Shadows.shadowOf((android.app.Application) c).getNextStartedActivity().getComponent().getPackageName()); Focus.stop(c);
    }

    @Test public void theFloatingButtonOnlyShowsWhenItMay() { Mind.box(c).edit().putBoolean("bubble", true).commit(); org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(false); assertFalse(Bubble.wanted(c)); org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true); assertTrue(Bubble.wanted(c)); Bubble.fresh(c); Mind.box(c).edit().putBoolean("bubble", false).commit(); assertFalse(Bubble.wanted(c)); Bubble.fresh(c); }

    /** Every page opens, and Back always ends at home. */
    private Intent last(Activity a) { Intent i = null, n; while ((n = Shadows.shadowOf(a).getNextStartedActivity()) != null) i = n; return i; }
    @Test public void theIconOpensTheHub() {
        org.robolectric.android.controller.ActivityController<MainActivity> a = org.robolectric.Robolectric.buildActivity(MainActivity.class, new Intent(Intent.ACTION_MAIN)).setup(); Intent i = last(a.get());
        assertEquals("https://rampakmayesha95.github.io/jarvis/?app", i.getDataString()); assertEquals("in the app's own window", 0, i.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK); assertFalse(a.get().isFinishing());
        a.pause().stop().restart().start(); assertTrue("Back leaves, it never gets stuck on an empty page", a.get().isFinishing());
        a = org.robolectric.Robolectric.buildActivity(MainActivity.class, MainActivity.to(c, Hub.task("Read 4/5 & #2", "2026-12-30 17:00"))).setup(); assertEquals("https://rampakmayesha95.github.io/jarvis/?app#add/Read%204%2F5%20%26%20%232/2026-12-30%2017%3A00", last(a.get()).getDataString());
    }
    @Test public void theToolsInTheHubOpen() {
        for (String[] x : new String[][]{{"reminders", "Reminders"}, {"focus", "Focus"}, {"camera", "Camera"}, {"home", "Home"}, {"work-mode", "Work mode"}, {"<odd>", "Home"}}) assertEquals(x[1], Gate.page(x[0]));
        Gate g = org.robolectric.Robolectric.buildActivity(Gate.class, new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("jarvis-app://reminders"))).setup().get(); Intent i = last(g); assertEquals("Reminders", i.getStringExtra("page")); assertTrue(i.getComponent().getClassName().endsWith(".Tools")); assertTrue(g.isFinishing());
        Tools r = org.robolectric.Robolectric.buildActivity(Tools.class, i).setup().get(); r.onBackPressed(); assertTrue("one Back from a page you opened in the hub", r.isFinishing()); assertTrue(last(r).getComponent().getClassName().endsWith(".MainActivity"));
        Tools t = org.robolectric.Robolectric.buildActivity(Tools.class, new Intent()).setup().get(); t.onBackPressed(); assertTrue(last(t).getComponent().getClassName().endsWith(".MainActivity")); assertTrue(t.isFinishing());
    }
    @Test public void everyPageOpens() { for (String p : Look.PAGES) { Tools a = org.robolectric.Robolectric.buildActivity(Tools.class, new Intent().putExtra("page", p)).setup().get(); a.onBackPressed(); assertFalse(p, a.isFinishing()); a.onBackPressed(); assertTrue(p, a.isFinishing()); } }
}
