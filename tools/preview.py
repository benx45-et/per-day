# Design preview: HTML drawing of the screens, using the app's art, font and colors. Not a screenshot of the app.
import pathlib
from art import svg
from playwright.sync_api import sync_playwright
root=pathlib.Path(__file__).resolve().parent.parent
font=lambda n:(root/f"app/src/main/res/font/{n}.ttf").as_uri()
O,G,B,R,PK,AQ,N="#FFAB2B","#00A857","#0A84D6","#2979E8","#FFB9B9","#B7E0E9","#26246B"
css=f"""@font-face{{font-family:P;src:url({font('poppins_regular')})}}@font-face{{font-family:P;font-weight:700;src:url({font('poppins_bold')})}}
*{{box-sizing:border-box;margin:0;padding:0}}body{{font-family:P;background:#1E1B58;display:grid;grid-template-columns:repeat(3,360px);gap:36px;padding:36px;color:#22223B}}
.ph{{width:360px;height:740px;border-radius:36px;overflow:hidden;background:#F6F6F9;display:flex;flex-direction:column}}
.sc{{flex:1;overflow:hidden}}.pad{{padding:16px 20px;position:relative}}.row{{display:flex;align-items:center;gap:12px}}
.card{{background:#fff;border-radius:16px;box-shadow:0 3px 10px #0000001a}}.pill{{border-radius:99px;font-weight:700;font-size:12px;padding:5px 14px;display:inline-block}}
.head{{border-radius:0 0 36px 36px;color:#fff;padding:36px 20px 24px;position:relative;overflow:hidden}}
.head:before{{content:'';position:absolute;right:-50px;top:-50px;width:200px;height:200px;border-radius:50%;background:#ffffff1f}}
.head>*{{position:relative}}.nav{{display:flex;background:#fff;height:64px;box-shadow:0 -2px 12px #0001}}.nav div{{flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;font-size:11px;color:#66687A;gap:2px}}
.nav svg{{width:22px;height:22px}}.nav path{{fill:currentColor}}.on{{color:{B}!important;font-weight:700}}
.wel{{display:flex;flex-direction:column;align-items:center;text-align:center;padding:64px 28px 28px;height:100%}}
.wel h1{{font-size:28px}}.wel p{{font-size:14px;white-space:pre-line}}.art{{flex:1;display:flex;align-items:center}}
.btn{{width:200px;height:52px;border-radius:99px;display:flex;align-items:center;justify-content:center;font-weight:700;font-size:14px;color:{N};margin-top:28px}}
.dots{{letter-spacing:14px;margin-top:12px;text-align:center;font-size:12px}}
.tile{{text-align:center;padding:16px 14px 14px;font-size:14px}}.ic{{width:48px;height:48px;border-radius:50%;background:#fff;box-shadow:0 3px 10px #0002;margin:auto;display:flex;align-items:center;justify-content:center;font-weight:700;font-size:18px}}
.bar{{height:5px;background:#E3E5EC;border-radius:5px;margin-top:6px}}.bar i{{display:block;height:5px;border-radius:5px}}
.act{{width:60px;height:60px;border-radius:50%;background:#fff;box-shadow:0 6px 16px #0002;display:flex;align-items:center;justify-content:center}}.act svg{{width:26px}}"""
def ring(p,s):
    return f'<svg width="{s}" height="{s}" viewBox="0 0 100 100"><circle cx="50" cy="50" r="42" fill="none" stroke="#fff5" stroke-width="8"/><circle cx="50" cy="50" r="42" fill="none" stroke="#fff" stroke-width="8" stroke-linecap="round" stroke-dasharray="{2.64*p} 264" transform="rotate(-90 50 50)"/><text x="50" y="59" text-anchor="middle" font-size="26" font-weight="700" fill="#fff" font-family="P">{p}%</text></svg>'
def nav(a):
    return '<div class="nav">'+"".join(f'<div class="{"on" if i==a else ""}">{svg("ic_"+n.lower())}{n}</div>' for i,n in enumerate(["Home","Learn","Saved","Settings"]))+'</div>'
def welcome(bg,art,title,line,i,btn,ink):
    d="".join(f'<span style="opacity:{1 if k==i else .35}">●</span>' for k in range(3))
    return f'<div class="ph" style="background:{bg};color:{ink}"><div class="wel"><h1>{title}</h1><div class="art">{svg(art,300)}</div><p>{line}</p><div class="btn" style="background:{btn}">GET STARTED</div><div class="dots">{d}</div></div></div>'
home=f'''<div class="ph"><div class="sc"><div class="pad" style="padding-top:36px">
<div class="row"><div class="ic" style="margin:0;background:{R};color:#fff">G</div><div><b style="font-size:14px">Guest learner</b><div style="font-size:12px;color:#66687A">Tuesday, 29 December</div></div></div>
<h2 style="font-size:26px;margin:14px 0">Welcome back!</h2>
<div class="card row" style="padding:16px 8px 8px 16px"><div style="flex:1"><span class="pill" style="background:#DCEEFF;color:{B}">Beginner</span><div style="font-size:22px;line-height:1.3;margin:8px 0">Today's<br>challenge</div><b style="color:{G}">abundant 1/5</b></div>{svg("art_teacher",140)}</div>
<b style="display:block;margin:16px 0 8px">Your courses</b><div style="display:flex;gap:12px;width:500px">'''+"".join(
f'<div style="width:150px;background:{c};border-radius:16px;padding:12px 14px;color:#fff"><b style="font-size:15px">{n}</b><div style="font-size:12px">Beginner</div><div style="text-align:right">{ring(p,52)}</div></div>' for n,c,p in [("Vocabulary",O,40),("Grammar",G,50),("Mathematics",B,0)])+f'''</div>
<div class="card" style="padding:14px 20px;margin-top:14px"><b style="font-size:12px;color:{G}">Today's lesson</b><div><b style="font-size:17px">Simple present</b></div><div style="font-size:13px;color:#66687A">Use it for habits and facts.</div></div>
</div></div>{nav(0)}</div>'''
tiles="".join(f'<div class="card tile"><div class="ic" style="color:{O}">{l}</div>Set {n}<div style="font-size:12px;color:#66687A">{k} /5</div><div class="bar"><i style="width:{k*20}%;background:{O}"></i></div></div>' for n,l,k in [(1,"A",4),(2,"C",1),(3,"E",3),(4,"F",0)])
course=f'''<div class="ph"><div class="sc"><div class="head" style="background:{O}"><div style="display:flex;gap:6px">'''+"".join(f'<span class="pill" style="flex:1;text-align:center;padding:9px 0;background:{"#fff" if i==0 else "#fff3"};color:{"#22223B" if i==0 else "#fff"}">{n}</span>' for i,n in enumerate(["Vocabulary","Grammar","Mathematics"]))+f'''</div>
<div class="row" style="margin-top:16px"><div style="flex:1"><h1 style="font-size:28px">Vocabulary</h1><span class="pill" style="background:#fff;color:#22223B;padding:9px 16px">Beginner ▾</span></div>{ring(40,92)}</div></div>
<div class="pad"><div class="card" style="padding:12px 16px;color:#999;margin-bottom:14px;box-shadow:none">Search</div><div style="display:grid;grid-template-columns:1fr 1fr;gap:12px">{tiles}</div></div></div>{nav(1)}</div>'''
lesson=f'''<div class="ph"><div class="sc"><div class="head" style="background:{B};padding-bottom:72px"><div class="row"><span style="width:24px">{svg("ic_back",24)}</span><span style="flex:1;text-align:center;font-size:14px">Lesson</span><span style="width:24px"></span></div><h1 style="font-size:28px;margin-top:16px">Pythagorean theorem</h1><div style="font-size:20px">a² + b² = c²</div></div>
<div class="pad" style="padding-top:0"><div class="card" style="margin-top:-52px;padding:12px 20px;min-height:200px;box-shadow:0 8px 24px #0002"><b style="font-size:34px;color:{B}">“</b><div style="font-size:12px;font-weight:700;color:{B}">When to use it</div><div style="font-size:20px">Find a missing side of a right triangle.</div><div style="text-align:right;font-size:34px;font-weight:700;color:{B}">”</div></div>
<div class="dots" style="color:{B}">●<span style="opacity:.35">●●●</span></div><div class="row" style="justify-content:center;gap:16px;margin-top:18px">'''+"".join(f'<div class="act">{svg(i).replace("#FFFFFF",c).replace("#26246B",c)}</div>' for i,c in [("ic_back",N),("ic_saved","#66687A"),("ic_check",B),("ic_next",N)])+f'''</div></div></div>{nav(1)}</div>'''
html=f"<meta charset='utf-8'><style>{css}</style>"+welcome(R,"art_study","Per Day","Words, grammar and formulas.\nLearn something new.",0,PK,"#fff")+welcome(AQ,"art_grad","Your level","Choose a level for each subject\nand move at your own speed.",1,"#5FA8D3",N)+welcome(PK,"art_group","Every day","Small daily steps for national\nexams and the SAT.",2,"#D9F6FC",N)+home+course+lesson
f=pathlib.Path("/tmp/preview.html"); f.write_text(html,encoding="utf-8")
with sync_playwright() as p:
    b=p.chromium.launch(); g=b.new_page(viewport={"width":1224,"height":1588},device_scale_factor=2)
    g.goto(f.as_uri()); g.evaluate("document.fonts.ready"); g.screenshot(path="/home/claude/PerDay-design-preview.png",full_page=True); b.close()
