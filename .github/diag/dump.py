import gzip, io, json, sys, urllib.request, datetime, re
import xml.etree.ElementTree as ET
UA={'User-Agent':'Mozilla/5.0'}
def get(u):
    r=urllib.request.urlopen(urllib.request.Request(u,headers=UA),timeout=60).read()
    if r[:2]==b'\x1f\x8b': r=gzip.decompress(r)
    return r
now=datetime.datetime.now(datetime.timezone.utc)
print("NOW",now)
for slug in ["isr.1","uefa.champions","uefa.europa","uefa.europa.conference","eng.1","esp.1","ita.1","ger.1","fra.1"]:
  for d in [0,1]:
    ds=(now+datetime.timedelta(days=d)).strftime('%Y%m%d')
    try:
      j=json.loads(get(f"https://site.api.espn.com/apis/site/v2/sports/soccer/{slug}/scoreboard?dates={ds}"))
    except Exception as e: print("ESPN ERR",slug,e); continue
    for ev in j.get('events',[]):
      c=ev['competitions'][0]; t=[(x['homeAway'],x['team'].get('shortDisplayName'),x['team'].get('displayName'),x['team'].get('abbreviation')) for x in c['competitors']]
      print("FX",slug,ds,ev['date'],ev['status']['type']['state'],t,[n for b in c.get('broadcasts',[]) for n in b.get('names',[])])
# one summary sample for structure
srcs=["https://epgshare01.online/epgshare01/epg_ripper_IL1.xml.gz","https://iptv-epg.org/files/epg-il.xml.gz","https://www.open-epg.com/files/israel.xml.gz","https://epg.pw/xmltv/epg_IL.xml.gz","https://dor2500.github.io/israel-tv-plus/epg.xml"]
def pt(s):
    return datetime.datetime.strptime(s[:20].strip(),'%Y%m%d%H%M%S %z')
for u in srcs:
  print("=== EPG",u)
  try: root=ET.fromstring(get(u))
  except Exception as e: print("ERR",e); continue
  names={c.get('id'):[d.text for d in c.findall('display-name')] for c in root.findall('channel')}
  sport={k for k,v in names.items() if re.search(r'sport|ספורט|one|וואן|5|charlton|eurosport',(k+' '+' '.join(x or '' for x in v)),re.I)}
  print("SPORT CHANNELS",[(k,names[k]) for k in sorted(sport)][:80])
  for p in root.findall('programme'):
    ch=p.get('channel')
    if ch not in sport: continue
    try: s=pt(p.get('start')); e=pt(p.get('stop'))
    except: continue
    if e < now-datetime.timedelta(hours=2) or s > now+datetime.timedelta(hours=30): continue
    t=(p.findtext('title') or ''); de=(p.findtext('desc') or '')[:160]
    print("P",ch,s.strftime('%d %H:%M'),e.strftime('%H:%M'),'|',t,'|',de.replace('\n',' '))
