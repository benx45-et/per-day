# Design preview of the guest and member looks and widget styles. A drawing, not a screenshot of the app.
import pathlib
from art import svg
from playwright.sync_api import sync_playwright
root=pathlib.Path(__file__).resolve().parent.parent
font=lambda n:(root/f"app/src/main/res/font/{n}.ttf").as_uri()
GOLD,DARK,B,N,M="#FFCF5C","#1C1A3D","#0A84D6","#26246B","#66687A"
PREM=f"background:linear-gradient(135deg,{DARK},#4B2A86);border:1px solid {GOLD};color:#fff"
css=f"""@font-face{{font-family:P;src:url({font('poppins_regular')})}}@font-face{{font-family:P;font-weight:700;src:url({font('poppins_bold')})}}
*{{box-sizing:border-box;margin:0;padding:0}}body{{font-family:P;background:#E9E9F2;padding:32px;color:#22223B;width:1224px}}
.grid{{display:grid;grid-template-columns:repeat(3,360px);gap:40px}}h3{{margin:0 0 10px;font-size:18px}}
.ph{{width:360px;height:760px;border-radius:36px;overflow:hidden;background:#F6F6F9;display:flex;flex-direction:column;box-shadow:0 10px 30px #0002}}.sc{{flex:1;overflow:hidden}}
.head{{color:#fff;border-radius:0 0 36px 36px;padding:30px 20px 24px;background:linear-gradient(135deg,#2979E8,#1C549F);position:relative}}
.pad{{padding:14px 20px}}.card{{background:#fff;border-radius:16px;padding:16px 18px;margin-bottom:12px;box-shadow:0 3px 10px #0000001a}}
.pill{{border-radius:99px;font-weight:700;font-size:12px;padding:4px 14px;display:inline-block}}.row{{display:flex;align-items:center;gap:8px}}
.av{{border-radius:50%;display:flex;align-items:center;justify-content:center;font-weight:700}}.stats{{display:flex;margin-top:10px;font-size:12px}}.stats div{{flex:1}}.stats b{{font-size:22px;display:block}}
.nav{{display:flex;height:64px}}.nav div{{flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;font-size:11px}}.nav svg{{width:20px;height:20px}}.nav path{{fill:currentColor}}
.w{{color:#fff;padding:12px 18px;height:132px}}"""
def av(m,s,l): return f'<div class="av" style="width:{s}px;height:{s}px;margin:auto;font-size:{s//3}px;background:{GOLD if m else "#9AA0B5"};color:{DARK if m else "#fff"};border:3px solid {"#FFF0C2" if m else "#E3E5EC"}">{l}</div>'
def badge(m): return f'<span class="pill" style="background:{GOLD if m else "#E3E5EC"};color:{DARK if m else M}">{"★ MEMBER" if m else "GUEST"}</span>'
def nav(m,a):
    on,off=(GOLD,"#B9B8D6") if m else (B,M)
    return f'<div class="nav" style="background:{DARK if m else "#fff"}">'+"".join(f'<div style="color:{on if i==a else off};font-weight:{700 if i==a else 400}">{svg("ic_"+k)}{n}</div>' for i,(k,n) in enumerate([("home","Home"),("learn","Learn"),("saved","Saved"),("settings","Profile")]))+'</div>'
def chips(names,sel,c): return '<div class="row" style="margin:4px 0 8px">'+"".join(f'<span class="pill" style="flex:1;text-align:center;padding:9px 0;font-size:11px;background:{c if i==sel else "#EEEFF4"};color:{"#fff" if i==sel else "#22223B"}">{n}</span>' for i,n in enumerate(names))+'</div>'
STY={"Ocean":("#010E4A","#216CFF"),"Sunset":("#A8350A","#E8720C"),"Forest":("#063D2A","#0E8A55"),"Berry":("#3B0F5C","#B0306F"),"Night":("#0B0B14","#2E2E48")}
def profile(m):
    name,letter,nums=("Ben (example)","B",(48,12,9)) if m else ("Guest learner","G",(6,2,1))
    hero=f'<div class="card" style="text-align:center;{PREM if m else ""}">{av(m,76,letter)}<b style="font-size:18px;display:block">{name}</b>{badge(m)}<div class="stats">'+"".join(f'<div><b style="color:{GOLD if m else B}">{v}</b>{k}</div>' for v,k in zip(nums,["Learned","Saved","Day streak"]))+'</div></div>'
    join="" if m else f'<div class="card" style="{PREM}"><b style="color:{GOLD}">★ Join the Per Day community</b><div style="font-size:13px">No 25-item limit, shared library, sync, 3 more widget styles and the gold member look.</div></div>'
    dots="".join(f'<div style="flex:1;text-align:center;font-size:11px"><div class="av" style="margin:auto;width:46px;height:46px;border-radius:16px;color:#fff;background:linear-gradient(90deg,{a},{b})">{"✓" if i==(3 if m else 0) else ("★" if not m and i>1 else "")}</div>{n}</div>' for i,(n,(a,b)) in enumerate(STY.items()))
    studio=f'<div class="card"><b style="color:{N}">Widget studio</b><div class="w" style="height:auto;border-radius:28px;margin:8px 0;background:linear-gradient(90deg,{",".join(STY["Berry" if m else "Ocean"])})"><b style="font-size:12px">Words &nbsp; Grammar &nbsp; Formulas</b><div style="font-size:18px;font-weight:700">abundant</div><div style="font-size:12px">existing in large amounts</div></div><div class="row">{dots}</div>{chips(["Rounded","Square","Capsule"],0,N)}</div>'
    return f'<div><h3>{"Member profile" if m else "Guest profile"}</h3><div class="ph"><div class="sc"><div class="head"><h1 style="font-size:28px">Profile</h1><div style="font-size:13px">Your account and settings</div></div><div class="pad">{hero}{join}{studio}</div></div>{nav(m,3)}</div></div>'
home=f'''<div><h3>Member home</h3><div class="ph"><div class="sc"><div class="pad" style="padding-top:36px"><div class="row">{av(True,52,"B").replace("margin:auto","margin:0")}<div style="flex:1"><b style="font-size:14px">Ben (example)</b><div style="font-size:12px;color:{M}">Wednesday, 30 December</div></div>{badge(True)}</div>
<h2 style="font-size:26px;margin:14px 0">Welcome back!</h2><div class="card row" style="{PREM};padding:16px 8px 8px 16px"><div style="flex:1"><span class="pill" style="background:#DCEEFF;color:{B}">Beginner</span><div style="font-size:22px;line-height:1.3;margin:8px 0">Today's<br>challenge</div><b style="color:{GOLD}">abundant 1/5</b></div>{svg("art_teacher",140)}</div>
<b style="display:block;margin:16px 0 8px">Your courses</b><div style="display:flex;gap:12px;width:500px">'''+"".join(f'<div style="width:150px;height:120px;background:{c};border-radius:16px;padding:12px 14px;color:#fff"><b style="font-size:15px">{n}</b><div style="font-size:12px">Beginner</div></div>' for n,c in [("Vocabulary","#FFAB2B"),("Grammar","#00A857"),("Mathematics",B)])+f'</div></div></div>{nav(True,0)}</div></div>'
shapes="".join(f'<div><h3>{n} · {s}</h3><div class="w" style="border-radius:{r}px;padding-left:{26 if s=="Capsule" else 14}px;background:linear-gradient(90deg,{a},{b})"><div class="row" style="font-size:12px;font-weight:700"><span class="pill" style="background:#fff3">Words</span><span style="flex:1;text-align:center">Grammar</span><span style="flex:1">Formulas</span><span class="pill" style="background:#F44336">1/5</span>◀ ▶</div><div style="font-size:18px;font-weight:700;margin-top:8px">abundant</div><div style="font-size:12px">existing in large amounts</div></div></div>' for n,s,r,(a,b) in [("Sunset","Rounded",28,STY["Sunset"]),("Forest","Square",8,STY["Forest"]),("Night","Capsule",56,STY["Night"])])
f=pathlib.Path("/tmp/preview4.html")
f.write_text(f"<meta charset='utf-8'><style>{css}</style><div class='grid'>{profile(False)}{profile(True)}{home}{shapes}</div>",encoding="utf-8")
with sync_playwright() as p:
    br=p.chromium.launch(); g=br.new_page(viewport={"width":1224,"height":1000},device_scale_factor=2)
    g.goto(f.as_uri()); g.evaluate("document.fonts.ready"); g.screenshot(path="/home/claude/PerDay-v4-preview.png",full_page=True); br.close()
