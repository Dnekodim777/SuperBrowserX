from pathlib import Path
import sys, re, shutil
from datetime import datetime

main = Path("app/src/main/java/com/superbrowserx/MainActivity.java")
if not main.exists():
    sys.exit("[ERROR] MainActivity not found")

s = main.read_text()

if "SUPERBROWSER_X_V2_HOME" in s:
    sys.exit("[SKIP] New home already applied")

stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
shutil.copy2(main, str(main) + ".bak_home_" + stamp)

pattern = re.compile(
    r'    private void loadHome\(BrowserTab tab\) \{.*?^    \}',
    re.MULTILINE | re.DOTALL
)

new_method = '''    private void loadHome(BrowserTab tab) {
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
    }'''

result, count = pattern.subn(new_method, s)
if count != 1:
    sys.exit(f"[ABORT] loadHome: expected 1 match, found {count}")

if result.count("{") != result.count("}"):
    sys.exit("[ABORT] Brace mismatch after patch")

main.write_text(result)
print("[SUCCESS] Home redesigned")
print("[BACKUP] " + str(main) + ".bak_home_" + stamp)
