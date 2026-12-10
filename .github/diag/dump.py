import gzip, json, urllib.request
UA={'User-Agent':'Mozilla/5.0'}
def get(u):
    r=urllib.request.urlopen(urllib.request.Request(u,headers=UA),timeout=60).read()
    if r[:2]==b'\x1f\x8b': r=gzip.decompress(r)
    return json.loads(r)
def shape(o,d=0,maxd=4):
    if d>maxd: return '...'
    if isinstance(o,dict): return {k:shape(v,d+1,maxd) for k,v in list(o.items())[:25]}
    if isinstance(o,list): return [len(o), shape(o[0],d+1,maxd)] if o else []
    return repr(o)[:60]
for slug,date in [("uefa.europa","20261210"),("eng.1","20261206")]:
    j=get(f"https://site.api.espn.com/apis/site/v2/sports/soccer/{slug}/scoreboard?dates={date}")
    ev=j['events'][0]
    print("EVENT",slug,ev['name'],ev['id'])
    s=get(f"https://site.api.espn.com/apis/site/v2/sports/soccer/{slug}/summary?event={ev['id']}")
    print("KEYS",list(s.keys()))
    for k in ['standings','headToHeadGames','lastFiveGames','commentary','plays','gameInfo']:
        if k in s: print("SHAPE",k,json.dumps(shape(s[k]),ensure_ascii=False)[:2500])
    com=s.get('commentary',[])
    shots=[c for c in com if 'play' in c and c['play'].get('type',{}).get('type','') in ('shot-on-target','shot-off-target','shot-blocked','goal','shot-hit-woodwork','attempt-saved','attempt-missed','attempt-blocked')]
    print("COMMENTARY",len(com),"types",sorted({c.get('play',{}).get('type',{}).get('type','') for c in com}))
    for c in com[:3]+shots[:4]: print("C",json.dumps(c,ensure_ascii=False)[:900])
