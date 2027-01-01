"""Builds assets/map.json from Natural Earth (public domain), in DWD radar grid km. usage: make_map.py <ne_dir> <out>"""
import json,sys
from pyproj import Transformer
P="+proj=stere +lat_0=90 +lat_ts=60 +lon_0=10 +a=6378137 +b=6356752.3142451802 +no_defs +x_0=543196.83521776402 +y_0=3622588.8619310018"
T=Transformer.from_crs(4326,P)
def xy(lon,lat):
    x,y=T.transform(lat,lon); return x/1000,-y/1000
def near(c): return -3<=c[0]<=24 and 43<=c[1]<=59
def lines(f,keep=lambda p:True):
    out=[]
    for ft in json.load(open(f"{sys.argv[1]}/{f}.geojson"))["features"]:
        g=ft["geometry"]
        if not g or not keep(ft["properties"]): continue
        cs=g["coordinates"]
        if g["type"]=="LineString": cs=[cs]
        if g["type"]=="Polygon": cs=cs
        if g["type"]=="MultiPolygon": cs=[r for p in cs for r in p]
        for l in cs:
            cur=[]
            def flush():
                if len(cur)>1: out.append([round(v,1) for p in cur for v in p])
            for c in l:
                p=xy(*c[:2]) if near(c) else None
                if p and -60<p[0]<1160 and -60<p[1]<1260:
                    if not cur or c is l[-1] or abs(p[0]-cur[-1][0])+abs(p[1]-cur[-1][1])>0.9: cur.append(p)
                else: flush(); cur=[]
            flush()
    return out
pl=[]
for ft in json.load(open(f"{sys.argv[1]}/ne_10m_populated_places.geojson"))["features"]:
    p=ft["properties"]; lon,lat=ft["geometry"]["coordinates"][:2]
    if near((lon,lat)):
        x,y=xy(lon,lat)
        if 0<x<1100 and 0<y<1200: pl.append(dict(n=p.get("NAME_DE") or p["NAME"],e=p["NAME"],x=round(x,1),y=round(y,1),lat=round(lat,4),lon=round(lon,4),pop=p["POP_MAX"],c=p["ADM0_A3"]))
pl.sort(key=lambda c:(c["c"]!="DEU",-c["pop"]))
o=dict(states=lines("ne_10m_admin_1_states_provinces_lines",lambda p:p.get("ADM0_A3") in("DEU",)or p.get("adm0_a3")=="DEU"),
 borders=lines("ne_10m_admin_0_boundary_lines_land")+lines("ne_10m_coastline"),
 lakes=lines("ne_10m_lakes",lambda p:(p.get("scalerank")or 0)<=6),places=pl)
json.dump(o,open(sys.argv[2],"w"),ensure_ascii=False,separators=(",",":"))
print({k:len(v) for k,v in o.items()}, sum(c["c"]=="DEU" for c in pl))
for n,la,lo in[("Berlin",52.52,13.405),("Muenchen",48.137,11.575),("Kiel",54.32,10.13)]: print(n,xy(lo,la))
