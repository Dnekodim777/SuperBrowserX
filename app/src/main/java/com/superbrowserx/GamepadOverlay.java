package com.superbrowserx;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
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
    private WebView currentWeb;

    public GamepadOverlay(Activity activity, FrameLayout host) {
        this.activity = activity;
        this.host = host;
        prefs = activity.getSharedPreferences("superbrowser_saved_data", 0);
        visible = prefs.getBoolean("gamepad_visible", false);
    }

    private GradientDrawable buttonBg(boolean pressed) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(pressed ? 0xEEFF6937 : prefs.getInt("gamepad_color", 0xAA202633));
        d.setCornerRadius(50);
        d.setStroke(1, 0x88FFFFFF);
        return d;
    }

    private static int codeToKeyCode(String code) {
        if (code.startsWith("Key") && code.length() == 4)
            return 65 + (code.charAt(3) - 'A');
        if (code.startsWith("Digit") && code.length() == 6)
            return 48 + (code.charAt(5) - '0');
        switch (code) {
            case "Space": return 32;
            case "Enter": return 13;
            case "Tab": return 9;
            case "Escape": return 27;
            case "ShiftLeft": case "ShiftRight": return 16;
            case "ControlLeft": case "ControlRight": return 17;
            case "AltLeft": case "AltRight": return 18;
            case "ArrowLeft": return 37;
            case "ArrowUp": return 38;
            case "ArrowRight": return 39;
            case "ArrowDown": return 40;
        }
        return 0;
    }

    private static String codeToKey(String code) {
        if (code.startsWith("Key") && code.length() == 4)
            return code.substring(3).toLowerCase();
        if (code.startsWith("Digit") && code.length() == 6)
            return code.substring(5);
        switch (code) {
            case "Space": return " ";
            case "Enter": return "Enter";
            case "Tab": return "Tab";
            case "Escape": return "Escape";
            case "ShiftLeft": case "ShiftRight": return "Shift";
            case "ControlLeft": case "ControlRight": return "Control";
            case "AltLeft": case "AltRight": return "Alt";
            case "ArrowLeft": return "ArrowLeft";
            case "ArrowUp": return "ArrowUp";
            case "ArrowRight": return "ArrowRight";
            case "ArrowDown": return "ArrowDown";
        }
        return code;
    }

    private void dispatchKey(WebView web, String code, boolean down) {
        if (web == null) return;
        int kc = codeToKeyCode(code);
        String key = codeToKey(code);
        String js = "(function(){"
            + "var c='" + code + "',k='" + key + "',kc=" + kc + ",down=" + (down ? "true" : "false") + ";"
            + "if(!window.__sbxGp){"
            + "window.__sbxGp={keys:{},buttons:{},axes:[0,0,0,0]};"
            + "var orig=navigator.getGamepads?navigator.getGamepads.bind(navigator):null;"
            + "navigator.getGamepads=function(){"
            + "var st=window.__sbxGp,b=[];"
            + "for(var i=0;i<16;i++){var on=!!st.buttons[i];b.push({pressed:on,touched:on,value:on?1:0});}"
            + "var pad={id:'SBX Gamepad',index:0,connected:true,mapping:'standard',"
            + "timestamp:performance.now(),axes:st.axes.slice(),buttons:b};"
            + "var real=orig?orig():[];return [pad].concat(real||[]);};"
            + "}"
            + "var st=window.__sbxGp;"
            + "if(down){st.keys[c]=1;}else{delete st.keys[c];}"
            + "var ev;"
            + "try{ev=new KeyboardEvent(down?'keydown':'keyup',{key:k,code:c,bubbles:true,cancelable:true});}"
            + "catch(e){ev=document.createEvent('Event');ev.initEvent(down?'keydown':'keyup',true,true);}"
            + "try{Object.defineProperty(ev,'keyCode',{get:function(){return kc;}});}catch(e){}"
            + "try{Object.defineProperty(ev,'which',{get:function(){return kc;}});}catch(e){}"
            + "try{Object.defineProperty(ev,'charCode',{get:function(){return down?kc:0;}});}catch(e){}"
            + "try{Object.defineProperty(ev,'key',{get:function(){return k;}});}catch(e){}"
            + "try{Object.defineProperty(ev,'code',{get:function(){return c;}});}catch(e){}"
            + "document.dispatchEvent(ev);"
            + "var ae=document.activeElement;"
            + "if(ae&&ae!==document.body&&ae!==document.documentElement){try{ae.dispatchEvent(ev);}catch(e){}}"
            + "var map={'KeyR':3,'KeyF':2,'KeyE':1,'Space':0,'KeyQ':4,"
            + "'ControlLeft':6,'ShiftLeft':8,'KeyC':9,"
            + "'KeyW':12,'KeyS':13,'KeyA':14,'KeyD':15};"
            + "if(map[c]!==undefined){st.buttons[map[c]]=down?1:0;}"
            + "st.axes[0]=(st.keys['KeyD']?1:0)-(st.keys['KeyA']?1:0);"
            + "st.axes[1]=(st.keys['KeyS']?1:0)-(st.keys['KeyW']?1:0);"
            + "})();";
        web.evaluateJavascript(js, null);
        web.requestFocus();
    }

    private void enableSplitting(ViewGroup vg) {
        vg.setMotionEventSplittingEnabled(true);
        for (int i = 0; i < vg.getChildCount(); i++) {
            View ch = vg.getChildAt(i);
            if (ch instanceof ViewGroup) enableSplitting((ViewGroup) ch);
        }
    }

    private TextView keyButton(String label, String code, WebView web) {
        TextView b = new TextView(activity);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(13);
        b.setTypeface(null, Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setBackground(buttonBg(false));
        b.setOnTouchListener((v, e) -> {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.setBackground(buttonBg(true));
                dispatchKey(web, code, true);
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.setBackground(buttonBg(false));
                dispatchKey(web, code, false);
                return true;
            }
            return true;
        });
        return b;
    }

    public void attach(WebView web) {
        currentWeb = web;
        if (panel != null && panel.getParent() != null) host.removeView(panel);
        panel = null;
        if (!visible || web == null) return;

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(6, 6, 6, 6);
        box.setBackground(buttonBg(false));
        box.setMotionEventSplittingEnabled(true);

        TextView grip = new TextView(activity);
        grip.setText("GAMEPAD");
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
        enableSplitting(box);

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
