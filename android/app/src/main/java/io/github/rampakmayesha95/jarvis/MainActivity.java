package io.github.rampakmayesha95.jarvis;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

/** What the Jarvis icon opens: your hub. It waits behind the hub and goes away when you leave it. The tablet's own pages are in Tools. */
public class MainActivity extends Activity {
   
    private boolean opened, left;

    /** The way to the hub from anywhere. Without a page it brings back the hub as you left it. */
    static Intent to(android.content.Context c, String hash) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return hash.isEmpty() ? i.setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER) : i.setAction(Intent.ACTION_VIEW).setData(Uri.fromParts("hub", hash, null));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); if (b != null && b.getBoolean("opened")) { opened = left = true; return; } // the hub was already open in front of this
        Uri u = getIntent().getData(); String hash = u != null && "hub".equals(u.getScheme()) ? u.getSchemeSpecificPart() : "";
        Hub.show(this, hash, ok -> { opened = true; if (!ok) { startActivity(new Intent(this, Tools.class).putExtra("nohub", true)); finish(); } });
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putBoolean("opened", opened); }
    @Override protected void onStop() { super.onStop(); if (opened) left = true; }
    @Override protected void onStart() { super.onStart(); if (left) finish(); } // you came back from the hub, so you are leaving
}
