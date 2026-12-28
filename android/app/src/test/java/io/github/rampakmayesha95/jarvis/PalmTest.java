package io.github.rampakmayesha95.jarvis;

import static org.junit.Assert.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** Made-up hands, moved the way a real one moves at 20 pictures a second. */
public class PalmTest {
    private final Palm palm = new Palm(); private long t = 1000; private final List<Palm.Act> acts = new ArrayList<>(); private Palm.Now last;

    /** open: how many fingers are straight. gap: thumb to pointing finger, in hand sizes. */
    private void frame(float cx, float cy, int open, float gap) {
        float[] x = new float[21], y = new float[21]; float s = .2f; x[0] = cx; y[0] = cy + s;
        for (int f = 0; f < 4; f++) { int b = 5 + f * 4; float fx = cx + (f - 1) * s * .25f; x[b] = fx; y[b] = cy; boolean up = f < open; for (int k = 1; k < 4; k++) { x[b + k] = fx; y[b + k] = up ? cy - k * s * .3f : cy + (k == 1 ? -.1f : k * .15f) * s; } }
        x[9] = cx; y[9] = cy; x[4] = x[8] - gap * s; y[4] = y[8]; last = palm.see(x, y, 1, t); t += 50; if (last.act != Palm.Act.NONE) acts.add(last.act);
    }
    private void still(int n, float x, float y, int open, float gap) { for (int i = 0; i < n; i++) frame(x, y, open, gap); }

    @Test public void pinchTaps() { still(20, .5f, .5f, 1, .8f); float x = last.x, y = last.y; still(6, .5f, .5f, 1, .1f); assertTrue(last.pinched); still(4, .5f, .5f, 1, .8f); assertEquals(List.of(Palm.Act.TAP), acts); assertEquals("it taps where the ring was", x, last.fromX, .02); assertEquals(y, last.fromY, .02); }
    @Test public void aLongPinchHolds() { still(10, .5f, .5f, 1, .8f); still(30, .5f, .5f, 1, .1f); still(4, .5f, .5f, 1, .8f); assertEquals(List.of(Palm.Act.HOLD), acts); }
    @Test public void pinchAndMoveSlides() { still(10, .4f, .5f, 1, .8f); still(4, .4f, .5f, 1, .1f); for (int i = 0; i < 10; i++) frame(.4f + i * .02f, .5f, 1, .1f); still(4, .58f, .5f, 1, .8f); assertEquals(List.of(Palm.Act.DRAG), acts); }
    @Test public void wavingScrollsOnce() { still(5, .5f, .8f, 4, 1f); for (int i = 0; i < 6; i++) frame(.5f, .8f - i * .07f, 4, 1f); for (int i = 0; i < 6; i++) frame(.5f, .45f + i * .07f, 4, 1f); assertEquals("bringing your hand back is not a second wave", List.of(Palm.Act.WAVE_UP), acts); }
    @Test public void wavingSideways() { still(5, .7f, .5f, 4, 1f); for (int i = 0; i < 6; i++) frame(.7f - i * .07f, .5f, 4, 1f); assertEquals(List.of(Palm.Act.WAVE_LEFT), acts); }
    @Test public void aRestingHandDoesNothing() { java.util.Random r = new java.util.Random(3); for (int i = 0; i < 200; i++) frame(.5f + r.nextFloat() * .01f, .5f + r.nextFloat() * .01f, i < 100 ? 4 : 1, .8f + r.nextFloat() * .1f); assertEquals(List.of(), acts); }
    @Test public void theRingStaysCalmAndFollows() { still(30, .5f, .5f, 1, .8f); float x = last.x; for (int i = 0; i < 20; i++) frame(.5f + (i % 2) * .004f, .5f, 1, .8f); assertEquals("small shakes hardly move it", x, last.x, .01); still(20, .7f, .5f, 1, .8f); assertTrue(last.x > x + .2f); }
    @Test public void aFistIsNotAPinch() { still(10, .5f, .5f, 1, .8f); still(20, .5f, .5f, 0, .1f); still(10, .5f, .5f, 1, .8f); assertEquals(List.of(), acts); }
    @Test public void aLostHandForgets() { still(5, .5f, .5f, 1, .1f); palm.lost(); still(5, .5f, .5f, 1, .8f); assertEquals(List.of(), acts); }
}
