package com.superbrowserx;

import android.app.Activity;
import android.app.DownloadManager;
import android.database.Cursor;
import android.content.Intent;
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

public class MainActivity extends Activity {

    private final int BG = Color.rgb(15, 17, 23);
    private final int PANEL = Color.rgb(27, 30, 39);
    private final int ACCENT = Color.rgb(255, 105, 55);
    private final int WHITE = Color.WHITE;
    private final int MUTED = Color.rgb(160, 166, 180);

    private LinearLayout root, tabStrip;
    private FrameLayout webContainer;
    private EditText address;
    private TextView tabCounter, pageStatus;
    private final ArrayList<BrowserTab> tabs = new ArrayList<>();
    private int currentTab = -1;

    private View fullscreenView;
    private WebChromeClient.CustomViewCallback fullscreenCallback;
    private int fullscreenOwnerTab = -1;
    private int savedSystemUiVisibility;
    private final Handler downloadHandler = new Handler(Looper.getMainLooper());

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
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(
                View view, CustomViewCallback callback) {

                if (fullscreenView != null) {
                    callback.onCustomViewHidden();
                    return;
                }

                fullscreenView = view;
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

    private void configureWebView(WebView web) {
        WebSettings settings = web.getSettings();

        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);

        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        if (android.os.Build.VERSION.SDK_INT >= 26) {
            settings.setSafeBrowsingEnabled(true);
        }

        web.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        web.setBackgroundColor(BG);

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
        String html =
            "<html><meta name='viewport' content='width=device-width, initial-scale=1'>" +
            "<body style='background:#0f1117;color:white;font-family:sans-serif;" +
            "text-align:center;padding:35px 12px'>" +
            "<h1 style='color:#ff6937;font-size:42px'>SUPERBROWSER X</h1>" +
            "<p style='color:#a0a6b4'>دنیای وب، بدون محدودیت‌های اضافی</p>" +
            "<div style='margin-top:45px;padding:20px;background:#1b1e27;" +
            "border-radius:20px'><h2>آماده برای بازی؟ 🎮</h2>" +
            "<p>WebGL2 در موتور مرورگر آزمایش شده است.</p>" +
            "<a style='color:#ff6937' href='https://get.webgl.org/webgl2/'>" +
            "آزمایش WebGL2</a></div>" +
            "<p style='margin-top:45px;color:#a0a6b4'>SuperBrowser X 0.2</p>" +
            "</body></html>";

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

    private void showMenu() {
        PopupMenu menu = new PopupMenu(this, root.getChildAt(0));

        menu.getMenu().add("تب جدید");
        menu.getMenu().add("بارگذاری دوباره");
        menu.getMenu().add("صفحه شروع");
        menu.getMenu().add("آزمایش WebGL2");
        menu.getMenu().add("بستن تب فعلی");
        menu.getMenu().add("اطلاعات مرورگر");
        menu.getMenu().add("مدیریت دانلودها");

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
                case "اطلاعات مرورگر":
                    new android.app.AlertDialog.Builder(this)
                        .setTitle("SuperBrowser X")
                        .setMessage("نسخه 0.5\nموتور: Android WebView\nآزمایش WebGL2 در دسترس است.")
                        .setPositiveButton("باشه", null).show();
                    break;
            }
            return true;
        });

        menu.show();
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

        if (callback != null) {
            callback.onCustomViewHidden();
        }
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
    protected void onDestroy() {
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
