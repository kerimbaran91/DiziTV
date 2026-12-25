# Alle Player-Bauarten im echten Chromium; dieses Skript spielt die App: es fuehrt gemeldete Beruehrungen aus.
import glob,json,sys,time
from playwright.sync_api import sync_playwright as P
sys.path.insert(0,'testseite');import serien
with P() as p:
    ex=[x for x in glob.glob('/opt/pw-browsers/chromium*/**/*',recursive=True) if x.endswith(('/chrome','/headless_shell','/chrome-headless-shell'))][0]
    c=p.chromium.launch(executable_path=ex,args=['--no-proxy-server','--autoplay-policy=no-user-gesture-required']).new_context(viewport={'width':900,'height':500})
    for k in serien.BAU:
        g=c.new_page();L=[];t0=time.time()
        def m(s,x):
            o=json.loads(x);o['z']=round((time.time()-t0)*1000);L.append(o)
        g.expose_binding('__m',m);g.add_init_script('window.dzv={postMessage:x=>window.__m(x),addEventListener(){}};'+open('js/scan.js',encoding='utf8').read())
        g.goto('http://127.0.0.1:8000/bauf/'+k,wait_until='commit');hit=None;n=0;i=0
        while time.time()-t0<18 and not hit:
            g.wait_for_timeout(30)
            while i<len(L):
                o=L[i];i+=1
                if o['t']=='tap':n+=1;g.mouse.click(o['x']*900,o['y']*500)
                if o['t'] in('el','net') and ('lang' in o.get('u','') or 'strom' in o.get('u','') or 'x.m3u8' in o.get('u','')) or k in('nurseite','worker','einmal','stumm','stummklick','werbungdann') and o['t']=='el' and o.get('pl'):hit=o;break
        print('%-12s'%k,(hit['z'],hit['t'],hit['u'][-22:],'Text' if hit.get('b') else '') if hit else 'NICHT GEFUNDEN','Beruehrungen',n,'' if hit else [(o['t'],o.get('u','')[-20:]) for o in L][-6:]);g.close()
