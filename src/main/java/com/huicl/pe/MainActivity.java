package com.huicl.pe;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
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

    private static final String VERSION = "1.0.1";
    private WebView web;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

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
