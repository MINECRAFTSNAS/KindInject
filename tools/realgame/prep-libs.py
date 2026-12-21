#!/usr/bin/env python3
# Downloads the libraries of a vanilla version json (Linux, arm64 LWJGL3 natives) for tools/realgame.
# usage: prep-libs.py <version> <mc-dir with VERSION.json> <out-dir>
import json,os,sys,urllib.request,hashlib
MC=sys.argv[2]; OUT=sys.argv[3]
v=sys.argv[1]
d=json.load(open(f'{MC}/{v}.json'))
lib=f'{OUT}/{v}/libraries'; os.makedirs(lib,exist_ok=True)
cp=[]
def get(url,path):
    if os.path.exists(path): return path
    os.makedirs(os.path.dirname(path),exist_ok=True)
    try:
        urllib.request.urlretrieve(url,path); return path
    except Exception as e:
        print('FAIL',url,e); return None
def allowed(l):
    r=l.get('rules')
    if not r: return True
    ok=False
    for x in r:
        if 'os' in x:
            if x['os'].get('name')=='linux': ok = x['action']=='allow'
        else: ok = x['action']=='allow'
    return ok
natives=[]
for l in d['libraries']:
    if not allowed(l): continue
    a=l.get('downloads',{}).get('artifact')
    n=l['name']
    if a:
        p=os.path.join(lib,a['path'])
        url=a['url']
        if n.endswith(':natives-linux') and 'lwjgl' in n:
            url=url.replace('natives-linux.jar','natives-linux-arm64.jar').replace('libraries.minecraft.net','repo1.maven.org/maven2')
            p=p.replace('natives-linux.jar','natives-linux-arm64.jar')
            natives.append(get(url,p)); continue
        if ':natives-' in n: continue
        if get(url,p): cp.append(p)
    c=l.get('downloads',{}).get('classifiers',{}).get('natives-linux')
    if c: natives.append(get(c['url'],os.path.join(lib,c['path'])))
open(f'{OUT}/{v}/cp.txt','w').write(':'.join(cp))
open(f'{OUT}/{v}/natives.txt','w').write('\n'.join(x for x in natives if x))
print(len(cp),'libs',len(natives),'natives')
