import json,sys,os
from playwright.sync_api import sync_playwright as P
JS=open('js/kat.js',encoding='utf8').read()
os.makedirs('uit',exist_ok=True);out=open('uit/result.txt','w')
def p(*a):
    s=' '.join(str(x) for x in a);print(s);out.write(s+'\n');out.flush()
UA='Mozilla/5.0 (Linux; Android 14; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36'
L=[l.strip() for l in open('diag/seiten.txt') if l.strip()]
GR='''()=>{const M='img,picture,video,[style*="background-image"]';const r={};document.querySelectorAll('a[href]').forEach(a=>{const i=a.querySelector(M);if(!i)return;const b=i.getBoundingClientRect(),c=a.getBoundingClientRect();let k=a.host.replace(/^www./,'')+a.pathname.split('/').slice(0,-1).join('/').replace(/\\d+/g,'#').slice(0,40)+' | '+(a.className||a.parentElement.className||'').toString().slice(0,40);r[k]=r[k]||{n:0,w:Math.round(b.width),h:Math.round(b.height),aw:Math.round(c.width),ah:Math.round(c.height)};r[k].n++;});return Object.entries(r).sort((a,b)=>b[1].n-a[1].n).slice(0,8)}'''
NIX="window.__dzkv=1;try{HTMLMediaElement.prototype.play=function(){return new Promise(function(){});};}catch(e){}"
V=[('876 frei',876,0,0),('438 frei',438,0,0),('438 ohne iframe',438,1,0),('438 wie App',438,1,1),('876 wie App',876,1,1),('1280 wie App',1280,1,1),('876 ohne iframe',876,1,0),('876 nur Medien zu',876,0,1)]
import re
MED=re.compile(r'\.(m3u8|mpd|mp4|m4v|webm|ts|m4s|mov)([?#]|$)',re.I)
with P() as q:
    b=q.chromium.launch()
    for u in ('https://www.dailymotion.com/video/xc5cveu','https://www.ardmediathek.de/video/3sat-filmkultur/fuer-eine-handvoll-dollar-mit-clint-eastwood/3sat/Y3JpZDovL2JyLmRlL2Jyb2FkY2FzdC8wZjMwY2Nm'):
        for name,w,fr,med in V:
            c=b.new_context(viewport={'width':w,'height':492},user_agent=UA,locale='de-DE',ignore_https_errors=True);g=c.new_page()
            def f(r,fr=fr,med=med,g=g):
                x=r.request
                try:
                    if fr and x.resource_type=='document' and x.frame!=g.main_frame:return r.fulfill(body='',content_type='text/plain')
                    if med and (MED.search(x.url) or x.resource_type=='media'):return r.fulfill(body='',content_type='text/plain')
                    r.continue_()
                except Exception:pass
            g.route('**/*',f)
            if med:g.add_init_script(NIX)
            try:
                g.goto(u,timeout=40000,wait_until='domcontentloaded');g.wait_for_timeout(3000);g.evaluate('window.__dzq=[];window.__dzkv=1;'+JS);g.wait_for_timeout(700);r=g.evaluate('window.__dzkr');n0=len(r['list']) if r else 0
                g.evaluate('__dzkat.durch()');g.wait_for_timeout(10500);r=g.evaluate('window.__dzkr');n1=len(r['list']) if r else 0
                g.evaluate('__dzkat.durch()');g.wait_for_timeout(8000);r=g.evaluate('window.__dzkr');p(u[12:30],name,'sofort',n0,'durch',n1,'nochmal',len(r['list']),'mehr',bool(r['more']),'Hoehe',g.evaluate('document.documentElement.scrollHeight'),'Links',g.evaluate("document.querySelectorAll('a[href*=\"/video/\"]').length"))
                g.evaluate('scrollTo(0,0)');g.screenshot(path='uit/%s_%s.jpg'%('dm' if 'daily' in u else 'ard',name.replace(' ','_')),type='jpeg',quality=50)
            except Exception as e:p(u[12:30],name,'AUSNAHME',str(e)[:150])
            c.close()
