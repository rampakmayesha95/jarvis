package io.github.rampakmayesha95.jarvis;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;

/** Point the camera at something and talk about it. A picture only leaves the tablet at the moment you ask something. */
public class Eye extends Activity implements LifecycleOwner {
    /** Takes a photo and hands it over as JPEG text, or as nothing if that failed. Set only while this page is in front. */
    static volatile java.util.function.Consumer<java.util.function.Consumer<String>> sight;
    private final LifecycleRegistry life = new LifecycleRegistry(this);
    private LinearLayout low; private PreviewView view; private Camera camera; private ImageCapture photo; private final java.util.concurrent.ExecutorService dark = java.util.concurrent.Executors.newSingleThreadExecutor(); private TextView light, words; private boolean front, bright;

    @Override public Lifecycle getLifecycle() { return life; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); life.handleLifecycleEvent(Lifecycle.Event.ON_CREATE); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout all = new FrameLayout(this); all.setBackgroundColor(0xFF000000);
        view = new PreviewView(this); view.setImplementationMode(PreviewView.ImplementationMode.PERFORMANCE); view.setScaleType(PreviewView.ScaleType.FIT_CENTER); view.setContentDescription("Camera"); all.addView(view, new FrameLayout.LayoutParams(-1, -1));
        low = new LinearLayout(this); low.setOrientation(LinearLayout.VERTICAL); low.setPadding(dp(16), dp(12), dp(16), dp(16)); low.setBackgroundColor(0xCC080E13);
        words = Look.text(this, 14, Look.SOFT); words.setText(Mind.ready(this) ? "Point it at something and tap Talk. Google gets one picture each time you ask." : "This needs your Gemini key. Add it in Settings."); words.setPadding(0, 0, 0, dp(12)); low.addView(words);
        HorizontalScrollView side = new HorizontalScrollView(this); side.setHorizontalScrollBarEnabled(false); LinearLayout row = new LinearLayout(this); side.addView(row); low.addView(side);
        add(row, "Talk", true, () -> ask(null)); add(row, "What is this?", false, () -> ask("What is this?")); add(row, "Explain it", false, () -> ask("Explain what this shows, simply, like you're teaching me.")); add(row, "Find the mistake", false, () -> ask("Is there a mistake in this? If it is code or a diagram, find it and tell me how to fix it.")); add(row, "Read it out", false, () -> ask("Read the text in this out loud, word for word."));
        light = add(row, "Light", false, this::shine); add(row, "Turn camera", false, () -> { front = !front; open(); });
        all.addView(low, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)); TextView shut = Look.button(this, "Close", false); shut.setOnClickListener(v -> finish()); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, dp(44), Gravity.TOP | Gravity.END); p.topMargin = dp(12); p.rightMargin = dp(16); all.addView(shut, p);
        all.setOnApplyWindowInsetsListener((v, in) -> { if (Build.VERSION.SDK_INT >= 30) { android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); low.setPadding(dp(16) + i.left, dp(12), dp(16) + i.right, dp(16) + i.bottom); p.topMargin = dp(12) + i.top; p.rightMargin = dp(16) + i.right; shut.post(() -> shut.setLayoutParams(p)); } return in; });
        setContentView(all);
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) open(); else requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
    }
    private int dp(float v) { return Look.dp(this, v); }
    private TextView add(LinearLayout to, String s, boolean main, Runnable r) { TextView t = Look.button(this, s, main); t.setOnClickListener(v -> r.run()); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(44)); p.rightMargin = dp(8); to.addView(t, p); return t; }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { super.onRequestPermissionsResult(c, p, r); if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) open(); else words.setText("Jarvis can't see without the camera. You can allow it in Settings, Apps, Jarvis, Permissions."); }
    @Override protected void onStart() { super.onStart(); life.handleLifecycleEvent(Lifecycle.Event.ON_START); }
    @Override protected void onResume() { super.onResume(); life.handleLifecycleEvent(Lifecycle.Event.ON_RESUME); sight = this::picture; aside(); }
    /** Jarvis answers in his own panel, in the same place as these buttons. */
    private void aside() { if (sight == null) return; JarvisService j = JarvisService.on; low.setVisibility(j != null && j.busy() ? View.INVISIBLE : View.VISIBLE); low.postDelayed(this::aside, 400); }
    @Override protected void onPause() { sight = null; life.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE); super.onPause(); }
    @Override protected void onStop() { life.handleLifecycleEvent(Lifecycle.Event.ON_STOP); super.onStop(); }
    @Override protected void onDestroy() { life.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY); dark.shutdown(); super.onDestroy(); }

    /** The slowest speed the camera offers from this many pictures a second. The camera also sends Android's app queue a report for every picture. When a busy tablet can't keep up, that queue fills and Android ends the whole app. */
    static android.util.Range<Integer> calm(ProcessCameraProvider p, CameraSelector which, int least) {
        android.util.Range<Integer> best = null; try { for (android.util.Range<Integer> x : p.getCameraInfo(which).getSupportedFrameRateRanges()) if (x.getUpper() >= least && (best == null || x.getUpper() < best.getUpper() || x.getUpper().equals(best.getUpper()) && x.getLower() < best.getLower())) best = x; } catch (IllegalArgumentException e) { return null; } return best;
    }
    private void open() {
        com.google.common.util.concurrent.ListenableFuture<ProcessCameraProvider> f = ProcessCameraProvider.getInstance(this);
        f.addListener(() -> {
            if (isDestroyed()) return;
            try {
                ProcessCameraProvider p = f.get(); CameraSelector want = front ? CameraSelector.DEFAULT_FRONT_CAMERA : CameraSelector.DEFAULT_BACK_CAMERA; if (!p.hasCamera(want)) want = front ? CameraSelector.DEFAULT_BACK_CAMERA : CameraSelector.DEFAULT_FRONT_CAMERA;
                Preview.Builder b = new Preview.Builder(); android.util.Range<Integer> calm = calm(p, want, 15); if (calm != null) b.setTargetFrameRate(calm); Preview v = b.build(); v.setSurfaceProvider(view.getSurfaceProvider()); p.unbindAll();
                photo = new ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).setResolutionSelector(new androidx.camera.core.resolutionselector.ResolutionSelector.Builder().setResolutionStrategy(new androidx.camera.core.resolutionselector.ResolutionStrategy(new android.util.Size(1600, 1200), androidx.camera.core.resolutionselector.ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build()).build();
                camera = p.bindToLifecycle(this, want, v, photo); bright = false; light.setText("Light"); light.setVisibility(camera.getCameraInfo().hasFlashUnit() ? View.VISIBLE : View.GONE);
            } catch (Exception e) { Log.add("Camera: " + e); words.setText("The camera didn't open. Another app may be using it."); }
        }, getMainExecutor());
    }
    private void shine() { if (camera == null) return; bright = !bright; camera.getCameraControl().enableTorch(bright); light.setText(bright ? "Light off" : "Light"); }
    /** Everything heavy happens away from the main thread, so the page and Jarvis keep moving. */
    private void picture(java.util.function.Consumer<String> to) {
        if (photo == null || dark.isShutdown()) { to.accept(""); return; }
        android.view.Display d = view.getDisplay(); if (d != null) photo.setTargetRotation(d.getRotation());
        try { photo.takePicture(dark, new ImageCapture.OnImageCapturedCallback() {
            @Override public void onCaptureSuccess(ImageProxy p) {
                String s = ""; try (p) { Bitmap b = p.toBitmap(); int turn = p.getImageInfo().getRotationDegrees(); if (turn != 0) { android.graphics.Matrix m = new android.graphics.Matrix(); m.postRotate(turn); b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true); } s = Hands.jpeg(b); } catch (RuntimeException e) { Log.add("Photo: " + e); } to.accept(s);
            }
            @Override public void onError(ImageCaptureException e) { Log.add("Photo: " + e); to.accept(""); }
        }); } catch (RuntimeException e) { Log.add("Photo: " + e); to.accept(""); }
    }

    private void ask(String s) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 2); return; }
        if (!Mind.ready(this)) { words.setText("This needs your Gemini key. Add it in Settings."); return; }
        startForegroundService(new Intent(this, JarvisService.class).setAction(JarvisService.TALK).putExtra("say", s));
    }
}
