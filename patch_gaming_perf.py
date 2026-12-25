from pathlib import Path
import sys, shutil
from datetime import datetime

main = Path("app/src/main/java/com/superbrowserx/MainActivity.java")
manifest = Path("app/src/main/AndroidManifest.xml")

if not main.exists() or not manifest.exists():
    sys.exit("[ERROR] Files not found")

s = main.read_text()
m = manifest.read_text()

def once(source, old, new, label):
    c = source.count(old)
    if c != 1:
        sys.exit(f"[ABORT] {label}: expected 1, found {c}")
    return source.replace(old, new, 1)

if "GAMING_PERF_V1" in s:
    sys.exit("[SKIP] Already patched")

stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
shutil.copy2(main, str(main) + ".bak_perf_" + stamp)
shutil.copy2(manifest, str(manifest) + ".bak_perf_" + stamp)

# ---- MainActivity: settings fixes ----
s = once(s,
    "        settings.setJavaScriptCanOpenWindowsAutomatically(false);",
    "        // GAMING_PERF_V1\n"
    "        settings.setJavaScriptCanOpenWindowsAutomatically(true);",
    "js popup")

s = once(s,
    "        settings.setDomStorageEnabled(true);",
    "        settings.setDomStorageEnabled(true);\n"
    "        settings.setDatabaseEnabled(true);\n"
    "        settings.setMediaPlaybackRequiresUserGesture(false);\n"
    "        settings.setCacheMode(WebSettings.LOAD_DEFAULT);",
    "media+database+cache")

s = once(s,
    "        web.setLayerType(View.LAYER_TYPE_HARDWARE, null);",
    "        web.setLayerType(View.LAYER_TYPE_HARDWARE, null);\n"
    "        web.setOverScrollMode(View.OVER_SCROLL_NEVER);\n"
    "        web.setVerticalScrollBarEnabled(false);\n"
    "        web.setHorizontalScrollBarEnabled(false);\n"
    "        web.setHapticFeedbackEnabled(true);\n"
    "        web.setSoundEffectsEnabled(true);",
    "web perf")

# ---- Manifest: vibrate permission ----
m = once(m,
    '    <uses-permission android:name="android.permission.INTERNET"/>',
    '    <uses-permission android:name="android.permission.INTERNET"/>\n'
    '    <uses-permission android:name="android.permission.VIBRATE"/>',
    "vibrate perm")

m = once(m,
    'android:configChanges="orientation|screenSize|keyboardHidden"',
    'android:configChanges="orientation|screenSize|keyboardHidden|smallestScreenSize|screenLayout|density|uiMode|keyboard|navigation"',
    "config changes")

if s.count("{") != s.count("}"):
    sys.exit("[ABORT] Brace mismatch")

main.write_text(s)
manifest.write_text(m)
print("[SUCCESS] Gaming perf patched")
print("[BACKUP] *.bak_perf_" + stamp)
