import glob,json,sys
from playwright.sync_api import sync_playwright as P
with P() as p:
    ex=[x for x in glob.glob('/opt/pw-browsers/chromium*/**/*',recursive=True) if x.endswith(('/chrome','/headless_shell','/chrome-headless-shell'))][0]
    c=p.chromium.launch(executable_path=ex,args=['--no-proxy-server']).new_context();c.add_init_script(open('js/eps.js',encoding='utf8').read());q=c.new_page()
    for u in(sys.argv[1:] or ('serie','serie?staffel=2&page=2','zahlen','knoepfe','unklar','blog','reiter','start','bloecke','portal','drmfolge','st1','st1/2','st2','st3','st4','st5')):
        q.goto('http://127.0.0.1:8000/'+u);q.wait_for_timeout(3500);r=q.evaluate('window.__dzr||null');print('##',u,q.evaluate('window.__dzerr||""'))
        if r:
            for g in r['groups']:print('  ',g['sure'],g['score'],len(g['items']),[(i['s'],i['e']) for i in g['items']][:12],g['items'][0]['x'][:30],g['items'][0]['u'][-30:] or g['items'][0]['q'][-40:],g['items'][0]['i'][-12:])
            print('   Seiten',[x['n'] for x in r['pages']],'Staffeln',[(x['n'],x['u'][-12:]) for x in r['seasons']],'aktuell',r['cur'],'mehr',r['more'],'Uebersicht',r['over'])
    T='''(ts)=>ts'''
