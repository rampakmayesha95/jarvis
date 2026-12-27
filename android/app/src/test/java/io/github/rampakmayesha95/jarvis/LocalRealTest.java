package io.github.rampakmayesha95.jarvis;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import static org.junit.Assert.assertTrue;

/** Asks the real model, on this computer. Only runs with LOCAL set to the model file and CASES to a list of "words ; expected". */
@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.Config(sdk = 34)
public class LocalRealTest {
    /** Lets the test tablet use the real brain on this computer, for SERVE seconds. */
    @Test public void serves() throws Exception {
        org.junit.Assume.assumeTrue(System.getenv("SERVE") != null);
        Local.load(System.getenv("LOCAL"), new File(System.getProperty("java.io.tmpdir"), "brain-cache"), Local.rules(RuntimeEnvironment.getApplication()));
        long end = System.currentTimeMillis() + Long.parseLong(System.getenv("SERVE")) * 1000;
        try (java.net.ServerSocket h = new java.net.ServerSocket(8898)) {
            h.setSoTimeout(1000); Files.write(Paths.get(System.getenv("CASES") + ".up"), new byte[]{1});
            while (System.currentTimeMillis() < end) try (java.net.Socket x = h.accept()) {
                x.setSoTimeout(5000); java.io.DataInputStream in = new java.io.DataInputStream(x.getInputStream()); int n = 0; for (String l; (l = in.readLine()) != null && !l.isEmpty(); ) if (l.toLowerCase().startsWith("content-length:")) n = Integer.parseInt(l.substring(15).trim());
                byte[] q = new byte[n], b; in.readFully(q);
                try { Local.Answer a = Local.think(new String(q, "UTF-8")); b = new org.json.JSONObject().put("tool", a.tool).put("words", a.words).put("args", a.args).put("seconds", a.seconds).toString().getBytes("UTF-8"); } catch (Exception e) { b = "{}".getBytes(); }
                x.getOutputStream().write(("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Length: " + b.length + "\r\n\r\n").getBytes()); x.getOutputStream().write(b); x.getOutputStream().flush();
            } catch (java.io.IOException ignored) { } // nobody asked this second, or one call went wrong
        }
        Local.close();
    }

    @Test public void understands() throws Exception {
        org.junit.Assume.assumeTrue(System.getenv("SERVE") == null);
        long t = System.currentTimeMillis();
        Local.load(System.getenv("LOCAL"), new File(System.getProperty("java.io.tmpdir"), "brain-cache"), Local.rules(RuntimeEnvironment.getApplication()));
        System.out.println("LOCAL ready in " + (System.currentTimeMillis() - t) / 1000.0 + " s");
        int ok = 0, all = 0; StringBuilder out = new StringBuilder();
        for (String l : Files.readAllLines(Paths.get(System.getenv("CASES")))) {
            if (!l.contains(" ; ")) continue;
            String[] x = l.split(" ; "); Local.Answer a = Local.think(x[0]); all++;
            String got = a.tool.isEmpty() ? "SAY " + a.words : a.tool + " " + a.args; boolean good = java.util.regex.Pattern.compile(x[1], java.util.regex.Pattern.CASE_INSENSITIVE).matcher(got.replace("\":", "\": ")).find(); if (good) ok++;
            out.append(good ? "ok  " : "BAD ").append(x[0]).append(" => ").append(a.seconds).append("s ").append(got).append('\n');
        }
        Local.close(); out.append("== ").append(ok).append(" of ").append(all).append('\n'); Files.write(Paths.get(System.getenv("CASES") + ".out"), out.toString().getBytes()); assertTrue(all > 0);
    }
}
