import os,sys
R=sys.argv[1]
CLOUD="M14,38 a9,9 0 0 1 1,-17.9 a13,13 0 0 1 25,-1.6 a10,10 0 0 1 1,19.5 z"
SMALL="M20,42 a8,8 0 0 1 1,-15.9 a11.5,11.5 0 0 1 22,-1.4 a8.8,8.8 0 0 1 0,17.3 z"
def f(d,c): return f'<path android:fillColor="{c}" android:pathData="{d}"/>'
def s(d,c,w=3): return f'<path android:strokeColor="{c}" android:strokeWidth="{w}" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{d}"/>'
def circ(x,y,r): return f"M{x-r},{y} a{r},{r} 0 1 0 {2*r},0 a{r},{r} 0 1 0 {-2*r},0 z"
SUN,MOON,CL,CD,RA,SN,BO="#FFB300","#9FA8DA","#B0BEC5","#90A4AE","#2196F3","#4FC3F7","#FFC107"
def sun(x,y,r):
    import math
    return f(circ(x,y,r),SUN)+"".join(s("M%.1f,%.1f L%.1f,%.1f"%(x+math.cos(a)*(r+4),y+math.sin(a)*(r+4),x+math.cos(a)*(r+8),y+math.sin(a)*(r+8)),SUN) for a in [i*math.pi/4 for i in range(8)])
def moon(x,y,k): return f(f"M{x},{y} a{k},{k} 0 1 0 {k},{k*1.3} a{k*.85},{k*.85} 0 0 1 {-k},{-k*1.3} z",MOON)
def drop(x,y=43): return s(f"M{x},{y} l-3,8",RA)
def flake(x,y=48): return "".join(s(d,SN,2) for d in(f"M{x-4},{y} h8",f"M{x-2},{y-3.5} l4,7",f"M{x+2},{y-3.5} l-4,7"))
I=dict(clear_day=sun(28,28,11),clear_night=moon(26,10,16),
partly_cloudy_day=sun(20,19,8)+f(SMALL,CL),partly_cloudy_night=moon(18,7,11)+f(SMALL,CL),cloudy=f(CLOUD,CD),
fog=f(CLOUD,CL)+s("M10,44 h36",CD)+s("M15,50 h26",CD),
wind=s("M8,22 h26 a6,6 0 1 0 -6,-6",CD)+s("M8,30 h36 a6,6 0 1 1 -6,6",CD)+s("M8,38 h18 a5,5 0 1 1 -5,5",CD),
rain=f(CLOUD,CD)+drop(18)+drop(29)+drop(40),sleet=f(CLOUD,CD)+drop(18)+flake(29)+drop(41),
snow=f(CLOUD,CL)+flake(17)+flake(29,50)+flake(41),
hail=f(CLOUD,CD)+"".join(f(circ(x,y,2.6),SN) for x,y in((17,45),(28,49),(39,45))),
thunderstorm=f(CLOUD,"#78909C")+f("M30,33 l-9,12 h6 l-3,9 l10,-13 h-6 l4,-8 z",BO))
def w(n,b,vp=56,size=48): open(f"{R}/drawable/{n}.xml","w").write(f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{size}dp" android:height="{size}dp" android:viewportWidth="{vp}" android:viewportHeight="{vp}">{b}</vector>\n')
for k,v in I.items(): w("wx_"+k,v)
W="#FFFFFF"
w("ic_notify",f("M10,40 a9,9 0 0 1 1,-17.9 a13,13 0 0 1 25,-1.6 a10,10 0 0 1 1,19.5 z",W)+"".join(s(d,W,3) for d in("M16,45 v5","M25,45 v5","M34,45 v5")),50,24)
def ic(n,d): w(n,s(d,W,2),24,24)
ic("ic_nav_weather","M7,18 a4,4 0 0 1 0,-8 a6,6 0 0 1 11,1.5 a3.3,3.3 0 0 1 -1,6.5 z")
ic("ic_nav_radar","M12,3 a9,9 0 1 0 9,9 M12,7.5 a4.5,4.5 0 1 0 4.5,4.5 M12,12 L19,5")
ic("ic_nav_settings","M4,7 h9 M17,7 h3 M15,5 v4 M4,12 h3 M11,12 h9 M9,10 v4 M4,17 h8 M16,17 h4 M14,15 v4")
ic("ic_refresh","M19,12 a7,7 0 1 1 -2.2,-5 M17,3 v4.2 h-4.2")
ic("ic_play","M8,5 L18,12 L8,19 z"); ic("ic_pause","M8,5 v14 M16,5 v14")
w("ic_launcher_fg",'<group android:translateX="26" android:translateY="26">'+sun(20,19,8)+f(SMALL,"#FFFFFF")+"".join(s(f"M{x},46 l-2,5","#BBDEFB") for x in(23,32,41))+"</group>",108,108)
