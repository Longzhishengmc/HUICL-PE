package net.kdt.pojavlaunch;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/**
 * Stub class that PojavLauncher's native bridge (libpojavexec_awt.so) looks up by name.
 * It only has the static entry points the native code calls; the real UI lives in
 * com.huicl.pe.MainActivity.
 */
public class MainActivity {
    public static void openLink(String url) {
        com.huicl.pe.MainActivity.openLink(url);
    }

    public static void querySystemClipboard() {
        final Activity a = com.huicl.pe.MainActivity.CURRENT;
        if (a == null) return;
        a.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm == null || !cm.hasPrimaryClip() || cm.getPrimaryClip() == null) return;
                CharSequence t = cm.getPrimaryClip().getItemAt(0).getText();
                if (t == null) return;
                try {
                    Class<?> c = Class.forName("net.kdt.pojavlaunch.AWTInputBridge");
                    c.getMethod("sendData", int.class, String.class)
                            .invoke(null, 2001, t.toString());
                } catch (Throwable ignored) {
                }
            }
        });
    }

    public static void putClipboardData(final String data, final String mimeType) {
        final Activity a = com.huicl.pe.MainActivity.CURRENT;
        if (a == null) return;
        a.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Copy", data));
            }
        });
    }
}
