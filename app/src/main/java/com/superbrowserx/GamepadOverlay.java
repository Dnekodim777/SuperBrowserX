package com.superbrowserx;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public final class GamepadOverlay {
    public static final int MODE_AUTO = 0;
    public static final int MODE_ON = 1;
    public static final int MODE_OFF = 2;

    private static final int COL_DPAD = 0xCC3A4155;
    private static final int COL_SHOULDER = 0xCC4A5568;
    private static final int COL_CENTER = 0xCC505668;
    private static final int COL_A = 0xCC7CB342;
    private static final int COL_B = 0xCCE53935;
    private static final int COL_X = 0xCC1E88E5;
    private static final int COL_Y = 0xCCFDD835;

    private final Activity activity;
    private final FrameLayout host;
    private final SharedPreferences prefs;
    private View panel;
    private WebView currentWeb;
    private boolean visible;
    private int mode;
    private boolean autoDetectedVisible = false;
    private final Set<String> heldKeys = new HashSet<>();
    private float lookLastX, lookLastY;
    private boolean lookActive = false;

    public GamepadOverlay(Activity activity, FrameLayout host) {
        this.activity = activity;
        this.host = host;
        prefs = activity.getSharedPreferences("superbrowser_saved_data", 0);
        int saved = prefs.getInt("gamepad_mode", -1);
        if (saved < 0) {
            boolean wasVisible = prefs.getBoolean("gamepad_visible", false);
            mode = wasVisible ? MODE_ON : MODE_AUTO;
            prefs.edit().putInt("gamepad_mode", mode).apply();
        } else {
            mode = saved;
        }
        visible = (mode == MODE_ON);
    }

    private int dp(int v) {
        return Math.round(v * activity.getResources().getDisplayMetrics().density);
    }

    private GradientDrawable circleBg(int color, boolean pressed) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(pressed ? brighten(color) : color);
        d.setStroke(2, 0xAAFFFFFF);
        return d;
    }

    private GradientDrawable roundBg(int color, boolean pressed, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(pressed ? brighten(color) : color);
        d.setCornerRadius(radius);
        d.setStroke(2, 0xAAFFFFFF);
        return d;
    }

    private static int brighten(int color) {
        int a = Color.alpha(color);
        int r = Math.min(255, (int)(Color.red(color) * 1.5f));
        int g = Math.min(255, (int)(Color.green(color) * 1.5f));
        int b = Math.min(255, (int)(Color.blue(color) * 1.5f));
        return Color.argb(a, r, g, b);
    }

    private static int codeToKeyCode(String c) {
        if (c.startsWith("Key") && c.length() == 4) return 65 + (c.charAt(3) - 'A');
        if (c.startsWith("Digit") && c.length() == 6) return 48 + (c.charAt(5) - '0');
        switch (c) {
            case "Space": return 32;
            case "Enter": return 13;
            case "Tab": return 9;
            case "Escape": return 27;
            case "ShiftLeft": case "ShiftRight": return 16;
            case "ControlLeft": case "ControlRight": return 17;
            case "AltLeft": case "AltRight": return 18;
        }
        return 0;
    }

    private static String codeToKey(String c) {
        if (c.startsWith("Key") && c.length() == 4) return c.substring(3).toLowerCase();
        if (c.startsWith("Digit") && c.length() == 6) return c.substring(5);
        switch (c) {
            case "Space": return " ";
            case "Enter": return "Enter";
            case "Tab": return "Tab";
            case "Escape": return "Escape";
            case "ShiftLeft": case "ShiftRight": return "Shift";
            case "ControlLeft": case "ControlRight": return "Control";
            case "AltLeft": case "AltRight": return "Alt";
        }
        return c;
    }

    private void dispatchKey(String code, boolean down) {
        WebView web = currentWeb;
        if (web == null) return;
        if (down) heldKeys.add(code); else heldKeys.remove(code);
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
            + "var map={'Space':0,'KeyE':1,'KeyF':2,'KeyR':3,'KeyQ':4,'KeyG':5,"
            + "'ShiftLeft':6,'ControlLeft':7,'Escape':8,'Enter':9,"
            + "'KeyW':12,'KeyS':13,'KeyA':14,'KeyD':15};"
            + "if(map[c]!==undefined){st.buttons[map[c]]=down?1:0;}"
            + "st.axes[0]=(st.keys['KeyD']?1:0)-(st.keys['KeyA']?1:0);"
            + "st.axes[1]=(st.keys['KeyS']?1:0)-(st.keys['KeyW']?1:0);"
            + "})();";
        web.evaluateJavascript(js, null);
        web.requestFocus();
    }

    private void dispatchMouseMove(float dx, float dy) {
        WebView web = currentWeb;
        if (web == null) return;
        if (Math.abs(dx) < 0.1f && Math.abs(dy) < 0.1f) return;
        String js = "(function(){"
            + "var ev=new MouseEvent('mousemove',{"
            + "bubbles:true,cancelable:true,view:window,"
            + "movementX:" + dx + ",movementY:" + dy
            + "});"
            + "try{Object.defineProperty(ev,'movementX',{get:function(){return " + dx + ";}});}catch(e){}"
            + "try{Object.defineProperty(ev,'movementY',{get:function(){return " + dy + ";}});}catch(e){}"
            + "var t=document.pointerLockElement||document.querySelector('canvas')||document.body;"
            + "t.dispatchEvent(ev);"
            + "})();";
        web.evaluateJavascript(js, null);
    }

    private void dispatchMouseClick(boolean down) {
        WebView web = currentWeb;
        if (web == null) return;
        String type = down ? "mousedown" : "mouseup";
        String js = "(function(){"
            + "var t=document.pointerLockElement||document.querySelector('canvas')||document.body;"
            + "var ev=new MouseEvent('" + type + "',{"
            + "bubbles:true,cancelable:true,view:window,"
            + "button:0,buttons:" + (down ? "1" : "0") + ","
            + "clientX:window.innerWidth/2,clientY:window.innerHeight/2"
            + "});"
            + "t.dispatchEvent(ev);"
            + "})();";
        web.evaluateJavascript(js, null);
    }

    private void releaseAllKeys() {
        if (heldKeys.isEmpty() || currentWeb == null) return;
        ArrayList<String> copy = new ArrayList<>(heldKeys);
        heldKeys.clear();
        for (String c : copy) dispatchKey(c, false);
    }

    private View makeBtn(String label, String code, int color, boolean circle, int w, int h, boolean alsoClick) {
        TextView b = new TextView(activity);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(label.length() > 2 ? 10 : 13);
        b.setTypeface(null, Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setBackground(circle ? circleBg(color, false) : roundBg(color, false, dp(8)));
        b.setOnTouchListener(new View.OnTouchListener() {
            boolean pressed = false;
            @Override public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    pressed = true;
                    v.setBackground(circle ? circleBg(color, true) : roundBg(color, true, dp(8)));
                    dispatchKey(code, true);
                    if (alsoClick) dispatchMouseClick(true);
                    return true;
                }
                if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    if (pressed) {
                        pressed = false;
                        v.setBackground(circle ? circleBg(color, false) : roundBg(color, false, dp(8)));
                        dispatchKey(code, false);
                        if (alsoClick) dispatchMouseClick(false);
                    }
                    return true;
                }
                return true;
            }
        });
        return b;
    }

    private View makeBtn(String label, String code, int color, boolean circle, int w, int h) {
        return makeBtn(label, code, color, circle, w, h, false);
    }

    private LinearLayout buildCross(String[] labels, String[] codes, int[] colors, int size, boolean[] alsoClick) {
        LinearLayout c = new LinearLayout(activity);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        c.setMotionEventSplittingEnabled(true);

        LinearLayout r1 = new LinearLayout(activity);
        r1.setGravity(Gravity.CENTER);
        r1.setMotionEventSplittingEnabled(true);
        r1.addView(spacer(size));
        r1.addView(makeBtn(labels[0], codes[0], colors[0], true, size, size, alsoClick != null && alsoClick[0]),
            new LinearLayout.LayoutParams(size, size));
        r1.addView(spacer(size));
        c.addView(r1);

        LinearLayout r2 = new LinearLayout(activity);
        r2.setGravity(Gravity.CENTER);
        r2.setMotionEventSplittingEnabled(true);
        r2.addView(makeBtn(labels[1], codes[1], colors[1], true, size, size, alsoClick != null && alsoClick[1]),
            new LinearLayout.LayoutParams(size, size));
        r2.addView(spacer(size));
        r2.addView(makeBtn(labels[2], codes[2], colors[2], true, size, size, alsoClick != null && alsoClick[2]),
            new LinearLayout.LayoutParams(size, size));
        c.addView(r2);

        LinearLayout r3 = new LinearLayout(activity);
        r3.setGravity(Gravity.CENTER);
        r3.setMotionEventSplittingEnabled(true);
        r3.addView(spacer(size));
        r3.addView(makeBtn(labels[3], codes[3], colors[3], true, size, size, alsoClick != null && alsoClick[3]),
            new LinearLayout.LayoutParams(size, size));
        r3.addView(spacer(size));
        c.addView(r3);

        return c;
    }

    private LinearLayout buildCross(String[] labels, String[] codes, int[] colors, int size) {
        return buildCross(labels, codes, colors, size, null);
    }

    private View spacer(int size) {
        View v = new View(activity);
        v.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        return v;
    }

    private View buildPanel() {
        FrameLayout panel = new FrameLayout(activity);
        panel.setMotionEventSplittingEnabled(true);
        panel.setBackgroundColor(Color.TRANSPARENT);

        // Look drag on empty areas of the panel
        panel.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    lookLastX = e.getRawX();
                    lookLastY = e.getRawY();
                    lookActive = true;
                    return true;
                }
                if (a == MotionEvent.ACTION_MOVE && lookActive) {
                    float dx = e.getRawX() - lookLastX;
                    float dy = e.getRawY() - lookLastY;
                    lookLastX = e.getRawX();
                    lookLastY = e.getRawY();
                    dispatchMouseMove(dx * 1.5f, dy * 1.5f);
                    return true;
                }
                if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    lookActive = false;
                    return true;
                }
                return true;
            }
        });

        int btn = dp(44);
        int shW = dp(48), shH = dp(26);

        // LEFT: shoulders + D-pad
        LinearLayout left = new LinearLayout(activity);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER_HORIZONTAL);
        left.setMotionEventSplittingEnabled(true);

        LinearLayout ls = new LinearLayout(activity);
        ls.setGravity(Gravity.CENTER_HORIZONTAL);
        ls.setMotionEventSplittingEnabled(true);
        ls.addView(makeBtn("L1", "KeyQ", COL_SHOULDER, false, shW, shH),
            new LinearLayout.LayoutParams(shW, shH));
        ls.addView(makeBtn("L2", "ShiftLeft", COL_SHOULDER, false, shW, shH),
            new LinearLayout.LayoutParams(shW, shH));
        left.addView(ls);

        int[] dpadColors = {COL_DPAD, COL_DPAD, COL_DPAD, COL_DPAD};
        left.addView(buildCross(
            new String[]{"▲", "◄", "►", "▼"},
            new String[]{"KeyW", "KeyA", "KeyD", "KeyS"},
            dpadColors, btn));

        FrameLayout.LayoutParams lpLeft = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.START);
        lpLeft.setMargins(dp(8), 0, 0, dp(10));
        panel.addView(left, lpLeft);

        // RIGHT: shoulders + ABXY (A button also fires mouse click)
        LinearLayout right = new LinearLayout(activity);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.CENTER_HORIZONTAL);
        right.setMotionEventSplittingEnabled(true);

        LinearLayout rs = new LinearLayout(activity);
        rs.setGravity(Gravity.CENTER_HORIZONTAL);
        rs.setMotionEventSplittingEnabled(true);
        rs.addView(makeBtn("R1", "KeyG", COL_SHOULDER, false, shW, shH),
            new LinearLayout.LayoutParams(shW, shH));
        rs.addView(makeBtn("R2", "ControlLeft", COL_SHOULDER, false, shW, shH),
            new LinearLayout.LayoutParams(shW, shH));
        right.addView(rs);

        right.addView(buildCross(
            new String[]{"Y", "X", "B", "A"},
            new String[]{"KeyR", "KeyF", "KeyE", "Space"},
            new int[]{COL_Y, COL_X, COL_B, COL_A},
            btn,
            new boolean[]{false, false, false, true}));

        FrameLayout.LayoutParams lpRight = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.END);
        lpRight.setMargins(0, 0, dp(8), dp(10));
        panel.addView(right, lpRight);

        // CENTER: START/SELECT
        LinearLayout center = new LinearLayout(activity);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        center.setMotionEventSplittingEnabled(true);

        center.addView(makeBtn("START", "Enter", COL_CENTER, false, dp(62), dp(24)),
            new LinearLayout.LayoutParams(dp(62), dp(24)));
        center.addView(makeBtn("SELECT", "Escape", COL_CENTER, false, dp(62), dp(24)),
            new LinearLayout.LayoutParams(dp(62), dp(24)));

        FrameLayout.LayoutParams lpCenter = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lpCenter.setMargins(0, 0, 0, dp(10));
        panel.addView(center, lpCenter);

        return panel;
    }

    private void applyMode() {
        if (panel == null) return;
        boolean show;
        switch (mode) {
            case MODE_ON: show = true; break;
            case MODE_OFF: show = false; break;
            default: show = autoDetectedVisible; break;
        }
        visible = show;
        panel.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void runAutoDetect(WebView web) {
        String js = "(function(){try{"
            + "var t=(document.body&&document.body.innerText)||'';"
            + "var pc=0,mob=0;"
            + "if(/WASD/i.test(t))pc+=3;"
            + "if(/arrow keys?/i.test(t))pc+=2;"
            + "if(/press (any )?key/i.test(t))pc+=2;"
            + "if(/keyboard/i.test(t))pc+=1;"
            + "if(/click to (play|start)/i.test(t))pc+=1;"
            + "if(/pointer ?lock/i.test(t))pc+=2;"
            + "if(document.querySelector('canvas[tabindex]'))pc+=1;"
            + "if(/rotate.{0,15}(device|phone|screen)/i.test(t))mob+=3;"
            + "if(/tap to/i.test(t))mob+=1;"
            + "var m=document.querySelector('meta[name=\"viewport\"]');"
            + "if(m){var c=m.getAttribute('content')||'';"
            + "if(/user-scalable\\s*=\\s*(no|0)/i.test(c))mob+=1;"
            + "if(/maximum-scale\\s*=\\s*1/i.test(c))mob+=1;}"
            + "return pc>mob;"
            + "}catch(e){return false;}})();";
        web.evaluateJavascript(js, result -> {
            if (web != currentWeb) return;
            autoDetectedVisible = "true".equals(result);
            if (mode == MODE_AUTO) applyMode();
        });
    }

    public void attach(WebView web) {
        if (currentWeb != web) {
            releaseAllKeys();
            currentWeb = web;
        }
        if (panel == null && web != null) {
            panel = buildPanel();
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
            host.addView(panel, lp);
        }
        if (panel == null) return;
        applyMode();
        if (mode == MODE_AUTO && web != null) {
            runAutoDetect(web);
        }
    }

    public void setVisible(boolean show, WebView web) {
        mode = show ? MODE_ON : MODE_OFF;
        prefs.edit().putInt("gamepad_mode", mode).apply();
        applyMode();
    }

    public void cycleMode(WebView web) {
        mode = (mode + 1) % 3;
        prefs.edit().putInt("gamepad_mode", mode).apply();
        applyMode();
        if (mode == MODE_AUTO && web != null) runAutoDetect(web);
    }

    public int getMode() { return mode; }

    public String getModeLabel() {
        switch (mode) {
            case MODE_ON: return "روشن";
            case MODE_OFF: return "خاموش";
            default: return "خودکار";
        }
    }

    public boolean isVisible() { return visible; }

    public void hideForFullscreen() {
        releaseAllKeys();
        if (panel != null) panel.setVisibility(View.GONE);
    }

    public void showAfterFullscreen() {
        applyMode();
    }
}
