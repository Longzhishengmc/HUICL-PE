package com.huicl.pe;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {

    public static final String VERSION = "1.2.0";
    private WebView web;
    private android.widget.FrameLayout statusRoot;
    private android.widget.TextView statusText;
    private volatile boolean mcBusy = false;
    private volatile boolean inGame = false;

    /** 给 PojavLauncher 的 Android 侧桥用：当前 Activity */
    public static volatile Activity CURRENT;

    /** 给 PojavLauncher 的 Android 侧桥用：在系统浏览器里打开链接 */
    public static void openLink(final String url) {
        final Activity a = CURRENT;
        if (a == null || url == null) return;
        a.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    a.startActivity(i);
                } catch (Exception ignored) {
                }
            }
        });
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CURRENT = this;
        try { org.lwjgl.glfw.CallbackBridge.getChoreographer(); } catch (Throwable ignored) { }

        Window w = getWindow();
        w.setStatusBarColor(Color.WHITE);
        w.setNavigationBarColor(Color.WHITE);
        if (Build.VERSION.SDK_INT >= 23) {
            w.getDecorView().setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }

        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setTextZoom(100);

        web.setBackgroundColor(Color.parseColor("#F3F5FB"));
        web.addJavascriptInterface(new Bridge(), "Huicl");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                if (scheme != null && (scheme.startsWith("http") || scheme.startsWith("mailto"))) {
                    openExternal(uri.toString());
                    return true;
                }
                return false;
            }
        });

        web.loadUrl("file:///android_asset/index.html");

        if (getIntent() != null && "jvmtest".equals(getIntent().getStringExtra("huicl_action"))) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    JavaBoot.bootForTest(getApplicationContext());
                }
            }, "huicl-jvmtest").start();
        }
        String autoVer = getIntent() == null ? null : getIntent().getStringExtra("huicl_version");
        if (autoVer != null && !autoVer.isEmpty()) {
            startMcInstall(autoVer, "玩家");
        }
    }

    // ------------------------------------------------------ Java Edition

    private void setMcStatus(final String s) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (statusRoot == null) {
                    statusRoot = new android.widget.FrameLayout(MainActivity.this);
                    statusRoot.setBackgroundColor(Color.rgb(12, 14, 20));
                    statusText = new android.widget.TextView(MainActivity.this);
                    statusText.setTextColor(Color.WHITE);
                    statusText.setTextSize(18);
                    statusText.setPadding(48, 48, 48, 48);
                    statusRoot.addView(statusText);
                    setContentView(statusRoot);
                }
                statusText.setText(s);
            }
        });
    }

    private void startMcInstall(final String versionId, final String playerName) {
        if (mcBusy) return;
        mcBusy = true;
        setMcStatus("准备安装 " + versionId + " …");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Mc.install(MainActivity.this, versionId, new Mc.Progress() {
                        @Override
                        public void onProgress(String msg, int percent) {
                            setMcStatus(msg + "  " + percent + "%");
                        }
                    });
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            enterGame(versionId, playerName);
                        }
                    });
                } catch (Throwable t) {
                    Log.e(Mc.TAG, "install failed", t);
                    setMcStatus("安装失败：" + t.getMessage());
                    mcBusy = false;
                }
            }
        }, "huicl-mc-install").start();
    }

    private void enterGame(final String versionId, final String playerName) {
        inGame = true;
        final android.view.SurfaceView sv = new android.view.SurfaceView(this);
        sv.setKeepScreenOn(true);
        setContentView(sv);
        sv.setOnTouchListener(new android.view.View.OnTouchListener() {
            @Override
            public boolean onTouch(android.view.View v, android.view.MotionEvent e) {
                float x = e.getX(), y = e.getY();
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        org.lwjgl.glfw.CallbackBridge.sendCursorPos(x, y);
                        org.lwjgl.glfw.CallbackBridge.sendMouseButton(0, true);
                        break;
                    case android.view.MotionEvent.ACTION_MOVE:
                        org.lwjgl.glfw.CallbackBridge.sendCursorPos(x, y);
                        break;
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL:
                        org.lwjgl.glfw.CallbackBridge.sendCursorPos(x, y);
                        org.lwjgl.glfw.CallbackBridge.sendMouseButton(0, false);
                        break;
                }
                return true;
            }
        });
        sv.getHolder().addCallback(new android.view.SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(final android.view.SurfaceHolder holder) {
                try {
                    net.kdt.pojavlaunch.utils.JREUtils.setupBridgeWindow(holder.getSurface());
                } catch (Throwable t) {
                    Log.e(Mc.TAG, "setupBridgeWindow", t);
                }
                android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
                org.lwjgl.glfw.CallbackBridge.physicalWidth = dm.widthPixels;
                org.lwjgl.glfw.CallbackBridge.physicalHeight = dm.heightPixels;
                org.lwjgl.glfw.CallbackBridge.windowWidth = dm.widthPixels;
                org.lwjgl.glfw.CallbackBridge.windowHeight = dm.heightPixels;
                try {
                    org.lwjgl.glfw.CallbackBridge.sendUpdateWindowSize(dm.widthPixels, dm.heightPixels);
                } catch (Throwable ignored) {
                }
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            Mc.launch(MainActivity.this, versionId, playerName, new Mc.Progress() {
                                @Override
                                public void onProgress(String msg, int percent) {
                                }
                            });
                        } catch (Throwable t) {
                            Log.e(Mc.TAG, "launch failed", t);
                        }
                        mcBusy = false;
                    }
                }, "huicl-mc-jvm").start();
            }

            @Override
            public void surfaceChanged(android.view.SurfaceHolder holder, int format, int width, int height) {
            }

            @Override
            public void surfaceDestroyed(android.view.SurfaceHolder holder) {
                try {
                    net.kdt.pojavlaunch.utils.JREUtils.releaseBridgeWindow();
                } catch (Throwable ignored) {
                }
            }
        });
    }

    private void openExternal(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            toast("没有任何浏览器可以打开这个链接");
        } catch (Exception e) {
            toast("打开链接失败：" + e.getMessage());
        }
    }

    private void toast(final String msg) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                android.widget.Toast.makeText(MainActivity.this, msg, android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onBackPressed() {
        if (inGame) {
            finish();
            return;
        }
        final String js = "(function(){ if (window.HuiclBack && window.HuiclBack()) return 'handled'; return 'pass'; })()";
        web.evaluateJavascript(js, new android.webkit.ValueCallback<String>() {
            @Override
            public void onReceiveValue(String value) {
                if (value == null || !value.contains("handled")) {
                    finish();
                }
            }
        });
    }

    /** JS bridge: open links, read URLs in the background so the page never needs CORS. */
    class Bridge {

        @JavascriptInterface
        public void openUrl(final String url) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    openExternal(url);
                }
            });
        }

        @JavascriptInterface
        public void toast(final String msg) {
            MainActivity.this.toast(msg);
        }

        @JavascriptInterface
        public String getVersion() {
            return VERSION;
        }

        @JavascriptInterface
        public String mcVersions() {
            try {
                return Mc.versionsJson(MainActivity.this);
            } catch (Throwable t) {
                try {
                    JSONObject o = new JSONObject();
                    o.put("error", String.valueOf(t.getMessage()));
                    return o.toString();
                } catch (Exception e) {
                    return "{\"error\":\"versions\"}";
                }
            }
        }

        @JavascriptInterface
        public void mcLaunch(final String versionId, final String playerName) {
            startMcInstall(versionId, playerName == null || playerName.isEmpty() ? "Player" : playerName);
        }

        @JavascriptInterface
        public void httpGet(final String url, final String callbackId) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    HttpURLConnection conn = null;
                    String body;
                    int status;
                    try {
                        URL u = new URL(url);
                        conn = (HttpURLConnection) u.openConnection();
                        conn.setConnectTimeout(8000);
                        conn.setReadTimeout(12000);
                        conn.setRequestMethod("GET");
                        conn.setRequestProperty("User-Agent", "HUICL-PE/" + VERSION);
                        conn.setRequestProperty("Accept", "application/json, text/plain, */*");
                        conn.setInstanceFollowRedirects(true);
                        status = conn.getResponseCode();
                        InputStream in = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
                        ByteArrayOutputStream bo = new ByteArrayOutputStream();
                        if (in != null) {
                            byte[] buf = new byte[8192];
                            int n;
                            int total = 0;
                            while ((n = in.read(buf)) > 0 && total < 1024 * 1024) {
                                bo.write(buf, 0, n);
                                total += n;
                            }
                            in.close();
                        }
                        body = bo.toString("UTF-8");
                    } catch (Exception e) {
                        status = -1;
                        body = String.valueOf(e.getMessage());
                    } finally {
                        if (conn != null) conn.disconnect();
                    }
                    deliverHttp(callbackId, status, body);
                }
            }, "huicl-http").start();
        }
    }

    private void deliverHttp(final String callbackId, final int status, final String body) {
        // 网络线程不能直接碰 WebView：所有 WebView 方法都必须在主线程调用
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (web == null) return;
                try {
                    String js = "window.__huiclHttp && window.__huiclHttp(" + JSONObject.quote(callbackId) + "," + status + "," + JSONObject.quote(body) + ");";
                    web.evaluateJavascript(js, null);
                } catch (Throwable t) {
                    // WebView 已经销毁时忽略
                }
            }
        });
    }
}
