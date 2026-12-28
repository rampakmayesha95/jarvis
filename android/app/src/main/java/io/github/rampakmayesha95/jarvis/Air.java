package io.github.rampakmayesha95.jarvis;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Hand control. The front camera finds your hand on the tablet itself. No picture is ever saved or sent. */
public class Air extends Service implements LifecycleOwner {
    static volatile Air on; static final String OFF = "jarvis.AIR_OFF";
    private final LifecycleRegistry life = new LifecycleRegistry(this); private final Handler ui = new Handler(Looper.getMainLooper()); private final ExecutorService work = Executors.newSingleThreadExecutor();
    private final Palm palm = new Palm(); private HandLandmarker finder; private ProcessCameraProvider camera; private ImageAnalysis eyes; private View dot; private WindowManager.LayoutParams at; private long seen, frames, spent; private boolean over;

    /** Why it can't start, or nothing. */
    static String unfit(Context c) { return Hands.on == null ? "Turn on Jarvis hands first. That is what does the tapping." : !c.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_FRONT) ? "This tablet has no front camera." : ""; }

    @Override public Lifecycle getLifecycle() { return life; }
    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i != null && OFF.equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        if (on != null) return START_NOT_STICKY;
        try { if (Build.VERSION.SDK_INT >= 30) startForeground(3, note(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA); else startForeground(3, note()); } catch (RuntimeException e) { Log.add("Android did not allow the camera: " + e.getClass().getSimpleName()); stopSelf(); return START_NOT_STICKY; }
        on = this; life.handleLifecycleEvent(Lifecycle.Event.ON_CREATE); life.handleLifecycleEvent(Lifecycle.Event.ON_START); life.handleLifecycleEvent(Lifecycle.Event.ON_RESUME); Log.add("Hand control is on"); work.execute(this::load); return START_NOT_STICKY;
    }
    private Notification note() {
        NotificationManager m = getSystemService(NotificationManager.class); m.createNotificationChannel(new NotificationChannel("air", "Hand control", NotificationManager.IMPORTANCE_LOW));
        PendingIntent off = PendingIntent.getService(this, 4, new Intent(this, Air.class).setAction(OFF), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "air").setSmallIcon(R.drawable.ic_core).setColor(0xFF0B6A94).setContentTitle("Hand control is on").setContentText("Point to move, pinch to tap, wave to scroll").setOngoing(true).setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).addAction(new Notification.Action.Builder(null, "Turn off", off).build()).build();
    }

    static HandLandmarker finder(Context c, com.google.mediapipe.tasks.core.Delegate chip) {
        return HandLandmarker.createFromOptions(c, HandLandmarker.HandLandmarkerOptions.builder().setBaseOptions(BaseOptions.builder().setModelAssetPath("hand_landmarker.task").setDelegate(chip).build()).setRunningMode(RunningMode.VIDEO).setNumHands(1).setMinHandDetectionConfidence(.6f).setMinTrackingConfidence(.6f).setMinHandPresenceConfidence(.6f).build());
    }
    private void load() {
        try { finder = finder(this, com.google.mediapipe.tasks.core.Delegate.CPU); } catch (RuntimeException | UnsatisfiedLinkError e) { Log.add("Hand control: " + e); ui.post(() -> quit("Hand control doesn't work on this tablet.")); return; }
        ui.post(this::open);
    }
    private void open() {
        if (over) return; com.google.common.util.concurrent.ListenableFuture<ProcessCameraProvider> f = ProcessCameraProvider.getInstance(this);
        f.addListener(() -> {
            if (over) return;
            try {
                camera = f.get(); ImageAnalysis.Builder b = new ImageAnalysis.Builder(); android.util.Range<Integer> calm = Eye.calm(camera, CameraSelector.DEFAULT_FRONT_CAMERA, 20); if (calm != null) new androidx.camera.camera2.interop.Camera2Interop.Extender<>(b).setCaptureRequestOption(android.hardware.camera2.CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, calm);
                eyes = b.setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888).setTargetRotation(display().getRotation())
                    .setResolutionSelector(new androidx.camera.core.resolutionselector.ResolutionSelector.Builder().setResolutionStrategy(new androidx.camera.core.resolutionselector.ResolutionStrategy(new android.util.Size(640, 480), androidx.camera.core.resolutionselector.ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build()).build();
                eyes.setAnalyzer(work, this::frame); camera.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, eyes);
            } catch (Exception e) { Log.add("Camera: " + e); quit("The camera didn't open. Another app may be using it."); }
        }, getMainExecutor());
    }
    private Display display() { return getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY); }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); if (eyes != null) eyes.setTargetRotation(display().getRotation()); }

    private void frame(ImageProxy p) {
        try (p) {
            long now = SystemClock.uptimeMillis(); if (over || now <= seen) return; seen = now; long t0 = System.nanoTime();
            Bitmap b = p.toBitmap(); int turn = p.getImageInfo().getRotationDegrees(); HandLandmarkerResult r = finder.detectForVideo(new BitmapImageBuilder(b).build(), ImageProcessingOptions.builder().setRotationDegrees(turn).build(), now);
            spent += System.nanoTime() - t0; if (++frames == 60) Log.add(String.format(java.util.Locale.US, "Finding your hand takes %.0f ms", spent / 1e6 / frames));
            Palm.Now n = read(palm, r, turn % 180 == 0 ? b.getWidth() / (float) b.getHeight() : b.getHeight() / (float) b.getWidth(), now); ui.post(() -> act(n));
        } catch (RuntimeException e) { Log.add("Hand control: " + e.getClass().getSimpleName()); }
    }
    static Palm.Now read(Palm palm, HandLandmarkerResult r, float wide, long now) {
        List<List<NormalizedLandmark>> l = r.landmarks(); if (l.isEmpty()) { palm.lost(); return new Palm.Now(); }
        float[] x = new float[21], y = new float[21]; for (int i = 0; i < 21; i++) { x[i] = 1 - l.get(0).get(i).x(); y[i] = l.get(0).get(i).y(); } return palm.see(x, y, wide, now);
    }

    private void act(Palm.Now n) {
        if (over) return; Hands h = Hands.on; if (h == null) { quit("Jarvis hands is off, so hand control stopped."); return; }
        Point s = new Point(); display().getRealSize(s); Point p = new Point(Math.round(n.x * (s.x - 1)), Math.round(n.y * (s.y - 1))); show(h, n, p);
        if (n.act == Palm.Act.NONE || h.screen() == null) return; // it stays out of banking and password apps here too
        switch (n.act) {
            case TAP: h.poke(p, false); break;
            case HOLD: h.poke(p, true); break;
            case DRAG: { Path w = new Path(); w.moveTo(n.fromX * (s.x - 1), n.fromY * (s.y - 1)); w.lineTo(p.x, p.y); h.drag(w); break; }
            default: h.scroll(n.act == Palm.Act.WAVE_UP ? Hands.Way.DOWN : n.act == Palm.Act.WAVE_DOWN ? Hands.Way.UP : n.act == Palm.Act.WAVE_LEFT ? Hands.Way.RIGHT : Hands.Way.LEFT, "", false, s.y, ok -> { });
        }
    }
    private void show(Hands h, Palm.Now n, Point p) {
        WindowManager w = h.getSystemService(WindowManager.class); int size = Look.dp(this, 34);
        try {
            if (dot == null) { dot = new View(h); at = new WindowManager.LayoutParams(size, size, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT); at.gravity = Gravity.TOP | Gravity.START; w.addView(dot, at); }
            dot.setVisibility(n.here && n.x >= 0 ? View.VISIBLE : View.INVISIBLE); if (!n.here) return;
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setShape(android.graphics.drawable.GradientDrawable.OVAL); g.setColor(n.pinched ? 0xCC8ADCFF : 0x338ADCFF); g.setStroke(Look.dp(this, 3), Look.BLUE); dot.setBackground(g);
            at.x = p.x - size / 2; at.y = p.y - size / 2; w.updateViewLayout(dot, at);
        } catch (RuntimeException e) { dot = null; }
    }

    private void quit(String why) { android.widget.Toast.makeText(this, why, android.widget.Toast.LENGTH_LONG).show(); Log.add(why); stopSelf(); }
    @Override public void onDestroy() {
        over = true; on = null; if (camera != null) camera.unbindAll(); if (life.getCurrentState() != Lifecycle.State.INITIALIZED) life.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY);
        if (dot != null) try { dot.getContext().getSystemService(WindowManager.class).removeView(dot); } catch (RuntimeException ignored) { }
        work.execute(() -> { if (finder != null) finder.close(); }); work.shutdown(); Log.add("Hand control is off. The camera is off."); super.onDestroy();
    }
}
