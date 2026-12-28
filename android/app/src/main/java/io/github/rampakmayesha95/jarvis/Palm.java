package io.github.rampakmayesha95.jarvis;

/** Works out what your hand means from the 21 points the camera finds on it. Point to move, pinch to tap, pinch and move to drag, wave an open hand to scroll. */
final class Palm {
    enum Act { NONE, TAP, HOLD, DRAG, WAVE_UP, WAVE_DOWN, WAVE_LEFT, WAVE_RIGHT }
    static final class Now { Act act = Act.NONE; boolean here, pinched; float x, y, fromX, fromY; }

    private static final float SHUT = .28f, OPEN = .42f, EDGE = .18f, FAR = .055f; private static final long LONG = 900, REST = 900, SWING = 420;
    private boolean pinched, moved, held; private float x = -1, y, startX, startY; private long since, waved, still; private int close, apart;
    private final java.util.ArrayDeque<float[]> path = new java.util.ArrayDeque<>();

    void lost() { pinched = moved = held = false; x = -1; path.clear(); close = apart = 0; }

    /** px and py are 0 to 1 across the picture, already the way you see yourself in a mirror. wide is how much wider than tall the picture is. */
    Now see(float[] px, float[] py, float wide, long t) {
        Now n = new Now(); n.here = true;
        float size = Math.max(.02f, far(px, py, 0, 9, wide)), gap = far(px, py, 4, 8, wide) / size; int out = 0; for (int f = 8; f <= 20; f += 4) if (far(px, py, f, 0, wide) > far(px, py, f - 2, 0, wide) * 1.12f) out++;
        boolean flat = out == 4 && gap > .6f, fist = far(px, py, 8, 0, wide) < .95f * far(px, py, 5, 0, wide); // in a fist the thumb is near the finger too. On real hands a fist measures 0.7 to 0.9 and a pinch 1.0 and more
        // an open hand waves, and never moves the pointer
        if (flat && !pinched) {
            path.add(new float[]{px[9], py[9], t}); while (path.size() > 1 && t - path.peek()[2] > SWING) path.poll();
            float dx = (px[9] - path.peek()[0]) * wide / size, dy = (py[9] - path.peek()[1]) / size;
            if (t - waved > REST && Math.max(Math.abs(dx), Math.abs(dy)) > 1.1f && Math.max(Math.abs(dx), Math.abs(dy)) > 1.8f * Math.min(Math.abs(dx), Math.abs(dy))) { n.act = Math.abs(dy) > Math.abs(dx) ? dy < 0 ? Act.WAVE_UP : Act.WAVE_DOWN : dx < 0 ? Act.WAVE_LEFT : Act.WAVE_RIGHT; waved = t; path.clear(); }
            still = t; n.x = x; n.y = y; return n;
        }
        path.clear();
        float ax = spread(px[8]), ay = spread(py[8]), tx = pinched ? startX + ax - fromX : ax, ty = pinched ? startY + ay - fromY : ay; // while pinched, only the movement counts
        if (x < 0) { x = tx; y = ty; }
        float step = (float) Math.hypot(tx - x, ty - y), k = Math.min(.7f, .12f + step * 5); // steady when you hold still, quick when you move
        if (!pinched && (gap < OPEN || fist)) k = 0; // closing your fingers must not move the pointer off its target
        x += (tx - x) * k; y += (ty - y) * k;
        if (!pinched) { close = gap < SHUT && !fist ? close + 1 : 0; if (close >= 2 && t - still > 250) { pinched = true; moved = held = false; startX = x; startY = y; since = t; apart = 0; fromX = ax; fromY = ay; } }
        else {
            if (Math.hypot(ax - fromX, ay - fromY) > FAR) moved = true; apart = gap > OPEN ? apart + 1 : 0;
            if (!moved && !held && t - since > LONG) { held = true; n.act = Act.HOLD; }
            if (apart >= 2) { pinched = false; close = 0; if (moved && !held) { n.act = Act.DRAG; } else if (!held) n.act = Act.TAP; }
        }
        n.pinched = pinched; n.fromX = startX; n.fromY = startY; n.x = n.act == Act.TAP || n.act == Act.HOLD || pinched && !moved ? startX : x; n.y = n.act == Act.TAP || n.act == Act.HOLD || pinched && !moved ? startY : y; return n;
    }
    private float fromX, fromY;

    private static float spread(float v) { return Math.max(0, Math.min(1, (v - EDGE) / (1 - 2 * EDGE))); } // so you don't have to reach the edge of the picture
    private static float far(float[] x, float[] y, int a, int b, float wide) { return (float) Math.hypot((x[a] - x[b]) * wide, y[a] - y[b]); }
}
