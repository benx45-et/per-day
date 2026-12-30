# Original illustrations and icons. One source: writes Android vector drawables (and SVG for previews).
import os
def circle(x,y,r,c): return (f"M{x-r},{y}a{r},{r} 0 1,0 {2*r},0a{r},{r} 0 1,0 {-2*r},0z",c)
def rect(x,y,w,h,r,c): return (f"M{x+r},{y}h{w-2*r}a{r},{r} 0 0,1 {r},{r}v{h-2*r}a{r},{r} 0 0,1 {-r},{r}h{-(w-2*r)}a{r},{r} 0 0,1 {-r},{-r}v{-(h-2*r)}a{r},{r} 0 0,1 {r},{-r}z",c)
def p(d,c): return (d,c)
SKIN,HAIR,CORAL,TEAL,DBLUE,NAVY,PALE,WHITE="#FFB4A2","#7B2D26","#FF6B63","#1293C4","#0B5FC0","#26246B","#B9DDE6","#FFFFFF"
def person(x,y,shirt,hair=HAIR,pants=NAVY):
    return [rect(x-11,y+52,9,48,4,pants),rect(x+3,y+52,9,48,4,pants),rect(x-17,y+10,34,48,12,shirt),
            circle(x,y-6,13,SKIN),p(f"M{x-14},{y-6}a14,14 0 0,1 28,0q-10,-6 -28,0z",hair)]
art={}
# learner at a desk with a lamp
art["art_study"]=(240,200,[circle(130,95,82,"#FFFFFF26"),p("M150,40c30,-20 62,6 45,34c24,18 0,52 -28,40c-22,22 -52,-4 -38,-28c-18,-20 0,-48 21,-46z",PALE),
  rect(46,86,40,70,18,"#FFC9C4"),rect(62,96,34,58,14,TEAL),circle(80,76,16,SKIN),p("M62,76a18,18 0 0,1 36,0q-14,-8 -36,0z",CORAL),circle(60,68,9,CORAL),
  rect(66,148,52,13,6,HAIR),rect(108,150,12,38,5,HAIR),rect(84,112,42,10,5,SKIN),rect(100,122,116,7,3,WHITE),rect(110,129,5,60,2,WHITE),rect(200,129,5,60,2,WHITE),
  rect(150,84,54,36,4,DBLUE),rect(154,88,46,28,2,PALE),p("M172,94l14,8l-14,8z",WHITE),rect(132,108,13,14,2,NAVY)])
# graduate
art["art_grad"]=(240,200,[circle(120,96,84,"#9CC6D4"),p("M45,192c0,-44 30,-60 75,-60s75,16 75,60z","#2979E8"),rect(108,112,24,30,8,SKIN),
  circle(120,94,34,SKIN),p("M84,92a36,36 0 0,1 72,0q-36,-16 -72,0z",HAIR),p("M95,131l25,17l25,-17l-8,-6l-17,11l-17,-11z",DBLUE),
  p("M120,26l68,26l-68,24l-68,-24z",DBLUE),p("M88,66v18q32,-14 64,0v-18l-32,11z","#1F6FD1"),rect(64,56,3,48,1,NAVY),p("M65.5,98l8,18h-16z",NAVY)])
# open book and three learners
art["art_group"]=(240,200,[rect(34,26,172,112,6,DBLUE),rect(40,22,80,110,4,"#DDF4FA"),rect(120,22,80,110,4,PALE),
  rect(52,40,54,4,2,"#8FBFCB"),rect(52,54,54,4,2,"#8FBFCB"),rect(134,40,54,4,2,"#8FBFCB"),circle(120,66,18,CORAL),p("M114,56l18,10l-18,10z",WHITE)]
  +person(60,98,"#A9CFDB")+person(120,104,CORAL,TEAL,"#9CC6D4")+person(180,98,NAVY,HAIR,TEAL))
# teacher for the daily challenge card
art["art_teacher"]=(160,160,[circle(86,80,70,"#B8F0D4"),p("M14,160c-6,-44 14,-58 26,-72c6,26 4,48 -10,72z","#00A85A"),p("M42,160c-2,-30 12,-44 30,-48c-2,24 -10,38 -20,48z","#00C853"),
  rect(84,14,50,32,8,WHITE),p("M112,44l-4,14l-10,-14z",WHITE),p("M62,160v-46c0,-22 14,-30 34,-30s34,10 34,32v44z",DBLUE),rect(86,66,18,24,7,SKIN),
  circle(95,62,19,SKIN),p("M75,62a20,20 0 0,1 40,-2q-12,-2 -18,-10q-8,10 -22,12z",NAVY),p("M62,118l-12,-36l12,-5l18,30z",DBLUE),circle(55,74,8,SKIN)])
icons={
 "ic_home":"M3,11L12,3l9,8v10h-6v-6h-6v6H3z",
 "ic_learn":"M3,4h8v16H3zM13,4h8v16h-8z",
 "ic_saved":"M6,3h12v18l-6,-4.5L6,21z",
 "ic_settings":"M3,6h18v2H3zM3,11h18v2H3zM3,16h18v2H3zM7,4h3v6H7zM14,9h3v6h-3zM9,14h3v6H9z",
 "ic_back":"M15.5,4L17,5.5L10.5,12L17,18.5L15.5,20L7.5,12z",
 "ic_next":"M8.5,4L7,5.5L13.5,12L7,18.5L8.5,20L16.5,12z",
 "ic_check":"M4,12.5L5.8,10.7L9.5,14.4L18.2,5.7L20,7.5L9.5,18z"}
for k,d in icons.items(): art[k]=(24,24,[p(d,"#FFFFFF" if k in("ic_back","ic_next") else "#26246B")])
def acolor(c): return "#"+c[7:9]+c[1:7] if len(c)==9 else c
def svg(n,w=None):
    vw,vh,s=art[n]; size=f' width="{w}"' if w else ""
    return f'<svg viewBox="0 0 {vw} {vh}"{size}>'+"".join(f'<path d="{d}" fill="{c}"/>' for d,c in s)+"</svg>"
if __name__=="__main__":
    for n,(vw,vh,s) in art.items():
        open(f"app/src/main/res/drawable/{n}.xml","w").write(
          f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{vw}dp" android:height="{vh}dp" android:viewportWidth="{vw}" android:viewportHeight="{vh}">\n'
          +"".join(f'  <path android:fillColor="{acolor(c)}" android:pathData="{d}"/>\n' for d,c in s)+"</vector>\n")
    print(len(art),"drawables written")
