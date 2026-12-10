import gzip, json, urllib.request
UA={'User-Agent':'Mozilla/5.0'}
def get(u):
    r=urllib.request.urlopen(urllib.request.Request(u,headers=UA),timeout=60).read()
    if r[:2]==b'\x1f\x8b': r=gzip.decompress(r)
    return json.loads(r)
for slug,eid in [("uefa.europa","401915511"),("eng.1","401879212")]:
    s=get(f"https://site.api.espn.com/apis/site/v2/sports/soccer/{slug}/summary?event={eid}")
    e=s['standings']['groups'][0]['standings']['entries']
    print("ENTRY",json.dumps(e[0],ensure_ascii=False)[:2500])
    print("NOTE",json.dumps(e[0].get('note')))
    print("SEASONSERIES",json.dumps(s.get('seasonseries'),ensure_ascii=False)[:2500])
    for k in ['headToHeadGames','h2h']:
        print(k, k in s)
    corner=[c for c in s['commentary'] if c.get('play',{}).get('type',{}).get('type')=='corner-awarded'][:1]
    print("CORNER",json.dumps(corner,ensure_ascii=False)[:600])
    goal=[c for c in s['commentary'] if c.get('play',{}).get('type',{}).get('type','').startswith('goal')][:1]
    print("GOAL",json.dumps(goal,ensure_ascii=False)[:900])
    print("TEAMNAMES",[ (c['team']['displayName'],c['team'].get('id')) for c in s['header']['competitions'][0]['competitors']])
