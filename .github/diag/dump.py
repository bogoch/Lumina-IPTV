import gzip, json, urllib.request, datetime
UA={'User-Agent':'Mozilla/5.0'}
def get(u):
    r=urllib.request.urlopen(urllib.request.Request(u,headers=UA),timeout=60).read()
    if r[:2]==b'\x1f\x8b': r=gzip.decompress(r)
    return json.loads(r)
for slug in ["uefa.europa.conf","uefa.conference"]:
    try:
        j=get(f"https://site.api.espn.com/apis/site/v2/sports/soccer/{slug}/scoreboard?dates=20261210")
        print("CONF",slug,len(j.get('events',[])),[e['name'] for e in j['events']][:5])
    except Exception as e: print("CONF ERR",slug,e)
j=get("https://site.api.espn.com/apis/site/v2/sports/soccer/uefa.europa/scoreboard?dates=20261210")
ev=[e for e in j['events'] if 'Juventus' in e['name']][0]
c=ev['competitions'][0]
for x in c['competitors']:
    t=x['team']; print("TEAM",x['homeAway'],{k:t.get(k) for k in ['name','shortDisplayName','displayName','abbreviation','color','alternateColor','location']})
print("STATUS",json.dumps(c['status'])[:400])
s=get(f"https://site.api.espn.com/apis/site/v2/sports/soccer/uefa.europa/summary?event={ev['id']}")
print("KEYS",list(s.keys()))
for k in s.get('keyEvents',[]):
    print("KE",json.dumps({a:k.get(a) for a in ['type','clock','team','text','shortText','scoringPlay','participants']},ensure_ascii=False)[:700])
for r in s.get('rosters',[]):
    print("ROSTER",r.get('homeAway'),r.get('formation'),r['team'].get('displayName'))
    for p in r.get('roster',[])[:20]:
        print("  P",json.dumps({a:p.get(a) for a in ['starter','jersey','formationPlace','subbedIn','subbedOut','position']},ensure_ascii=False)[:300], p['athlete'].get('displayName'), p['athlete'].get('shortName'), json.dumps(p.get('plays',[]))[:200])
for t in s.get('boxscore',{}).get('teams',[]):
    print("STATS",t.get('homeAway'),[(x['name'],x.get('label'),x.get('displayValue')) for x in t.get('statistics',[])])
print("HEADER", json.dumps(s.get('header',{}).get('competitions',[{}])[0].get('status'))[:300])
