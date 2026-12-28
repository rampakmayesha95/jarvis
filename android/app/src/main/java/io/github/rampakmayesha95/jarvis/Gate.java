package io.github.rampakmayesha95.jarvis;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;

/** The door for everything outside the app: the quick panel button, the widget, the assistant gesture and "Ask Jarvis" on selected text. Android only lets the microphone start while something of the app is on the screen, so this is there for a moment and then gone. */
public class Gate extends Activity {
    static final String SWITCH = "jarvis.SWITCH", FOCUS = "jarvis.FOCUS", EXPLAIN = "jarvis.EXPLAIN", AIR = "jarvis.AIR";
    static volatile String shown = ""; // the picture of the screen you asked about, handed over inside the app only
    private boolean did;

    @Override protected void onCreate(Bundle b) { super.onCreate(b); did = b != null; }
    @Override protected void onResume() {
        super.onResume(); if (did) return; did = true;
        String a = String.valueOf(getIntent().getAction());
        if (a.equals(FOCUS)) { if (Focus.until(this) > 0) Focus.stop(this); else android.widget.Toast.makeText(this, Focus.start(this, 25), android.widget.Toast.LENGTH_LONG).show(); finish(); return; }
        if (a.equals(AIR)) { String no = Air.on == null ? Air.unfit(this) : ""; if (Air.on != null) stopService(new Intent(this, Air.class)); else if (no.isEmpty() && Mind.box(this).getBoolean("air", false) && checkSelfPermission(android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startForegroundService(new Intent(this, Air.class)); else { if (!no.isEmpty()) android.widget.Toast.makeText(this, no, android.widget.Toast.LENGTH_LONG).show(); startActivity(new Intent(this, MainActivity.class).putExtra("page", "Hand control")); } getWindow().getDecorView().postDelayed(this::finish, 700); return; }
        if (a.equals(SWITCH) && JarvisService.on != null) { stopService(new Intent(this, JarvisService.class)); finish(); return; }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED || !android.provider.Settings.canDrawOverlays(this)) { startActivity(new Intent(this, MainActivity.class)); finish(); return; }
        Intent i = new Intent(this, JarvisService.class); if (!a.equals(SWITCH)) i.setAction(JarvisService.TALK);
        CharSequence t = getIntent().getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT); if (a.equals(Intent.ACTION_PROCESS_TEXT) && t != null) i.putExtra("quote", t.length() > 6000 ? t.subSequence(0, 6000).toString() : t.toString());
        if (a.equals(EXPLAIN)) i.putExtra("say", "Explain what this screen shows, in simple words.").putExtra("shown", shown); shown = "";
        startForegroundService(i);
        getWindow().getDecorView().postDelayed(this::finish, 700);
    }
}
