package com.superbrowserx;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.*;

public class MainActivity extends Activity {
    private WebView browser;
    private EditText address;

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

        bar.addView(address, new LinearLayout.LayoutParams(0,-2,1));
        bar.addView(go);

        browser = new WebView(this);
        browser.setWebViewClient(new WebViewClient());
        browser.getSettings().setJavaScriptEnabled(true);
        browser.getSettings().setDomStorageEnabled(true);

        go.setOnClickListener(v -> {
            String url = address.getText().toString().trim();
            if (!url.matches("(?i)^https?://.*"))
                url = "https://" + url;
            browser.loadUrl(url);
        });

        root.addView(bar);
        root.addView(browser,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        browser.loadUrl(address.getText().toString());
    }

    @Override
    public void onBackPressed() {
        if (browser != null && browser.canGoBack())
            browser.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (browser != null) browser.destroy();
        super.onDestroy();
    }
}
