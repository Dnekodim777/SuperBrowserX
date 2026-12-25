package com.superbrowserx;

import android.app.Activity;
import android.app.DownloadManager;
import android.database.Cursor;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.ClipData;

import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.webkit.*;
import android.widget.*;
import android.content.Context;
import android.content.res.ColorStateList;
import java.util.ArrayList;
import java.util.Locale;
import android.app.AlertDialog;
import android.text.InputType;

public class MainActivity extends Activity {

    private final int BG = Color.rgb(15, 17, 23);
    private final int PANEL = Color.rgb(27, 30, 39);
    private final int ACCENT = Color.rgb(255, 105, 55);
    private final int WHITE = Color.WHITE;
    private final int MUTED = Color.rgb(160, 166, 180);

    private LinearLayout root, tabStrip;
    private FrameLayout webContainer;
    private GamepadOverlay gamepadOverlay;
    private GameAssetCache gameAssetCache;
    private EditText address;
    private TextView tabCounter, pageStatus;
    private final ArrayList<BrowserTab> tabs = new ArrayList<>();
    private int currentTab = -1;

    private View fullscreenView;
    private WebChromeClient.CustomViewCallback fullscreenCallback;
    private int fullscreenOwnerTab = -1;
    private int savedSystemUiVisibility;
    private final Handler downloadHandler = new Handler(Looper.getMainLooper());
    private boolean desktopMode = false;
    private String defaultUA = null;
    private static final int FILE_CHOOSER_REQUEST = 7101;
    private ValueCallback<Uri[]> fileChooserCallback;
    private WebChromeClient.FileChooserParams activeFileChooserParams;


    private static class BrowserTab {
        WebView web;
        String title = "تب جدید";
        String url = "";
        BrowserTab(WebView web) { this.web = web; }
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private TextView button(String value, Runnable action) {
        TextView b = text(value, 19, WHITE);
        b.setBackground(shape(PANEL, 22));
        b.setPadding(13, 9, 13, 9);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        buildInterface();
        desktopMode = savedData().getBoolean("desktop_mode", false);
        defaultUA = WebSettings.getDefaultUserAgent(this);
        createTab(true);
    }

    private void buildInterface() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        // Brand bar
        LinearLayout brand = horizontal();
        brand.setPadding(14, 9, 14, 9);

        TextView logo = text("S", 25, ACCENT);
        logo.setTypeface(null, Typeface.BOLD);
        brand.addView(logo, new LinearLayout.LayoutParams(42, 42));

        TextView name = text("SuperBrowser X", 19, WHITE);
        name.setTypeface(null, Typeface.BOLD);
        name.setGravity(Gravity.CENTER_VERTICAL);
        brand.addView(name, new LinearLayout.LayoutParams(0, 48, 1));

        brand.addView(button("⋮", this::showMenu));
        root.addView(brand);

        // Address bar
        LinearLayout addressRow = horizontal();
        addressRow.setPadding(8, 5, 8, 9);
        addressRow.setGravity(Gravity.CENTER_VERTICAL);

        address = new EditText(this);
        address.setSingleLine(true);
        address.setTextSize(14);
        address.setTextColor(WHITE);
        address.setHintTextColor(MUTED);
        address.setHint("جستجو یا وارد کردن نشانی");
        address.setPadding(15, 0, 15, 0);
        address.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        address.setIncludeFontPadding(false);
        address.setMinWidth(0);
        address.setBackground(shape(PANEL, 24));
        address.setSelectAllOnFocus(true);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);

        addressRow.addView(address,
            new LinearLayout.LayoutParams(0, 48, 1));

        TextView go = button("برو", () -> navigate(address.getText().toString()));
        go.setTextColor(ACCENT);
        LinearLayout.LayoutParams goParams =
            new LinearLayout.LayoutParams(-2, 48);
        goParams.setMargins(7, 0, 0, 0);
        addressRow.addView(go, goParams);

        address.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_GO ||
                action == EditorInfo.IME_ACTION_DONE) {
                navigate(address.getText().toString());
                return true;
            }
            return false;
        });

        root.addView(addressRow,
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 58));

        // Tabs
        tabStrip = horizontal();
        tabStrip.setPadding(8, 5, 8, 7);
        android.widget.HorizontalScrollView tabScroll =
            new android.widget.HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setFillViewport(false);
        tabScroll.addView(tabStrip,
            new android.widget.HorizontalScrollView.LayoutParams(-2, -2));
        root.addView(tabScroll,
            new LinearLayout.LayoutParams(-1, 48));

        // Page status
        pageStatus = text("آماده", 11, MUTED);
        pageStatus.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        pageStatus.setPadding(14, 3, 14, 3);
        root.addView(pageStatus);

        // Web content
        webContainer = new FrameLayout(this);
        root.addView(webContainer,
            new LinearLayout.LayoutParams(-1, 0, 1));

        // Bottom toolbar
        LinearLayout bottom = horizontal();
        bottom.setGravity(Gravity.CENTER);
        bottom.setPadding(7, 8, 7, 8);
        bottom.setBackgroundColor(PANEL);

        bottom.addView(button("‹", this::goBack),
            new LinearLayout.LayoutParams(0, 45, 1));
        bottom.addView(button("›", this::goForward),
            new LinearLayout.LayoutParams(0, 45, 1));
        bottom.addView(button("⌂", this::goHome),
            new LinearLayout.LayoutParams(0, 45, 1));

        tabCounter = button("1", this::showTabs);
        bottom.addView(tabCounter,
            new LinearLayout.LayoutParams(0, 45, 1));

        bottom.addView(button("+", () -> createTab(true)),
            new LinearLayout.LayoutParams(0, 45, 1));

        root.addView(bottom);
        setContentView(root);
        gamepadOverlay = new GamepadOverlay(this, webContainer);
        gameAssetCache = new GameAssetCache(this);
    }

    private void createTab(boolean showHome) {
        WebView web = new WebView(this);
        configureWebView(web);

        BrowserTab tab = new BrowserTab(web);
        tabs.add(tab);

        web.setDownloadListener((url, userAgent, contentDisposition,
                                 mimeType, contentLength) -> {
            try {
                Uri uri = Uri.parse(url);
                String scheme = uri.getScheme();
                if (scheme == null ||
                    !(scheme.equalsIgnoreCase("http") ||
                      scheme.equalsIgnoreCase("https"))) {
                    Toast.makeText(this, "نشانی دانلود معتبر نیست",
                        Toast.LENGTH_SHORT).show();
                    return;
                }

                DownloadManager manager =
                    (DownloadManager) getSystemService(DOWNLOAD_SERVICE);

                String filename = URLUtil.guessFileName(
                    url, contentDisposition, mimeType);

                filename = filename.replace('/', '_')
                    .replace('\\', '_')
                    .replace(':', '_');

                DownloadManager.Request request =
                    new DownloadManager.Request(uri);

                request.setTitle(filename);
                request.setDescription("SuperBrowser X");
                request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                request.setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS, filename);

                if (mimeType != null && !mimeType.isEmpty()) {
                    request.setMimeType(mimeType);
                }
                if (userAgent != null && !userAgent.isEmpty()) {
                    request.addRequestHeader("User-Agent", userAgent);
                }

                String cookie = CookieManager.getInstance().getCookie(url);
                if (cookie != null && !cookie.isEmpty()) {
                    request.addRequestHeader("Cookie", cookie);
                }

                long id = manager.enqueue(request);
                Toast.makeText(this, "دانلود آغاز شد: " + filename,
                    Toast.LENGTH_LONG).show();

            } catch (Exception e) {
                Toast.makeText(this, "شروع دانلود ناموفق بود: " +
                    e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });

        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url,
                                      android.graphics.Bitmap favicon) {
                tab.url = url;
                if (getCurrentTab() == tab) {
                    address.setText(url);
                    pageStatus.setText("در حال بارگذاری...");
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                tab.url = url;
                tab.title = view.getTitle() == null ? url : view.getTitle();
                saveHistory(tab.title, url);

                if (getCurrentTab() == tab) {
                    address.setText(url);
                    pageStatus.setText("بارگذاری انجام شد");
                }
                refreshTabs();
            }

            @Override
            public void onReceivedError(WebView view,
                WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame() && getCurrentTab() == tab) {
                    pageStatus.setText("خطا در بارگذاری صفحه");
                }
            }

            @Override
            public void onReceivedSslError(WebView view,
                SslErrorHandler handler, android.net.http.SslError error) {
                handler.cancel();
                if (getCurrentTab() == tab) {
                    pageStatus.setText("گواهی امنیتی نامعتبر؛ اتصال لغو شد");
                }
            }

            @Override
            public boolean onRenderProcessGone(WebView view,
                RenderProcessGoneDetail detail) {
                return recoverCrashedTab(tab, view);
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view,
                ValueCallback<Uri[]> callback,
                FileChooserParams params) {
                if (fileChooserCallback != null) {
                    fileChooserCallback.onReceiveValue(null);
                }
                fileChooserCallback = callback;
                activeFileChooserParams = params;
                try {
                    Intent intent = params.createIntent();
                    startActivityForResult(intent, FILE_CHOOSER_REQUEST);
                    return true;
                } catch (Exception e) {
                    fileChooserCallback = null;
                    activeFileChooserParams = null;
                    callback.onReceiveValue(null);
                    Toast.makeText(MainActivity.this,
                        "بازکردن انتخاب‌گر فایل ناموفق بود",
                        Toast.LENGTH_SHORT).show();
                    return true;
                }
            }

            @Override
            public void onShowCustomView(
                View view, CustomViewCallback callback) {

                if (fullscreenView != null) {
                    callback.onCustomViewHidden();
                    return;
                }

                fullscreenView = view;
                if (gamepadOverlay != null) gamepadOverlay.hideForFullscreen();
                fullscreenCallback = callback;
                fullscreenOwnerTab = tabs.indexOf(tab);

                savedSystemUiVisibility =
                    getWindow().getDecorView().getSystemUiVisibility();

                webContainer.setVisibility(View.GONE);
                root.setVisibility(View.GONE);

                getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                );

                getWindow().addContentView(
                    view,
                    new FrameLayout.LayoutParams(
                        -1, -1, Gravity.CENTER));
            }

            @Override
            public void onHideCustomView() {
                exitFullscreen();
            }

            @Override
            public void onProgressChanged(WebView view, int progress) {
                if (getCurrentTab() == tab) {
                    pageStatus.setText("بارگذاری: " + progress + "%");
                }
            }

            @Override
            public boolean onConsoleMessage(ConsoleMessage message) {
                if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                    if (getCurrentTab() == tab) {
                        pageStatus.setText("خطای صفحه وب");
                    }
                }
                return true;
            }
        });

        switchTab(tabs.size() - 1);

        if (showHome) {
            loadHome(tab);
        }
    }

    private static final String DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    private void applyUserAgent(WebView web) {
        if (web == null) return;
        WebSettings s = web.getSettings();
        if (desktopMode) {
            s.setUserAgentString(DESKTOP_UA);
            s.setUseWideViewPort(true);
            s.setLoadWithOverviewMode(true);
            s.setSupportZoom(true);
            s.setBuiltInZoomControls(true);
            s.setDisplayZoomControls(false);
        } else {
            if (defaultUA != null) s.setUserAgentString(defaultUA);
            s.setUseWideViewPort(true);
            s.setLoadWithOverviewMode(true);
            s.setSupportZoom(false);
            s.setBuiltInZoomControls(false);
        }
    }

    private void configureWebView(WebView web) {
        WebSettings settings = web.getSettings();

        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setLoadsImagesAutomatically(true);
        // GAMING_PERF_V1
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(false);

        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        if (android.os.Build.VERSION.SDK_INT >= 26) {
            settings.setSafeBrowsingEnabled(true);
        }

        web.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        web.setHapticFeedbackEnabled(true);
        web.setSoundEffectsEnabled(true);
        web.setBackgroundColor(BG);

        applyUserAgent(web);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);
    }

    private BrowserTab getCurrentTab() {
        if (currentTab < 0 || currentTab >= tabs.size()) return null;
        return tabs.get(currentTab);
    }

    private void switchTab(int index) {
        if (index < 0 || index >= tabs.size()) return;

        if (fullscreenView != null && fullscreenOwnerTab != index) {
            exitFullscreen();
        }

        webContainer.removeAllViews();
        currentTab = index;

        BrowserTab tab = tabs.get(index);
        if (tab.web.getParent() != null) {
            ((android.view.ViewGroup) tab.web.getParent())
                .removeView(tab.web);
        }

        webContainer.addView(tab.web,
            new FrameLayout.LayoutParams(-1, -1));
        if (gamepadOverlay != null) gamepadOverlay.attach(tab.web);

        address.setText(tab.url);
        tabCounter.setText(String.valueOf(tabs.size()));
        refreshTabs();
    }

    private void refreshTabs() {
        if (tabStrip == null) return;

        tabStrip.removeAllViews();

        for (int i = 0; i < tabs.size(); i++) {
            final int index = i;
            BrowserTab tab = tabs.get(i);

            LinearLayout item = horizontal();
            item.setBackground(shape(
                i == currentTab ? PANEL : BG, 18));
            item.setPadding(5, 2, 5, 2);

            TextView title = text(
                (i == currentTab ? "● " : "") +
                (tab.title.length() > 16 ?
                    tab.title.substring(0, 16) + "…" : tab.title),
                12, i == currentTab ? ACCENT : WHITE);
            title.setSingleLine(true);
            title.setPadding(8, 0, 8, 0);
            title.setOnClickListener(v -> switchTab(index));

            item.addView(title,
                new LinearLayout.LayoutParams(112, 36));

            TextView close = text("×", 19, MUTED);
            close.setBackground(shape(BG, 18));
            close.setOnClickListener(v -> closeTab(index));
            item.addView(close,
                new LinearLayout.LayoutParams(32, 32));

            LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-2, 38);
            params.setMargins(3, 0, 3, 0);
            tabStrip.addView(item, params);
        }

        if (tabCounter != null) {
            tabCounter.setText(String.valueOf(tabs.size()));
        }
    }

    private void navigate(String input) {
        String value = input.trim();
        if (value.isEmpty()) return;

        String url;

        if (value.matches("(?i)^https?://.*")) {
            url = value;
        } else if (value.matches("(?i)^[a-z0-9.-]+\\.[a-z]{2,}(/.*)?$")) {
            url = "https://" + value;
        } else {
            try {
                url = "https://www.google.com/search?q=" +
                    java.net.URLEncoder.encode(value, "UTF-8");
            } catch (Exception e) {
                return;
            }
        }

        BrowserTab tab = getCurrentTab();
        if (tab == null) {
            createTab(false);
            tab = getCurrentTab();
        }

        tab.url = url;
        address.setText(url);
        tab.web.loadUrl(url);
    }

    private void loadHome(BrowserTab tab) {
        // SUPERBROWSER_X_V2_HOME
        String html = """
<!doctype html>
<html lang="fa" dir="rtl">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>SuperBrowser X</title>
<style>
*{box-sizing:border-box;margin:0;padding:0}
body{
  min-height:100vh;
  background:radial-gradient(ellipse at top,#1a1f2e 0%,#0f1117 55%,#08090d 100%);
  color:#fff;
  font-family:system-ui,-apple-system,sans-serif;
  display:flex;
  align-items:flex-start;
  justify-content:center;
  padding:32px 16px;
  position:relative;
  overflow-x:hidden;
}
body::before{
  content:'';
  position:fixed;
  top:-50%;left:-50%;
  width:200%;height:200%;
  background:conic-gradient(from 0deg,transparent,rgba(255,105,55,.08),transparent 30%);
  animation:spin 20s linear infinite;
  pointer-events:none;
  z-index:0;
}
@keyframes spin{to{transform:rotate(360deg)}}
.wrap{position:relative;z-index:1;width:100%;max-width:560px}
.logo{
  display:flex;align-items:center;justify-content:center;gap:12px;
  margin-bottom:8px;
}
.logo-icon{
  width:52px;height:52px;
  background:linear-gradient(135deg,#ff6937,#ff9066);
  border-radius:16px;
  display:grid;place-items:center;
  font-size:30px;font-weight:900;color:#fff;
  box-shadow:0 8px 24px rgba(255,105,55,.4),inset 0 1px 0 rgba(255,255,255,.3);
  animation:pulse 3s ease-in-out infinite;
}
@keyframes pulse{0%,100%{transform:scale(1)}50%{transform:scale(1.05)}}
.logo-text{font-size:28px;font-weight:800;letter-spacing:-.5px}
.logo-text .x{color:#ff6937}
.tagline{
  text-align:center;color:#8a93a8;font-size:13px;margin-bottom:28px;
}
.search-box{
  display:flex;
  background:rgba(27,30,39,.85);
  border:1px solid rgba(255,255,255,.08);
  border-radius:20px;
  padding:6px;
  margin-bottom:24px;
  box-shadow:0 4px 20px rgba(0,0,0,.3);
  transition:border-color .2s,box-shadow .2s;
}
.search-box:focus-within{
  border-color:rgba(255,105,55,.5);
  box-shadow:0 4px 30px rgba(255,105,55,.15);
}
.search-box input{
  flex:1;background:transparent;border:none;outline:none;
  color:#fff;font-size:15px;padding:12px 14px;font-family:inherit;
}
.search-box input::placeholder{color:#6b7280}
.search-box button{
  background:linear-gradient(135deg,#ff6937,#ff8a5c);
  border:none;border-radius:14px;
  padding:0 22px;
  color:#fff;font-weight:700;font-size:14px;cursor:pointer;
  font-family:inherit;
  transition:transform .15s;
}
.search-box button:active{transform:scale(.95)}
.section-title{
  color:#8a93a8;font-size:11px;font-weight:700;
  letter-spacing:1.5px;text-transform:uppercase;
  margin:22px 8px 12px;
}
.grid{
  display:grid;
  grid-template-columns:repeat(3,1fr);
  gap:12px;
}
.tile{
  display:flex;flex-direction:column;align-items:center;justify-content:center;
  gap:8px;padding:18px 8px;
  background:rgba(27,30,39,.7);
  border:1px solid rgba(255,255,255,.06);
  border-radius:16px;
  text-decoration:none;color:#fff;
  transition:transform .15s,background .15s,border-color .15s;
  min-height:88px;
}
.tile:active{
  transform:scale(.95);
  background:rgba(255,105,55,.15);
  border-color:rgba(255,105,55,.4);
}
.tile-emoji{font-size:26px;line-height:1}
.tile-label{font-size:12px;font-weight:600;text-align:center}
.feature{
  display:flex;align-items:center;gap:16px;
  background:linear-gradient(135deg,rgba(255,105,55,.12),rgba(255,105,55,.02));
  border:1px solid rgba(255,105,55,.25);
  border-radius:20px;
  padding:18px;
  text-decoration:none;color:#fff;
  transition:transform .15s;
}
.feature:active{transform:scale(.98)}
.feature-icon{
  width:50px;height:50px;
  background:rgba(255,105,55,.2);
  border-radius:14px;
  display:grid;place-items:center;
  font-size:26px;flex-shrink:0;
}
.feature-body{flex:1}
.feature-title{font-size:15px;font-weight:700;margin-bottom:4px}
.feature-desc{font-size:12px;color:#b0b8c8;line-height:1.5}
.footer{
  text-align:center;color:#4a5266;font-size:11px;
  margin-top:32px;padding-top:20px;
  border-top:1px solid rgba(255,255,255,.05);
}
.footer strong{color:#ff6937}
@media(max-width:380px){
  .logo-text{font-size:22px}
  .tile{min-height:78px;padding:14px 6px}
  .tile-emoji{font-size:22px}
}
</style>
</head>
<body>
<div class="wrap">
  <div class="logo">
    <div class="logo-icon">S</div>
    <div class="logo-text">SuperBrowser <span class="x">X</span></div>
  </div>
  <p class="tagline">دنیای وب، بدون محدودیت‌های اضافی</p>

  <div class="search-box">
    <input id="q" type="text" placeholder="جستجو یا وارد کردن نشانی..." autocomplete="off">
    <button onclick="go()">برو</button>
  </div>

  <div class="section-title">دسترسی سریع</div>
  <div class="grid">
    <a class="tile" href="https://www.google.com">
      <span class="tile-emoji">🔍</span>
      <span class="tile-label">Google</span>
    </a>
    <a class="tile" href="https://www.youtube.com">
      <span class="tile-emoji">▶️</span>
      <span class="tile-label">YouTube</span>
    </a>
    <a class="tile" href="https://github.com">
      <span class="tile-emoji">💻</span>
      <span class="tile-label">GitHub</span>
    </a>
    <a class="tile" href="https://twitter.com">
      <span class="tile-emoji">🐦</span>
      <span class="tile-label">Twitter</span>
    </a>
    <a class="tile" href="https://www.instagram.com">
      <span class="tile-emoji">📷</span>
      <span class="tile-label">Instagram</span>
    </a>
    <a class="tile" href="https://web.telegram.org">
      <span class="tile-emoji">✈️</span>
      <span class="tile-label">Telegram</span>
    </a>
  </div>

  <div class="section-title">ابزارها</div>
  <a class="feature" href="https://get.webgl.org/webgl2/">
    <div class="feature-icon">🎮</div>
    <div class="feature-body">
      <div class="feature-title">آزمایش WebGL2</div>
      <div class="feature-desc">بررسی پشتیبانی موتور گرافیکی مرورگر</div>
    </div>
  </a>

  <div class="footer">
    <strong>SuperBrowser X</strong> · نسخه 1.0.0
  </div>
</div>
<script>
function go(){
  var v=document.getElementById('q').value.trim();
  if(!v)return;
  var l=v.toLowerCase(),url;
  if(l.indexOf('http://')===0||l.indexOf('https://')===0){
    url=v;
  }else if(v.indexOf('.')!==-1&&v.indexOf(' ')===-1){
    url='https://'+v;
  }else{
    url='https://www.google.com/search?q='+encodeURIComponent(v);
  }
  location.href=url;
}
document.getElementById('q').addEventListener('keydown',function(e){
  if(e.key==='Enter')go();
});
</script>
</body>
</html>
""";
        tab.url = "";
        tab.web.loadDataWithBaseURL(
            "https://superbrowserx.local/", html,
            "text/html", "UTF-8", null);
        address.setText("");
    }

    private void goHome() {
        BrowserTab tab = getCurrentTab();
        if (tab != null) loadHome(tab);
    }

    private void goBack() {
        BrowserTab tab = getCurrentTab();
        if (tab != null && tab.web.canGoBack()) tab.web.goBack();
    }

    private void goForward() {
        BrowserTab tab = getCurrentTab();
        if (tab != null && tab.web.canGoForward()) tab.web.goForward();
    }

    private void showTabs() {
        if (tabs.isEmpty()) return;

        String[] names = new String[tabs.size()];
        for (int i = 0; i < tabs.size(); i++) {
            names[i] = (i == currentTab ? "● " : "") +
                (tabs.get(i).title);
        }

        new android.app.AlertDialog.Builder(this)
            .setTitle("تب‌های باز")
            .setItems(names, (dialog, which) -> switchTab(which))
            .setNegativeButton("بستن تب فعلی", (dialog, which) ->
                closeCurrentTab())
            .setPositiveButton("تب جدید", (dialog, which) ->
                createTab(true))
            .show();
    }

    private void closeCurrentTab() {
        closeTab(currentTab);
    }

    private void closeTab(int index) {
        if (index < 0 || index >= tabs.size()) return;

        if (fullscreenView != null && fullscreenOwnerTab == index) {
            exitFullscreen();
        }

        if (tabs.size() == 1) {
            switchTab(index);
            goHome();
            return;
        }

        BrowserTab tab = tabs.remove(index);

        if (index < currentTab) {
            currentTab--;
        } else if (index == currentTab) {
            currentTab = Math.min(index, tabs.size() - 1);
        }

        if (tab.web != null) {
            if (tab.web.getParent() instanceof android.view.ViewGroup) {
                ((android.view.ViewGroup) tab.web.getParent())
                    .removeView(tab.web);
            }
            tab.web.stopLoading();
            tab.web.destroy();
        }

        switchTab(currentTab);
    }


    private SharedPreferences savedData() {
        return getSharedPreferences("superbrowser_saved_data", MODE_PRIVATE);
    }

    private void saveHistory(String title, String url) {
        if (url == null || url.isEmpty() ||
            url.startsWith("https://superbrowserx.local/")) return;

        try {
            org.json.JSONArray old = new org.json.JSONArray(
                savedData().getString("history", "[]"));
            org.json.JSONArray next = new org.json.JSONArray();

            org.json.JSONObject entry = new org.json.JSONObject();
            entry.put("title", title == null || title.isEmpty() ? url : title);
            entry.put("url", url);
            next.put(entry);

            for (int i = 0; i < old.length() && next.length() < 100; i++) {
                org.json.JSONObject item = old.optJSONObject(i);
                if (item == null || url.equals(item.optString("url"))) continue;
                next.put(item);
            }

            savedData().edit().putString("history", next.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private void addBookmark() {
        BrowserTab tab = getCurrentTab();
        if (tab == null || tab.url == null || tab.url.isEmpty() ||
            tab.url.startsWith("https://superbrowserx.local/")) {
            Toast.makeText(this, "صفحه فعلی نشانی معتبری ندارد",
                Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            org.json.JSONArray items = new org.json.JSONArray(
                savedData().getString("bookmarks", "[]"));

            for (int i = 0; i < items.length(); i++) {
                org.json.JSONObject item = items.optJSONObject(i);
                if (item != null && tab.url.equals(item.optString("url"))) {
                    Toast.makeText(this, "این صفحه قبلاً نشانک شده است",
                        Toast.LENGTH_SHORT).show();
                    return;
                }
            }

            org.json.JSONObject entry = new org.json.JSONObject();
            entry.put("title", tab.title);
            entry.put("url", tab.url);
            items.put(entry);

            savedData().edit().putString("bookmarks", items.toString()).apply();
            Toast.makeText(this, "نشانک ذخیره شد",
                Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "ذخیره نشانک ناموفق بود",
                Toast.LENGTH_SHORT).show();
        }
    }

    private void showSavedItems(boolean bookmarks) {
        String key = bookmarks ? "bookmarks" : "history";
        String heading = bookmarks ? "نشانک‌ها" : "تاریخچه";

        try {
            org.json.JSONArray items = new org.json.JSONArray(
                savedData().getString(key, "[]"));

            if (items.length() == 0) {
                Toast.makeText(this, heading + " خالی است",
                    Toast.LENGTH_SHORT).show();
                return;
            }

            String[] names = new String[items.length()];
            String[] urls = new String[items.length()];

            for (int i = 0; i < items.length(); i++) {
                org.json.JSONObject item = items.optJSONObject(i);
                if (item == null) {
                    names[i] = "مورد نامعتبر";
                    urls[i] = "";
                } else {
                    names[i] = item.optString("title", "صفحه وب");
                    urls[i] = item.optString("url", "");
                }
            }

            android.app.AlertDialog.Builder builder =
                new android.app.AlertDialog.Builder(this)
                    .setTitle(heading)
                    .setItems(names, (dialog, which) -> {
                        if (!urls[which].isEmpty()) navigate(urls[which]);
                    })
                    .setNegativeButton("بستن", null);

            if (!bookmarks) {
                builder.setNeutralButton("پاک‌کردن تاریخچه",
                    (dialog, which) -> {
                        savedData().edit().remove("history").apply();
                        Toast.makeText(this, "تاریخچه پاک شد",
                            Toast.LENGTH_SHORT).show();
                    });
            }

            builder.show();
        } catch (Exception e) {
            Toast.makeText(this, "خواندن اطلاعات ذخیره‌شده ناموفق بود",
                Toast.LENGTH_SHORT).show();
        }
    }

    private boolean recoverCrashedTab(BrowserTab tab, WebView crashedView) {
        int index = tabs.indexOf(tab);
        if (index < 0) return true;

        String restoreUrl = tab.url;
        boolean wasCurrent = index == currentTab;

        if (fullscreenView != null && fullscreenOwnerTab == index) {
            exitFullscreen();
        }

        if (crashedView.getParent() instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) crashedView.getParent())
                .removeView(crashedView);
        }

        tabs.remove(index);
        tab.web = null;

        try {
            crashedView.stopLoading();
            crashedView.destroy();
        } catch (Exception ignored) {
        }

        if (index < currentTab) {
            currentTab--;
        } else if (index == currentTab) {
            currentTab = Math.min(index, tabs.size() - 1);
        }

        if (tabs.isEmpty()) {
            currentTab = -1;
            createTab(true);
        } else {
            switchTab(currentTab);
            if (wasCurrent) {
                createTab(false);
                BrowserTab replacement = getCurrentTab();
                if (replacement != null) {
                    if (restoreUrl != null && !restoreUrl.isEmpty()) {
                        replacement.url = restoreUrl;
                        replacement.web.loadUrl(restoreUrl);
                    } else {
                        loadHome(replacement);
                    }
                }
            }
        }

        Toast.makeText(this,
            "پردازش صفحه متوقف شد؛ تب بازیابی شد",
            Toast.LENGTH_LONG).show();
        return true;
    }

    private void showMenu() {
        PopupMenu menu = new PopupMenu(this, root.getChildAt(0));

        menu.getMenu().add("تب جدید");
        menu.getMenu().add("بارگذاری دوباره");
        menu.getMenu().add("صفحه شروع");
        menu.getMenu().add("آزمایش WebGL2");
        menu.getMenu().add("بستن تب فعلی");
        menu.getMenu().add("اطلاعات مرورگر");
        menu.getMenu().add("مدیریت دانلودها");
        menu.getMenu().add("افزودن نشانک");
        menu.getMenu().add("نشانک‌ها");
        menu.getMenu().add("تاریخچه");
        menu.getMenu().add("آزمایشگاه GPU");
        menu.getMenu().add("بنچمارک سه‌بعدی");
        menu.getMenu().add("حالت دسکتاپ");
        menu.getMenu().add("گیم‌پد بازی");
        menu.getMenu().add("ذخیره مجموعه بازی از JSON");
        menu.getMenu().add("محل ذخیره مجموعه‌های بازی");

        menu.setOnMenuItemClickListener(item -> {
            String title = item.getTitle().toString();

            switch (title) {
                case "تب جدید":
                    createTab(true);
                    break;
                case "بارگذاری دوباره": {
                    BrowserTab tab = getCurrentTab();
                    if (tab != null) tab.web.reload();
                    break;
                }
                case "صفحه شروع":
                    goHome();
                    break;
                case "آزمایش WebGL2":
                    testWebGL2();
                    break;
                case "بستن تب فعلی":
                    closeCurrentTab();
                    break;
                case "مدیریت دانلودها":
                    showDownloads();
                    break;
                case "افزودن نشانک":
                    addBookmark();
                    break;
                case "نشانک‌ها":
                    showSavedItems(true);
                    break;
                case "تاریخچه":
                    showSavedItems(false);
                    break;
                case "آزمایشگاه GPU":
                    showGpuDiagnostics();
                    break;
                case "بنچمارک سه‌بعدی":
                    runGpuBenchmark();
                    break;
                case "گیم‌پد بازی": {
                    BrowserTab active = getCurrentTab();
                    if (gamepadOverlay != null)
                        gamepadOverlay.setVisible(!gamepadOverlay.isVisible(),
                            active == null ? null : active.web);
                    break;
                }
                case "ذخیره مجموعه بازی از JSON":
                    showGameManifestDialog();
                    break;
                case "محل ذخیره مجموعه‌های بازی":
                    if (gameAssetCache != null)
                        new AlertDialog.Builder(this)
                            .setTitle("حافظه بازی‌ها")
                            .setMessage(gameAssetCache.getRoot().getAbsolutePath()
                                + "\nحداکثر ۲۰ مجموعه مستقل")
                            .setPositiveButton("باشه", null).show();
                    break;
                case "حالت دسکتاپ":
                    desktopMode = !desktopMode;
                    savedData().edit().putBoolean("desktop_mode", desktopMode).apply();
                    for (BrowserTab t : tabs) {
                        if (t != null && t.web != null) {
                            applyUserAgent(t.web);
                            t.web.reload();
                        }
                    }
                    Toast.makeText(this, "حالت دسکتاپ: " + (desktopMode ? "روشن" : "خاموش"), Toast.LENGTH_SHORT).show();
                    break;
                case "اطلاعات مرورگر":
                    new android.app.AlertDialog.Builder(this)
                        .setTitle("SuperBrowser X")
                        .setMessage("نسخه 1.0.0\nموتور: Android WebView\nآزمایش WebGL2 در دسترس است.")
                        .setPositiveButton("باشه", null).show();
                    break;
            }
            return true;
        });

        menu.show();
    }


    private void showGameManifestDialog() {
        EditText input = new EditText(this);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setMinLines(6);
        input.setTextSize(12);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setHint("{\"name\":\"Bodycam\",\"files\":[{\"url\":\"https://host/file.bin\",\"path\":\"file.bin\"}]}");
        new AlertDialog.Builder(this)
            .setTitle("فهرست فایل‌های بازی")
            .setMessage("برای ذخیره کامل، manifest باید همه فایل‌های بازی را داشته باشد. دریافت در پس‌زمینه انجام می‌شود.")
            .setView(input)
            .setNegativeButton("لغو", null)
            .setPositiveButton("شروع", (d, w) -> {
                if (gameAssetCache != null)
                    gameAssetCache.importManifest(input.getText().toString());
            }).show();
    }

    private String formatDownloadSize(long bytes) {
        if (bytes < 0) return "نامشخص";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024)
            return String.format(Locale.getDefault(), "%.1f KB",
                bytes / 1024.0);
        return String.format(Locale.getDefault(), "%.1f MB",
            bytes / (1024.0 * 1024.0));
    }

    private void showDownloads() {
        DownloadManager manager =
            (DownloadManager) getSystemService(DOWNLOAD_SERVICE);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(16, 12, 16, 12);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);

        final android.app.AlertDialog dialog =
            new android.app.AlertDialog.Builder(this)
                .setTitle("مدیریت دانلودها")
                .setView(scroll)
                .setPositiveButton("بستن", null)
                .create();

        final Runnable[] refresh = new Runnable[1];

        refresh[0] = () -> {
            if (!dialog.isShowing()) return;

            list.removeAllViews();
            Cursor cursor = null;
            boolean found = false;

            try {
                cursor = manager.query(new DownloadManager.Query());

                if (cursor != null) {
                    while (cursor.moveToNext()) {
                        found = true;

                        long id = cursor.getLong(cursor.getColumnIndexOrThrow(
                            DownloadManager.COLUMN_ID));
                        String title = cursor.getString(
                            cursor.getColumnIndexOrThrow(
                                DownloadManager.COLUMN_TITLE));
                        int status = cursor.getInt(cursor.getColumnIndexOrThrow(
                            DownloadManager.COLUMN_STATUS));
                        long downloaded = cursor.getLong(
                            cursor.getColumnIndexOrThrow(
                                DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                        long total = cursor.getLong(
                            cursor.getColumnIndexOrThrow(
                                DownloadManager.COLUMN_TOTAL_SIZE_BYTES));

                        String state;
                        if (status == DownloadManager.STATUS_PENDING)
                            state = "در صف دانلود";
                        else if (status == DownloadManager.STATUS_RUNNING)
                            state = "در حال دانلود";
                        else if (status == DownloadManager.STATUS_PAUSED)
                            state = "متوقف موقت";
                        else if (status == DownloadManager.STATUS_SUCCESSFUL)
                            state = "تکمیل شده";
                        else
                            state = "ناموفق یا لغوشده";

                        LinearLayout item = new LinearLayout(this);
                        item.setOrientation(LinearLayout.VERTICAL);
                        item.setPadding(12, 12, 12, 12);
                        item.setBackground(shape(PANEL, 16));

                        TextView name = text(
                            title == null ? "فایل دانلودی" : title,
                            14, WHITE);
                        name.setGravity(Gravity.START);
                        item.addView(name);

                        String sizeText = formatDownloadSize(downloaded)
                            + " از " + formatDownloadSize(total);

                        TextView details = text(
                            state + " | " + sizeText, 12, MUTED);
                        details.setGravity(Gravity.START);
                        item.addView(details);

                        if (status == DownloadManager.STATUS_RUNNING ||
                            status == DownloadManager.STATUS_PENDING ||
                            status == DownloadManager.STATUS_PAUSED) {

                            ProgressBar progress = new ProgressBar(
                                this, null,
                                android.R.attr.progressBarStyleHorizontal);

                            if (total > 0) {
                                progress.setIndeterminate(false);
                                progress.setMax(100);
                                progress.setProgress((int) Math.min(
                                    100, downloaded * 100 / total));
                            } else {
                                progress.setIndeterminate(true);
                            }
                            item.addView(progress);

                            TextView cancel = button("لغو دانلود", () -> {
                                manager.remove(id);
                                Toast.makeText(this, "دانلود لغو شد",
                                    Toast.LENGTH_SHORT).show();
                                downloadHandler.post(refresh[0]);
                            });
                            item.addView(cancel);
                        }

                        if (status == DownloadManager.STATUS_SUCCESSFUL) {
                            TextView open = button("بازکردن فایل", () -> {
                                try {
                                    Uri fileUri =
                                        manager.getUriForDownloadedFile(id);
                                    if (fileUri == null) {
                                        Toast.makeText(this,
                                            "فایل پیدا نشد",
                                            Toast.LENGTH_SHORT).show();
                                        return;
                                    }

                                    String mime = cursorMime(manager, id);
                                    Intent intent = new Intent(
                                        Intent.ACTION_VIEW);
                                    intent.setDataAndType(fileUri,
                                        mime == null ? "*/*" : mime);
                                    intent.addFlags(
                                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                    startActivity(intent);
                                } catch (Exception e) {
                                    Toast.makeText(this,
                                        "برنامه‌ای برای بازکردن فایل پیدا نشد",
                                        Toast.LENGTH_LONG).show();
                                }
                            });
                            item.addView(open);
                        }

                        LinearLayout.LayoutParams params =
                            new LinearLayout.LayoutParams(-1, -2);
                        params.setMargins(0, 0, 0, 10);
                        list.addView(item, params);
                    }
                }
            } catch (Exception e) {
                TextView error = text("خطا در خواندن دانلودها",
                    14, WHITE);
                list.addView(error);
            } finally {
                if (cursor != null) cursor.close();
            }

            if (!found) {
                TextView empty = text("هنوز فایلی دانلود نشده است",
                    14, MUTED);
                list.addView(empty);
            }

            downloadHandler.postDelayed(refresh[0], 900);
        };

        dialog.setOnDismissListener(d ->
            downloadHandler.removeCallbacks(refresh[0]));

        dialog.show();
        refresh[0].run();
    }

    private String cursorMime(DownloadManager manager, long id) {
        Cursor c = null;
        try {
            c = manager.query(new DownloadManager.Query().setFilterById(id));
            if (c != null && c.moveToFirst()) {
                int index = c.getColumnIndex(
                    DownloadManager.COLUMN_MEDIA_TYPE);
                if (index >= 0) return c.getString(index);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return null;
    }

    private void testWebGL2() {
        BrowserTab tab = getCurrentTab();
        if (tab == null) return;

        String js =
            "(function(){var c=document.createElement('canvas');" +
            "var g=c.getContext('webgl2');" +
            "return g ? 'WEBGL2_OK | '+g.getParameter(g.VERSION)+" +
            "' | '+g.getParameter(g.RENDERER) : 'WEBGL2_UNAVAILABLE';})()";

        tab.web.evaluateJavascript(js, result -> {
            new android.app.AlertDialog.Builder(this)
                .setTitle("آزمایش WebGL2")
                .setMessage(result == null ? "آزمایش ناموفق" : result)
                .setPositiveButton("باشه", null).show();
        });
    }


    private void showGpuDiagnostics() {
        BrowserTab tab = getCurrentTab();
        if (tab == null) return;

        String js =
            "(function(){" +
            "var out=[];" +
            "var c=document.createElement('canvas');" +
            "var gl=c.getContext('webgl2');" +
            "var version='ناموجود';" +
            "var renderer='نامشخص';" +
            "var vendor='نامشخص';" +
            "var extensions=[];" +
            "if(gl){" +
            "version=gl.getParameter(gl.VERSION);" +
            "renderer=gl.getParameter(gl.RENDERER);" +
            "vendor=gl.getParameter(gl.VENDOR);" +
            "var dbg=gl.getExtension('WEBGL_debug_renderer_info');" +
            "if(dbg){" +
            "renderer=gl.getParameter(dbg.UNMASKED_RENDERER_WEBGL);" +
            "vendor=gl.getParameter(dbg.UNMASKED_VENDOR_WEBGL);" +
            "}" +
            "extensions=gl.getSupportedExtensions()||[];" +
            "}" +
            "var c1=document.createElement('canvas');" +
            "var gl1=c1.getContext('webgl');" +
            "out.push('WebGL2: '+(gl?'پشتیبانی می‌شود':'در دسترس نیست'));" +
            "out.push('WebGL1: '+(gl1?'پشتیبانی می‌شود':'در دسترس نیست'));" +
            "out.push('نسخه گرافیک: '+version);" +
            "out.push('GPU Renderer: '+renderer);" +
            "out.push('GPU Vendor: '+vendor);" +
            "if(gl){" +
            "out.push('حداکثر اندازه بافت: '+gl.getParameter(gl.MAX_TEXTURE_SIZE));" +
            "out.push('حداکثر Renderbuffer: '+gl.getParameter(gl.MAX_RENDERBUFFER_SIZE));" +
            "out.push('حداکثر Viewport: '+gl.getParameter(gl.MAX_VIEWPORT_DIMS).join(' x '));" +
            "out.push('تعداد افزونه‌های WebGL: '+extensions.length);" +
            "out.push('Float Color Buffer: '+(!!gl.getExtension('EXT_color_buffer_float')?'بله':'خیر'));" +
            "out.push('Timer Query: '+(!!gl.getExtension('EXT_disjoint_timer_query_webgl2')?'بله':'خیر'));" +
            "}" +
            "out.push('WebGPU API: '+(navigator.gpu?'موجود':'در دسترس نیست'));" +
            "out.push('تعداد هسته‌های گزارش‌شده: '+(navigator.hardwareConcurrency||'نامشخص'));" +
            "out.push('حافظه تقریبی مرورگر: '+(navigator.deviceMemory?navigator.deviceMemory+' GB':'نامشخص'));" +
            "out.push('Pixel Ratio: '+(window.devicePixelRatio||1));" +
            "out.push('ابعاد صفحه: '+window.innerWidth+' x '+window.innerHeight);" +
            "out.push('وضعیت صفحه: '+document.visibilityState);" +
            "return out.join('\\n');" +
            "})()";

        tab.web.evaluateJavascript(js, result -> {
            String report = result;
            try {
                Object decoded =
                    new org.json.JSONTokener(result).nextValue();
                if (decoded instanceof String) {
                    report = (String) decoded;
                }
            } catch (Exception ignored) {
            }

            new android.app.AlertDialog.Builder(this)
                .setTitle("آزمایشگاه GPU | SuperBrowser X")
                .setMessage(report == null ? "دریافت اطلاعات ناموفق بود" : report)
                .setPositiveButton("باشه", null)
                .show();
        });
    }


    private void runGpuBenchmark() {
        createTab(false);
        BrowserTab tab = getCurrentTab();
        if (tab == null) return;

        tab.title = "بنچمارک سه‌بعدی";

        String html = """
<!doctype html>
<html>
<head>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<meta charset="utf-8">
<title>SuperBrowser X 3D Benchmark</title>
<style>
*{box-sizing:border-box}
body{margin:0;background:#0b1019;color:#fff;font-family:sans-serif;overflow:hidden}
#stage{position:absolute;inset:0;width:100%;height:100%;display:block}
#panel{position:absolute;top:12px;left:12px;right:12px;padding:14px;background:#171f2dcc;border:1px solid #39465c;border-radius:16px;backdrop-filter:blur(8px)}
h2{margin:0 0 8px;color:#ff7848;font-size:18px}
#status{font-size:14px;color:#dce5f5;line-height:1.8}
#metrics{font-size:13px;color:#9fb2ce;line-height:1.8}
button{margin-top:10px;border:0;border-radius:12px;background:#ff6937;color:white;padding:12px 22px;font-size:15px;font-weight:bold}
#result{white-space:pre-line;font-size:13px;line-height:1.9;margin-top:8px;color:#dce5f5}
#hint{font-size:11px;color:#9aa8bb;margin-top:7px}
</style>
</head>
<body>
<canvas id="stage"></canvas>
<div id="panel">
<h2>آزمایش عملکرد سه‌بعدی</h2>
<div id="status">آماده اجرای آزمون WebGL2</div>
<div id="metrics">مدت: ۶۰ ثانیه | وضوح: متناسب با صفحه</div>
<button id="start">شروع آزمون</button>
<div id="result"></div>
<div id="hint">هنگام آزمون این تب را باز نگه دار و از برنامه خارج نشو.</div>
</div>
<script>
(function(){
const canvas=document.getElementById('stage');
const status=document.getElementById('status');
const metrics=document.getElementById('metrics');
const result=document.getElementById('result');
const startButton=document.getElementById('start');

const gl=canvas.getContext('webgl2',{
  alpha:false,antialias:true,depth:true,
  stencil:false,preserveDrawingBuffer:false,
  powerPreference:'high-performance'
});

if(!gl){
  status.textContent='WebGL2 در این صفحه در دسترس نیست.';
  startButton.disabled=true;
  return;
}

const vs=`#version 300 es
precision highp float;
in vec3 aPosition;
in vec3 aColor;
in vec3 aOffset;
in float aPhase;
uniform float uTime;
out vec3 vColor;
void main(){
  vec3 p=aPosition*0.17;
  float ax=uTime*0.72+aPhase;
  float ay=uTime*0.91+aPhase*1.31;
  float y=p.y*cos(ax)-p.z*sin(ax);
  float z=p.y*sin(ax)+p.z*cos(ax);
  p.y=y;p.z=z;
  float x=p.x*cos(ay)-p.z*sin(ay);
  z=p.x*sin(ay)+p.z*cos(ay);
  p.x=x;p.z=z;
  float depth=4.8+aOffset.z+p.z;
  gl_Position=vec4(
    (p.x+aOffset.x)*1.35,
    (p.y+aOffset.y)*1.35,
    (p.z+aOffset.z)*0.18,
    depth
  );
  vColor=aColor*(0.78+0.22*abs(sin(aPhase+uTime)));
}`;
const fs=`#version 300 es
precision highp float;
in vec3 vColor;
out vec4 fragColor;
void main(){fragColor=vec4(vColor,1.0);}`;

function shader(type,source){
  const sh=gl.createShader(type);
  gl.shaderSource(sh,source);
  gl.compileShader(sh);
  if(!gl.getShaderParameter(sh,gl.COMPILE_STATUS)){
    throw new Error(gl.getShaderInfoLog(sh)||'Shader compile error');
  }
  return sh;
}

let program;
try{
  program=gl.createProgram();
  gl.attachShader(program,shader(gl.VERTEX_SHADER,vs));
  gl.attachShader(program,shader(gl.FRAGMENT_SHADER,fs));
  gl.linkProgram(program);
  if(!gl.getProgramParameter(program,gl.LINK_STATUS)){
    throw new Error(gl.getProgramInfoLog(program)||'Program link error');
  }
}catch(e){
  status.textContent='خطای آماده‌سازی گرافیک: '+e.message;
  startButton.disabled=true;
  return;
}

gl.useProgram(program);

// GPU timer: asynchronous WebGL2 measurements
const gpuTimerExt=gl.getExtension('EXT_disjoint_timer_query_webgl2');
let gpuActiveQuery=null;
let gpuQueries=[];
let gpuTimesByStage=[[],[],[]];
let gpuSkippedByStage=[0,0,0];
let gpuFrameCounter=0;

function pollGpuQueries(){
  if(!gpuTimerExt)return;

  if(gl.getParameter(gpuTimerExt.GPU_DISJOINT_EXT)){
    for(const item of gpuQueries){
      if(Number.isInteger(item.stage)&&item.stage>=0&&item.stage<gpuSkippedByStage.length){
        gpuSkippedByStage[item.stage]++;
      }
      gl.deleteQuery(item.query);
    }
    gpuQueries=[];
    return;
  }

  for(let i=gpuQueries.length-1;i>=0;i--){
    const item=gpuQueries[i];
    if(gl.getQueryParameter(item.query,gl.QUERY_RESULT_AVAILABLE)){
      const ns=gl.getQueryParameter(item.query,gl.QUERY_RESULT);
      if(Number.isInteger(item.stage)&&item.stage>=0&&item.stage<gpuTimesByStage.length&&Number.isFinite(ns)&&ns>0){
        gpuTimesByStage[item.stage].push(ns/1000000);
      }
      gl.deleteQuery(item.query);
      gpuQueries.splice(i,1);
    }
  }
}

function beginGpuMeasurement(){
  if(!gpuTimerExt||gpuActiveQuery||gpuQueries.length>=8)return;

  gpuFrameCounter++;
  if(gpuFrameCounter%6!==0)return;

  const q=gl.createQuery();
  if(!q)return;

  gpuActiveQuery=q;
  gl.beginQuery(gpuTimerExt.TIME_ELAPSED_EXT,q);
}

function endGpuMeasurement(){
  if(!gpuActiveQuery)return;

  gl.endQuery(gpuTimerExt.TIME_ELAPSED_EXT);
  gpuQueries.push({query:gpuActiveQuery,stage:stage});
  gpuActiveQuery=null;
}

const faces=[
 [0,1,2,3,[1.0,0.25,0.12]],
 [5,4,7,6,[0.15,0.65,1.0]],
 [4,0,3,7,[0.25,1.0,0.55]],
 [1,5,6,2,[1.0,0.75,0.18]],
 [3,2,6,7,[0.75,0.3,1.0]],
 [4,5,1,0,[0.2,0.85,0.9]]
];
const corners=[
 [-1,-1,1],[1,-1,1],[1,1,1],[-1,1,1],
 [-1,-1,-1],[1,-1,-1],[1,1,-1],[-1,1,-1]
];
const positions=[],colors=[];
faces.forEach(f=>{
  [0,1,2,0,2,3].forEach(i=>{
    positions.push(...corners[f[i]]);
    colors.push(...f[4]);
  });
});

function bufferData(data){
  const b=gl.createBuffer();
  gl.bindBuffer(gl.ARRAY_BUFFER,b);
  gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(data),gl.STATIC_DRAW);
  return b;
}
function attribute(name,size,data,divisor){
  const loc=gl.getAttribLocation(program,name);
  bufferData(data);
  gl.enableVertexAttribArray(loc);
  gl.vertexAttribPointer(loc,size,gl.FLOAT,false,0,0);
  if(divisor) gl.vertexAttribDivisor(loc,1);
}

attribute('aPosition',3,positions,0);
attribute('aColor',3,colors,0);

const instanceBuffer=gl.createBuffer();
const phaseLoc=gl.getAttribLocation(program,'aPhase');
const offsetLoc=gl.getAttribLocation(program,'aOffset');
const timeLoc=gl.getUniformLocation(program,'uTime');

function setInstances(count){
  const cols=Math.ceil(Math.sqrt(count*1.7));
  const rows=Math.ceil(count/cols);
  const data=[];
  for(let i=0;i<count;i++){
    const col=i%cols;
    const row=Math.floor(i/cols);
    const x=(col-(cols-1)/2)*0.40;
    const y=((rows-1)/2-row)*0.40;
    const z=((i%5)-2)*0.16;
    const phase=i*0.371;
    data.push(x,y,z,phase);
  }
  gl.bindBuffer(gl.ARRAY_BUFFER,instanceBuffer);
  gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(data),gl.DYNAMIC_DRAW);

  gl.enableVertexAttribArray(offsetLoc);
  gl.vertexAttribPointer(offsetLoc,3,gl.FLOAT,false,16,0);
  gl.vertexAttribDivisor(offsetLoc,1);

  gl.enableVertexAttribArray(phaseLoc);
  gl.vertexAttribPointer(phaseLoc,1,gl.FLOAT,false,16,12);
  gl.vertexAttribDivisor(phaseLoc,1);
}

function resize(){
  const dpr=Math.min(window.devicePixelRatio||1,2.0);
  const w=Math.max(1,Math.floor(canvas.clientWidth*dpr));
  const h=Math.max(1,Math.floor(canvas.clientHeight*dpr));
  if(canvas.width!==w||canvas.height!==h){
    canvas.width=w;canvas.height=h;
    gl.viewport(0,0,w,h);
  }
}
window.addEventListener('resize',resize);
resize();

gl.enable(gl.DEPTH_TEST);
gl.enable(gl.CULL_FACE);
gl.clearColor(0.035,0.055,0.09,1);

const counts=[900,1800,3600];
const stageNames=['سبک','متوسط','سنگین'];
const stageDuration=20000;
let running=false,raf=0;
let stage=0,stageStart=0,lastFrame=0;
let frames=0,longFrames=0;
let frameTimes=[],bucketFrames=0,bucketStart=0,minFps=Infinity;
let reports=[];
let stageClosing=false,stageCloseStarted=0;

function resetStage(now){
  frames=0;
  longFrames=0;
  frameTimes=[];
  bucketFrames=0;
  bucketStart=now;
  minFps=Infinity;

  gpuFrameCounter=0;

  // Keep pending queries alive across stage boundaries.
  // Each query carries its original stage identifier.
  setInstances(counts[stage]);
  status.textContent='مرحله '+(stage+1)+'/3: بار '+stageNames[stage]+' ('+counts[stage]+' مکعب)';
}

function finishStage(){
  pollGpuQueries();

  const gpuSorted=gpuTimesByStage[stage].slice().sort((a,b)=>a-b);
  const gpuAvg=gpuSorted.length
    ?gpuSorted.reduce((a,b)=>a+b,0)/gpuSorted.length:0;
  const gpuP95=gpuSorted.length
    ?gpuSorted[Math.min(gpuSorted.length-1,Math.floor((gpuSorted.length-1)*0.95))]:0;

  const sorted=frameTimes.slice().sort((a,b)=>a-b);
  const p95=sorted.length?sorted[Math.min(sorted.length-1,Math.floor((sorted.length-1)*0.95))]:0;
  const p99=sorted.length?sorted[Math.min(sorted.length-1,Math.floor((sorted.length-1)*0.99))]:0;
  const low1=p99>0?1000/p99:0;
  const avg=frames/(stageDuration/1000);
  reports.push(
    stageNames[stage]+': میانگین '+avg.toFixed(1)+' FPS'
    +' | کمینه '+(Number.isFinite(minFps)?minFps.toFixed(1):'نامشخص')+' FPS'
    +' | P95 '+p95.toFixed(1)+' ms'
    +' | 1% Low '+low1.toFixed(1)+' FPS'
    +' | فریم طولانی '+longFrames
    +' | GPU '+(gpuTimerExt
      ?(gpuSorted.length
        ?gpuAvg.toFixed(2)+' ms avg / '+gpuP95.toFixed(2)+' ms P95'
        :'نمونه معتبر ندارد')
      :'پشتیبانی نمی‌شود')
    +' | نمونه GPU '+gpuSorted.length
    +' | حذف‌شده '+gpuSkippedByStage[stage]
    +' | معلق '+gpuQueries.filter(item=>item.stage===stage).length
  );
}

function complete(){
  running=false;
  cancelAnimationFrame(raf);
  startButton.disabled=false;
  startButton.textContent='اجرای دوباره';
  status.textContent='آزمون کامل شد';
  metrics.textContent='WebGL2 | '+canvas.width+'×'+canvas.height;
  result.textContent=reports.join('\\n');
}

function frame(now){
  if(!running)return;

  if(!stageClosing && now-stageStart>=stageDuration){
    stageClosing=true;
    stageCloseStarted=now;
  }

  if(stageClosing){
    pollGpuQueries();

    const pendingForStage=gpuQueries.some(item=>item.stage===stage);

    // Wait up to 750 ms for this stage's GPU timer results.
    if(pendingForStage && now-stageCloseStarted<750){
      raf=requestAnimationFrame(frame);
      return;
    }

    finishStage();
    stage++;
    if(stage>=3){
      complete();
      return;
    }

    stageClosing=false;
    stageStart=now;
    lastFrame=0;
    resetStage(stageStart);
  }

  if(lastFrame){
    const delta=now-lastFrame;
    if(delta>0){
      frames++;
      bucketFrames++;
      frameTimes.push(delta);
      if(frameTimes.length>4000)frameTimes.shift();
      if(delta>33.3)longFrames++;
    }
  }
  lastFrame=now;

  if(now-bucketStart>=1000){
    const elapsed=now-bucketStart;
    const fps=bucketFrames*1000/elapsed;
    minFps=Math.min(minFps,fps);
    bucketFrames=0;
    bucketStart=now;
    metrics.textContent=
      'FPS تقریبی: '+fps.toFixed(1)
      +' | فریم: '+frames
      +' | بار: '+counts[stage]
      +' | '+canvas.width+'×'+canvas.height;
  }

  pollGpuQueries();

  resize();
  beginGpuMeasurement();
  gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  gl.uniform1f(timeLoc,(now-stageStart)/1000);
  gl.drawArraysInstanced(gl.TRIANGLES,0,36,counts[stage]);
  endGpuMeasurement();

  raf=requestAnimationFrame(frame);
}

startButton.addEventListener('click',()=>{
  if(running)return;
  reports=[];
  stageClosing=false;
  stageCloseStarted=0;

  // Discard pending GPU samples from the previous run.
  gpuQueries.forEach(item=>gl.deleteQuery(item.query));
  gpuQueries=[];
  gpuActiveQuery=null;
  gpuTimesByStage=[[],[],[]];
  gpuSkippedByStage=[0,0,0];

  stage=0;
  lastFrame=0;
  stageStart=performance.now();
  running=true;
  startButton.disabled=true;
  startButton.textContent='آزمون در حال اجرا...';
  result.textContent='';
  resetStage(stageStart);
  raf=requestAnimationFrame(frame);
});

document.addEventListener('visibilitychange',()=>{
  if(document.hidden && running){
    running=false;
    cancelAnimationFrame(raf);
    if(gpuActiveQuery){
      try{gl.endQuery(gpuTimerExt.TIME_ELAPSED_EXT);}catch(e){}
      try{gl.deleteQuery(gpuActiveQuery);}catch(e){}
      gpuActiveQuery=null;
    }
    gpuQueries.forEach(item=>{
      try{gl.deleteQuery(item.query);}catch(e){}
    });
    gpuQueries=[];
    status.textContent='آزمون متوقف شد؛ تب در پس‌زمینه قرار گرفت.';
    startButton.disabled=false;
    startButton.textContent='شروع دوباره';
  }
});

canvas.addEventListener('webglcontextlost',e=>{
  e.preventDefault();
  running=false;
  cancelAnimationFrame(raf);
  gpuActiveQuery=null;
  gpuQueries=[];
  status.textContent='اتصال گرافیکی WebGL از دست رفت؛ آزمون متوقف شد.';
  startButton.disabled=false;
  startButton.textContent='شروع دوباره';
});
})();
</script>
</body>
</html>
""";

        tab.web.loadDataWithBaseURL(
            "https://superbrowserx.local/benchmark/",
            html, "text/html", "UTF-8", null
        );
    }

    private void exitFullscreen() {
        if (fullscreenView == null) return;

        View oldView = fullscreenView;
        WebChromeClient.CustomViewCallback callback =
            fullscreenCallback;

        fullscreenView = null;
        fullscreenCallback = null;
        fullscreenOwnerTab = -1;

        if (oldView.getParent() instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) oldView.getParent())
                .removeView(oldView);
        }

        getWindow().getDecorView().setSystemUiVisibility(
            savedSystemUiVisibility);

        root.setVisibility(View.VISIBLE);
        webContainer.setVisibility(View.VISIBLE);
        if (gamepadOverlay != null) gamepadOverlay.showAfterFullscreen();

        if (callback != null) {
            callback.onCustomViewHidden();
        }
    }


    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode != FILE_CHOOSER_REQUEST) return;

        if (fileChooserCallback == null) return;

        ValueCallback<Uri[]> callback = fileChooserCallback;
        WebChromeClient.FileChooserParams params = activeFileChooserParams;
        fileChooserCallback = null;
        activeFileChooserParams = null;

        Uri[] results = null;
        if (params != null) {
            try {
                results = params.parseResult(resultCode, data);
            } catch (Exception ignored) {
                results = null;
            }
        }
        callback.onReceiveValue(results);
    }

    @Override
    public void onBackPressed() {
        if (fullscreenView != null) {
            exitFullscreen();
            return;
        }

        BrowserTab tab = getCurrentTab();
        if (tab != null && tab.web.canGoBack()) {
            tab.web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    public void onConfigurationChanged(
        android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        if (root != null) root.requestLayout();
        if (webContainer != null) webContainer.requestLayout();

        BrowserTab tab = getCurrentTab();
        if (tab != null && tab.web != null) {
            tab.web.requestLayout();
        }

        getWindow().getDecorView().requestLayout();
    }

    @Override
    protected void onDestroy() {
        if (fileChooserCallback != null) {
            fileChooserCallback.onReceiveValue(null);
            fileChooserCallback = null;
            activeFileChooserParams = null;
        }
        if (fullscreenView != null) {
            exitFullscreen();
        }

        for (BrowserTab tab : tabs) {
            tab.web.stopLoading();
            tab.web.destroy();
        }
        tabs.clear();
        downloadHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
