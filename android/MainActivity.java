package com.yuechen.qixiu;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * 玥辰汽修 · 汽车故障检修训练
 * 纯本地 WebView 壳：不联网（Manifest 里没有 INTERNET 权限），
 * 题库与作答数据全部存在本机。导出备份走系统“保存到”对话框。
 */
public class MainActivity extends Activity {

    private static final String APP_HOST = "yuechen.qixiu.local";
    private static final int REQ_PICK = 4711;
    private static final int REQ_SAVE = 4712;

    private WebView web;
    private ValueCallback<Uri[]> filePathCallback;
    private String pendingText;
    private String pendingMime = "application/json";

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 21) {
            w.setStatusBarColor(Color.parseColor("#0d2b45"));
            w.setNavigationBarColor(Color.parseColor("#0d2b45"));
        }

        web = new WebView(this);
        web.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        web.setBackgroundColor(Color.parseColor("#eef3f9"));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setTextZoom(100);
        s.setCacheMode(WebSettings.LOAD_CACHE_ELSE_NETWORK);
        if (Build.VERSION.SDK_INT >= 21) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        }

        web.addJavascriptInterface(new Bridge(), "YueChenApp");
        web.setWebViewClient(new WebViewClient() {
            /** 用 https 虚拟域名从 assets 取文件：
              * 这样网页是安全上下文，localStorage 稳定可靠（file:// 在部分机型上会被禁） */
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                if (u == null || !APP_HOST.equals(u.getHost())) return null;
                String path = u.getPath();
                if (path == null || path.length() == 0 || "/".equals(path)) path = "/index.html";
                String name = path.startsWith("/") ? path.substring(1) : path;
                String mime = "text/html";
                String enc = "utf-8";
                if (name.endsWith(".png")) { mime = "image/png"; enc = null; }
                else if (name.endsWith(".jpg") || name.endsWith(".jpeg")) { mime = "image/jpeg"; enc = null; }
                else if (name.endsWith(".svg")) { mime = "image/svg+xml"; }
                else if (name.endsWith(".json")) { mime = "application/json"; }
                else if (name.endsWith(".webmanifest")) { mime = "application/manifest+json"; }
                else if (name.endsWith(".js")) { mime = "application/javascript"; }
                else if (name.endsWith(".css")) { mime = "text/css"; }
                else if (name.endsWith(".woff2")) { mime = "font/woff2"; enc = null; }
                try {
                    InputStream is = getAssets().open(name);
                    return new WebResourceResponse(mime, enc, is);
                } catch (IOException e) {
                    return null;
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> cb,
                                             FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = cb;
                try {
                    Intent i = params.createIntent();
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    startActivityForResult(i, REQ_PICK);
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    Toast.makeText(MainActivity.this, "这台手机没有文件选择器", Toast.LENGTH_SHORT).show();
                    return false;
                }
            }
        });

        web.loadUrl("https://" + APP_HOST + "/index.html");
    }

    /** 暴露给网页的接口：导出备份/评分表时用系统“保存到”对话框落盘 */
    class Bridge {
        @JavascriptInterface
        public void saveFile(String name, String text, String mime) {
            if (text == null) return;
            pendingText = text;
            pendingMime = (mime == null || mime.length() == 0) ? "application/json" : mime;
            final String fileName = (name == null || name.length() == 0) ? "玥辰汽修_备份.json" : name;
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType(pendingMime);
                    i.putExtra(Intent.EXTRA_TITLE, fileName);
                    try {
                        startActivityForResult(i, REQ_SAVE);
                    } catch (Exception e) {
                        pendingText = null;
                        Toast.makeText(MainActivity.this, "系统不支持保存文件", Toast.LENGTH_LONG).show();
                    }
                }
            });
        }

        @JavascriptInterface
        public void toastMsg(final String msg) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_PICK) {
            Uri[] out = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                out = new Uri[]{data.getData()};
            }
            if (filePathCallback != null) {
                filePathCallback.onReceiveValue(out);
            }
            filePathCallback = null;
            return;
        }

        if (requestCode == REQ_SAVE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null && pendingText != null) {
                try {
                    OutputStream os = getContentResolver().openOutputStream(data.getData());
                    if (os != null) {
                        os.write(pendingText.getBytes(StandardCharsets.UTF_8));
                        os.flush();
                        os.close();
                        Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(this, "保存失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
            pendingText = null;
            return;
        }

        super.onActivityResult(requestCode, resultCode, data);
    }

    /** 返回键：先收起页面上的弹层（题库管理/数据备份），都没有才退出 */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && web != null) {
            web.evaluateJavascript(
                "(function(){var m=document.querySelectorAll('.modal.show');" +
                "if(!m.length)return false;" +
                "for(var i=0;i<m.length;i++)m[i].classList.remove('show');return true;})()",
                new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String value) {
                        if (!"true".equals(value)) {
                            finish();
                        }
                    }
                });
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
