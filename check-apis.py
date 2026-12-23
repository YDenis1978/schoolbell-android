#!/usr/bin/env python3
"""Read-only API compatibility gate. Exit 1 if any school cannot be used."""
import json,sys,urllib.request,urllib.parse,datetime
from pathlib import Path
from zoneinfo import ZoneInfo
class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,*args,**kwargs): return None
opener=urllib.request.build_opener(NoRedirect())
def get(url):
    with opener.open(urllib.request.Request(url,headers={'Accept':'application/json'}),timeout=15) as r:
        assert r.status==200 and r.headers.get_content_type()=='application/json'
        raw=r.read(2*1024*1024+1);assert len(raw)<=2*1024*1024
        return json.loads(raw)
def hm(s):
    v=datetime.datetime.strptime(s,'%H:%M');return v.hour*60+v.minute
failed=False
for s in json.loads(Path(__file__).with_name('schools.json').read_text()):
    host=s['host'];base='https://'+host;date=datetime.datetime.now(ZoneInfo(s['timezone'])).date().isoformat()
    for kind in ('schedule','mobile'):
        try:
            d=get(base+'/api/'+kind+'.php'+('?date='+date if kind=='schedule' else ''))
            if kind=='schedule':
                assert d['version']=='1.0' and d['date']==date and d['timezone']==s['timezone']
                assert isinstance(d['school'],str) and d['school'] and isinstance(d['school_day'],bool)
                assert isinstance(d['lessons'],list) and d['school_day']==bool(d['lessons'])
                for l in d['lessons']: assert l['number']>0 and hm(l['start'])<hm(l['end'])
            else:
                assert d['api']['version']=='1.0' and d['api']['source_site'].rstrip('/')==base
                assert d['school']['timezone']['name']==s['timezone'] and d['school']['name']
                assert isinstance(d['server_time']['timestamp'],int) and isinstance(d['schedule_last_modified']['timestamp'],int)
                sounds=d['sounds']['files']
                for key,name in [('main_start','start'),('main_end','end'),('pre','warning')]:
                    assert sounds[key]['url']==base+'/sounds/'+name+'.mp3' and 0<sounds[key]['size_bytes']<=5*1024*1024
                for day in ('monday','tuesday','wednesday','thursday','friday','saturday','sunday'):
                    x=d['days'][day];assert x['lessons_count']==len(x['lessons']) and x['is_school_day']==bool(x['lessons'])
                    for l in x['lessons']: assert l['number']>0 and hm(l['end'])-hm(l['start'])==l['duration_min']>0
                    for b in x['breaks']: assert hm(b['end'])-hm(b['start'])==b['duration_min']>=0
                    for b in x['bells']: assert b['sound'] in ('start','end','warning') and b['sound_url']==base+'/sounds/'+b['sound']+'.mp3'
            print(host,kind,'PASS',flush=True)
        except Exception as e:
            failed=True;print(host,kind,'FAIL',repr(e),flush=True)
sys.exit(int(failed))
