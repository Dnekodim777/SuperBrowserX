cat > patch_desktop_mode.py << 'PY_EOF'
from pathlib import Path
import sys, shutil
from datetime import datetime

main = Path("app/src/main/java/com/superbrowserx/MainActivity.java")
if not main.exists():
    sys.exit("[ERROR] MainActivity not found")

s = main.read_text()

def once(source, old, new, label):
    c = source.count(old)
    if c != 1:
        sys.exit(f"[ABORT] {label}: expected 1 anchor, found {c}")
    return source.replace(old, new, 1)

if "desktop_mode" in s:
    sys.exit("[SKIP] Desktop mode already added")

stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
shutil.copy2(main, str(main) + ".bak_desktop_" + stamp)

# 1) fields
s = once(s,
    "    private final Handler downloadHandler = new Handler(Looper.getMainLooper());",
    "    private final Handler downloadHandler = new Handler(Looper.getMainLooper());\n"
    "    private boolean desktopMode = false;\n"
    "    private String defaultUA = null;",
    "add fields")

# 2) load in onCreate
s = once(s,
    "        buildInterface();\n        createTab(true);",
    "        buildInterface();\n"
    "        desktopMode = savedData().getBoolean(\"desktop_mode\", false);\n"
    "        defaultUA = WebSettings.getDefaultUserAgent(this);\n"
    "        createTab(true);",
    "load desktopMode")

# 3) apply UA at end of configureWebView
s = once(s,
    "        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);",
    "        applyUserAgent(web);\n"
    "        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);",
    "apply UA")

# 4) add DESKTOP_UA + applyUserAgent
s = once(s,
    "    private void configureWebView(WebView web) {",
    "    private static final String DESKTOP_UA =\n"
    "        \"Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36\";\n\n"
    "    private void applyUserAgent(WebView web) {\n"
    "        if (web == null) return;\n"
    "        WebSettings s = web.getSettings();\n"
    "        if (desktopMode) {\n"
    "            s.setUserAgentString(DESKTOP_UA);\n"
    "            s.setUseWideViewPort(true);\n"
    "            s.setLoadWithOverviewMode(true);\n"
    "            s.setInitialScale(100);\n"
    "            s.setSupportZoom(true);\n"
    "            s.setBuiltInZoomControls(true);\n"
    "            s.setDisplayZoomControls(false);\n"
    "        } else {\n"
    "            if (defaultUA != null) s.setUserAgentString(defaultUA);\n"
    "            s.setUseWideViewPort(true);\n"
    "            s.setLoadWithOverviewMode(true);\n"
    "            s.setInitialScale(0);\n"
    "            s.setSupportZoom(false);\n"
    "            s.setBuiltInZoomControls(false);\n"
    "        }\n"
    "    }\n\n"
    "    private void configureWebView(WebView web) {",
    "add applyUserAgent")

# 5) menu item
s = once(s,
    "        menu.getMenu().add(\"بنچمارک سه‌بعدی\");",
    "        menu.getMenu().add(\"بنچمارک سه‌بعدی\");\n"
    "        menu.getMenu().add(\"حالت دسکتاپ\");",
    "add menu item")

# 6) switch case
s = once(s,
    "                case \"اطلاعات مرورگر\":",
    "                case \"حالت دسکتاپ\":\n"
    "                    desktopMode = !desktopMode;\n"
    "                    savedData().edit().putBoolean(\"desktop_mode\", desktopMode).apply();\n"
    "                    for (BrowserTab t : tabs) {\n"
    "                        if (t != null && t.web != null) {\n"
    "                            applyUserAgent(t.web);\n"
    "                            t.web.reload();\n"
    "                        }\n"
    "                    }\n"
    "                    Toast.makeText(this, \"حالت دسکتاپ: \" + (desktopMode ? \"روشن\" : \"خاموش\"), Toast.LENGTH_SHORT).show();\n"
    "                    break;\n"
    "                case \"اطلاعات مرورگر\":",
    "add switch case")

if s.count("{") != s.count("}"):
    sys.exit("[ABORT] Brace mismatch")

main.write_text(s)
print("[SUCCESS] Desktop mode added")
print("[BACKUP] " + str(main) + ".bak_desktop_" + stamp)
PY_EOF
python patch_desktop_mode.py
