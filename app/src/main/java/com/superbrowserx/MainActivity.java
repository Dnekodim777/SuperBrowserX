package com.superbrowserx;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.View;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.ConsoleMessage;
import android.widget.*;

public class MainActivity extends Activity {
    private WebView browser;
    private EditText address;
    private TextView status;

    private void updateStatus(String message) {
        runOnUiThread(() -> status.setText("GPU / WebGL2: " + message));
    }

    private void testWebGL2() {
        String script =
            "(function(){" +
            "try{" +
            "var c=document.createElement('canvas');" +
            "var g=c.getContext('webgl2');" +
            "if(!g)return 'WEBGL2_UNAVAILABLE';" +
            "return 'WEBGL2_OK | VERSION: '+g.getParameter(g.VERSION)+" +
            "' | RENDERER: '+g.getParameter(g.RENDERER);" +
            "}catch(e){return 'WEBGL2_ERROR | '+e.message;}" +
            "})()";

        browser.evaluateJavascript(script, result -> {
            if (result == null) {
                updateStatus("TEST_FAILED");
                return;
            }

            updateStatus(result.replace("\"", ""));
        });
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bar = new LinearLayout(this);

        address = new EditText(this);
        address.setSingleLine(true);
        address.setText("https://get.webgl.org/webgl2/");

        Button go = new Button(this);
        go.setText("برو");

        bar.addView(address, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(go);

        status = new TextView(this);
        status.setText("GPU / WebGL2: Waiting...");
        status.setTextColor(Color.WHITE);
        status.setBackgroundColor(Color.rgb(35, 35, 35));
        status.setPadding(12, 12, 12, 12);

        browser = new WebView(this);
        browser.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        browser.getSettings().setJavaScriptEnabled(true);
        browser.getSettings().setDomStorageEnabled(true);
        browser.getSettings().setLoadsImagesAutomatically(true);

        browser.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                testWebGL2();
            }
        });

        browser.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage message) {
                if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                    updateStatus("CONSOLE_ERROR: " + message.message());
                }
                return true;
            }
        });

        go.setOnClickListener(v -> {
            String url = address.getText().toString().trim();

            if (!url.matches("(?i)^https?://.*")) {
                url = "https://" + url;
            }

            browser.loadUrl(url);
        });

        root.addView(bar);
        root.addView(status);
        root.addView(browser, new LinearLayout.LayoutParams(-1, 0, 1));

        setContentView(root);

        browser.loadUrl(address.getText().toString());
    }

    @Override
    public void onBackPressed() {
        if (browser != null && browser.canGoBack()) {
            browser.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (browser != null) {
            browser.destroy();
            browser = null;
        }
        super.onDestroy();
    }
}
