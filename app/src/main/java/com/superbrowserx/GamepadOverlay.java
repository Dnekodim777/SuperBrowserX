package com.superbrowserx;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class GamepadOverlay {
    private final Activity activity;
    private final FrameLayout host;
    private final SharedPreferences prefs;
    private View panel;
    private boolean visible;

    public GamepadOverlay(Activity activity, FrameLayout host) {
        this.activity = activity;
        this.host = host;
        prefs = activity.getSharedPreferences("superbrowser_saved_data", 0);
        visible = prefs.getBoolean("gamepad_visible", false);
    }

    private GradientDrawable background() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(prefs.getInt("gamepad_color", 0xAA202633));
        d.setCornerRadius(22);
        d.setStroke(1, 0x88FFFFFF);
        return d;
    }

    private void dispatchKey(WebView web, String code, boolean down) {
        if (web == null) return;
        String js = "(function(){var t=document.activeElement||document.body;"
            + "if(!t)return;var c='" + code + "';"
            + "var k=c.indexOf('Key')===0?c.substring(3):"
            + "(c==='Space'?' ':c);"
            + "t.dispatchEvent(new KeyboardEvent('" + (down ? "keydown" : "keyup")
            + "',{key:k,code:c,bubbles:true,cancelable:true}));})();";
        web.evaluateJavascript(js, null);
    }

    private TextView keyButton(String label, String code, WebView web) {
        TextView b = new TextView(activity);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(13);
        b.setGravity(Gravity.CENTER);
        b.setBackground(background());
        b.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                dispatchKey(web, code, true);
                v.setAlpha(.55f);
                return true;
            }
            if (e.getAction() == MotionEvent.ACTION_UP ||
                e.getAction() == MotionEvent.ACTION_CANCEL) {
                dispatchKey(web, code, false);
                v.setAlpha(1f);
                return true;
            }
            return true;
        });
        return b;
    }

    public void attach(WebView web) {
        if (panel != null) host.removeView(panel);
        if (!visible) return;

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(6, 6, 6, 6);
        box.setBackground(background());

        TextView grip = new TextView(activity);
        grip.setText("⠿ GAMEPAD");
        grip.setTextColor(Color.WHITE);
        grip.setGravity(Gravity.CENTER);
        grip.setTextSize(10);
        box.addView(grip, new LinearLayout.LayoutParams(-1, 25));

        LinearLayout move = new LinearLayout(activity);
        move.setGravity(Gravity.CENTER);
        move.addView(keyButton("W", "KeyW", web), new LinearLayout.LayoutParams(48, 44));
        box.addView(move);

        LinearLayout move2 = new LinearLayout(activity);
        move2.setGravity(Gravity.CENTER);
        move2.addView(keyButton("A", "KeyA", web), new LinearLayout.LayoutParams(48, 44));
        move2.addView(keyButton("S", "KeyS", web), new LinearLayout.LayoutParams(48, 44));
        move2.addView(keyButton("D", "KeyD", web), new LinearLayout.LayoutParams(48, 44));
        box.addView(move2);

        LinearLayout actions = new LinearLayout(activity);
        actions.setGravity(Gravity.CENTER);
        String[] labels = {"Y", "X", "B", "A"};
        String[] codes = {"KeyR", "KeyF", "KeyE", "Space"};
        for (int i = 0; i < labels.length; i++) {
            actions.addView(keyButton(labels[i], codes[i], web),
                new LinearLayout.LayoutParams(43, 43));
        }
        box.addView(actions);

        LinearLayout shoulders = new LinearLayout(activity);
        shoulders.setGravity(Gravity.CENTER);
        String[] names = {"L1", "R1", "L2", "R2", "SHIFT", "C"};
        String[] keys = {"KeyQ", "KeyE", "ControlLeft", "KeyR", "ShiftLeft", "KeyC"};
        for (int i = 0; i < names.length; i++) {
            shoulders.addView(keyButton(names[i], keys[i], web),
                new LinearLayout.LayoutParams(43, 38));
        }
        box.addView(shoulders);

        panel = box;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.RIGHT);
        lp.setMargins(0, 0, 12, 14);
        host.addView(panel, lp);

        grip.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            int left, top;
            @Override public boolean onTouch(View v, MotionEvent e) {
                FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) panel.getLayoutParams();
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    downX = e.getRawX(); downY = e.getRawY();
                    left = p.leftMargin; top = p.topMargin;
                    return true;
                }
                if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    p.leftMargin = Math.max(0, left + (int)(e.getRawX() - downX));
                    p.topMargin = Math.max(0, top + (int)(e.getRawY() - downY));
                    panel.setLayoutParams(p);
                    prefs.edit().putInt("gamepad_left", p.leftMargin)
                        .putInt("gamepad_top", p.topMargin).apply();
                    return true;
                }
                return true;
            }
        });
        lp.leftMargin = prefs.getInt("gamepad_left", 0);
        lp.topMargin = prefs.getInt("gamepad_top", 0);
        panel.setLayoutParams(lp);
    }

    public void setVisible(boolean show, WebView web) {
        visible = show;
        prefs.edit().putBoolean("gamepad_visible", show).apply();
        attach(web);
    }

    public boolean isVisible() { return visible; }
    public void hideForFullscreen() { if (panel != null) panel.setVisibility(View.GONE); }
    public void showAfterFullscreen() {
        if (panel != null && visible) panel.setVisibility(View.VISIBLE);
    }
}
