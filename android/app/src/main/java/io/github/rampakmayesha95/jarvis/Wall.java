package io.github.rampakmayesha95.jarvis;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

/** The living core as your wallpaper. It moves when Jarvis listens, thinks and talks, and gets brighter as deadlines come closer. It only draws while you can see it. */
public class Wall extends WallpaperService {
    /** How many things are due in the next two days, at most eight. */
    static int soon(Context c) {
        long now = System.currentTimeMillis(), end = now + 48 * 3600000L; int n = 0;
        for (Spectrum.Due d : Spectrum.ahead(c)) if (d.at < end) n++; for (Remind.One r : Remind.all(c)) if (r.at > now && r.at < end) n++; return Math.min(8, n);
    }
    static Intent choose(Context c) { return new Intent(android.app.WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(android.app.WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new android.content.ComponentName(c, Wall.class)); }

    /** Draws one moment of it. */
    static void paint(Canvas c, CoreView.Core core, Paint glow, float w, float h, float t, int mode, int soon) {
        float s = Math.min(w, h) * .42f, cx = w / 2, cy = h / 2, bright = mode == CoreView.IDLE ? .5f + .035f * soon : 1; c.drawColor(Look.BACK);
        glow.setShader(new RadialGradient(cx, cy, s * 1.25f, (Math.round(30 + 6 * soon + (mode == CoreView.IDLE ? 0 : 25)) << 24) | 0x1C8CC8, 0x001C8CC8, Shader.TileMode.CLAMP)); c.drawCircle(cx, cy, s * 1.25f, glow);
        core.draw(c, cx, cy, s, t, mode, .5f + .5f * (float) Math.sin(t * 5), bright); core.marks(c, cx, cy, s, soon, t, bright);
    }

    @Override public Engine onCreateEngine() { return new Engine() {
        private final Handler ui = new Handler(Looper.getMainLooper()); private final CoreView.Core core = new CoreView.Core(); private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG); private boolean seen; private int soon; private long counted = -60000;
        private final Runnable frame = this::draw;
        @Override public void onVisibilityChanged(boolean v) { seen = v; ui.removeCallbacks(frame); if (v) draw(); }
        @Override public void onSurfaceChanged(SurfaceHolder h, int f, int w, int e) { super.onSurfaceChanged(h, f, w, e); draw(); }
        @Override public void onSurfaceDestroyed(SurfaceHolder h) { seen = false; ui.removeCallbacks(frame); super.onSurfaceDestroyed(h); }
        @Override public void onDestroy() { ui.removeCallbacks(frame); super.onDestroy(); }
        private void draw() {
            ui.removeCallbacks(frame); long now = SystemClock.elapsedRealtime(); if (now - counted > 60000) { counted = now; soon = soon(Wall.this); }
            int mode = JarvisService.on == null ? CoreView.IDLE : CoreView.now; SurfaceHolder h = getSurfaceHolder(); Canvas c = null;
            try { c = h.lockHardwareCanvas(); if (c != null) paint(c, core, glow, c.getWidth(), c.getHeight(), now / 1000f, mode, soon); } catch (RuntimeException ignored) { } finally { if (c != null) try { h.unlockCanvasAndPost(c); } catch (RuntimeException ignored) { } }
            if (seen && android.animation.ValueAnimator.areAnimatorsEnabled()) ui.postDelayed(frame, mode == CoreView.IDLE ? 80 : 33); // slow while nothing happens, to save the battery
        }
    }; }
}
