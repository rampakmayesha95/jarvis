package io.github.rampakmayesha95.jarvis;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/** The blue core. Ten parts that breathe while waiting, chase while thinking and swell with your voice. */
final class CoreView extends View {
    static final int IDLE = 0, LISTEN = 1, THINK = 2, SPEAK = 3;
    /** What Jarvis is doing now, so the wallpaper can show it too. */
    static volatile int now;
    private final Core look = new Core();
    private int mode;
    private float level, shown;

    CoreView(Context c) { super(c); }

    void mode(int m) { mode = now = m; level = 0; invalidate(); }
    void level(float l) { level = Math.max(0, Math.min(1, l)); }

    @Override protected void onDraw(Canvas c) {
        float t = SystemClock.uptimeMillis() / 1000f; shown += (level - shown) * .25f;
        look.draw(c, getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()), t, mode, shown, 1);
        if (isAttachedToWindow() && getVisibility() == VISIBLE && android.animation.ValueAnimator.areAnimatorsEnabled()) postInvalidateDelayed(mode == IDLE ? 60 : 16);
    }

    /** Draws it, for the app and for the wallpaper. */
    static final class Core {
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        Core() { ring.setStyle(Paint.Style.STROKE); ring.setColor(0xFF8ADCFF); dot.setColor(0xFFCFF1FF); }

        void draw(Canvas c, float cx, float cy, float s, float t, int mode, float voice, float bright) {
            float beat = mode == SPEAK ? .5f + .5f * (float) Math.sin(t * 9) : mode == LISTEN ? voice : .5f + .5f * (float) Math.sin(t * 1.6f), r = s * .38f;
            ring.setStrokeWidth(s * (.09f + .03f * (mode == IDLE ? 0 : beat))); box.set(cx - r, cy - r, cx + r, cy + r);
            int lead = (int) (t * 12) % 10;
            for (int i = 0; i < 10; i++) {
                float a = mode == THINK ? (((lead - i) % 10 + 10) % 10 < 4 ? 1 : .25f) : mode == IDLE ? .55f + .3f * beat : .6f + .4f * beat;
                ring.setAlpha((int) (255 * a * bright)); c.drawArc(box, i * 36 + 4 + (mode == LISTEN ? t * 20 % 360 : 0), 28, false, ring);
            }
            dot.setAlpha((int) ((150 + 105 * beat) * bright)); c.drawCircle(cx, cy, s * (.11f + .06f * beat), dot);
        }
        /** One small mark outside the ring for each thing that is due soon. */
        void marks(Canvas c, float cx, float cy, float s, int n, float t, float bright) {
            float r = s * .52f; ring.setStrokeWidth(s * .016f); box.set(cx - r, cy - r, cx + r, cy + r);
            for (int i = 0; i < n; i++) { ring.setAlpha((int) (255 * bright * (.6f + .4f * Math.sin(t * 2.2f + i)))); c.drawArc(box, i * 15 - n * 7.5f - 90 + 2, 11, false, ring); }
        }
    }
}
