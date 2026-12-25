import glob,json
from playwright.sync_api import sync_playwright as P
with P() as p:
    ex=[x for x in glob.glob('/opt/pw-browsers/chromium*/**/*',recursive=True) if x.endswith(('/chrome','/headless_shell','/chrome-headless-shell'))][0]
    c=p.chromium.launch(executable_path=ex,args=['--no-proxy-server']).new_context(viewport={'width':900,'height':500})
    for u,m in(('kat/suche',1),('kat/suche?page=2',0),('kat/endlos',1),('kat/knopf',1),('kat/serien',0),('kat/film?id=1',0),('serie',0),('leer',0)):
        g=c.new_page();g.add_init_script('window.__dzq=[];'+open('js/kat.js',encoding='utf8').read());g.goto('http://127.0.0.1:8000/'+u);g.wait_for_timeout(1500);r=g.evaluate('window.__dzkr');L=r['list']
        print('##',u,len(L),'weiter',r['next'][-20:],'mehr',bool(r['more']),g.evaluate('window.__dzkerr||""'));[print('   ',x['t'],'|',x['d'],'|',x['i'][-14:],'|',(x['u'] or x['q'])[-28:]) for x in L[:2]+L[-1:]]
        for k in range(3 if m else 0):
            g.evaluate('__dzkat.mehr(%s)'%json.dumps({'q':r['more']}));g.wait_for_timeout(2200);r=g.evaluate('window.__dzkr');print('    nach Nachladen',len(r['list']))
        g.close()
