import json,sys,os
from playwright.sync_api import sync_playwright as P
JS=open('js/kat.js',encoding='utf8').read()
os.makedirs('uit',exist_ok=True);out=open('uit/result.txt','w')
def p(*a):
    s=' '.join(str(x) for x in a);print(s);out.write(s+'\n');out.flush()
UA='Mozilla/5.0 (Linux; Android 14; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36'
L=[l.strip() for l in open('diag/seiten.txt') if l.strip()]
GR='''()=>{const M='img,picture,video,[style*="background-image"]';const r={};document.querySelectorAll('a[href]').forEach(a=>{const i=a.querySelector(M);if(!i)return;const b=i.getBoundingClientRect(),c=a.getBoundingClientRect();let k=a.host.replace(/^www./,'')+a.pathname.split('/').slice(0,-1).join('/').replace(/\\d+/g,'#').slice(0,40)+' | '+(a.className||a.parentElement.className||'').toString().slice(0,40);r[k]=r[k]||{n:0,w:Math.round(b.width),h:Math.round(b.height),aw:Math.round(c.width),ah:Math.round(c.height)};r[k].n++;});return Object.entries(r).sort((a,b)=>b[1].n-a[1].n).slice(0,8)}'''
with P() as q:
    b=q.chromium.launch();
    for n,u in enumerate(L):
        for groesse in ((876,492),):
            c=b.new_context(viewport={'width':groesse[0],'height':groesse[1]},user_agent=UA,locale='de-DE',ignore_https_errors=True);g=c.new_page()
            try:
                if u.startswith('KLICK '):
                    g.goto(u[6:],timeout=40000,wait_until='domcontentloaded');g.wait_for_timeout(5000);g.evaluate('window.__dzq=[];'+JS);g.wait_for_timeout(1500);r=g.evaluate('window.__dzkr');l=[x for x in r['list'] if x['u']] if r else []
                    if not l:p('##',u,'keine Kacheln');continue
                    v=[x for x in l if x['d']] or l;ziel=v[min(2,len(v)-1)]['u']
                else:ziel=u
                g=c.new_page();g.goto(ziel,timeout=40000,wait_until='domcontentloaded');p('##',n,ziel[:140]);g.wait_for_timeout(2500);g.evaluate('window.__dzq=[];window.__dzkv=1;'+JS);g.wait_for_timeout(800);r=g.evaluate('window.__dzkr');p('  sofort',len(r['list']) if r else None)
                for k in range(4):
                    g.evaluate('__dzkat.mehr({})');g.wait_for_timeout(3000);r=g.evaluate('window.__dzkr');p('  gerollt',k+1,len(r['list']) if r else None,'mehr',bool(r and r['more']))
                p('  Fehler',g.evaluate('window.__dzkerr||""')[:300]);
                for x in r['list'][:4]:p('   -',x['t'][:60],'|',x['d'],'|',x['u'][-60:])
                for k,x in g.evaluate(GR):p('   *',x,k)
                g.evaluate('scrollTo(0,0)');g.screenshot(path='uit/%02d.jpg'%n,type='jpeg',quality=60,full_page=True,clip={'x':0,'y':0,'width':876,'height':3000})
            except Exception as e:p('  AUSNAHME',str(e)[:200])
            c.close()
