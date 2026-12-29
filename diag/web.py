"""Probe fuer die Intro-Erkennung: Ton-Abdruecke mehrerer Folgen (nur Kennzahlen, kein Ton wird abgelegt)."""
import os,re,time,subprocess,numpy as np
from playwright.sync_api import sync_playwright as P
os.makedirs('uit',exist_ok=True);out=open('uit/result.txt','w')
def p(*a):
    s=' '.join(str(x) for x in a);print(s,flush=True);out.write(s+'\n');out.flush()
UA='Mozilla/5.0 (Linux; Android 14; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36'
SR=12000;N=4096;HOP=600
E=np.geomspace(300,3000,34)
def abdruck(x):
    w=np.hanning(N);f=np.fft.rfftfreq(N,1/SR);idx=[np.where((f>=E[i])&(f<E[i+1]))[0] for i in range(33)];n=(len(x)-N)//HOP;en=np.zeros((n,33))
    for i in range(n):
        s=np.abs(np.fft.rfft(x[i*HOP:i*HOP+N]*w))**2
        for b in range(33):en[i,b]=s[idx[b]].sum()
    d=en[:,:-1]-en[:,1:];d2=np.zeros_like(d);d2[2:]=d[2:]-d[:-2]
    bits=(d2>0).astype(np.uint32);return (bits<<np.arange(32,dtype=np.uint32)).sum(1).astype(np.uint32),en.sum(1)
MED=re.compile(r'\.(m3u8|mp4)([?#]|$)',re.I)
with P() as q:
    b=q.chromium.launch(args=['--autoplay-policy=no-user-gesture-required']);c=b.new_context(user_agent=UA,locale='tr-TR',viewport={'width':1280,'height':720});t0=time.time()
    for slug in ('kavak-yelleri',):
        if time.time()-t0>950:break
        g=c.new_page()
        try:
            g.goto('https://www.kanald.com.tr/%s/bolumler'%slug,timeout=40000,wait_until='domcontentloaded');g.wait_for_timeout(2500);h=g.evaluate("[...document.querySelectorAll('a[href]')].map(a=>a.href)")
        except Exception as e:p(slug,'Fehler',str(e)[:100]);continue
        l={}
        for u in h:
            m=re.search(r'/%s/bolumler/.*?(\d+)-bolum'%slug,u)
            if m and 'fragman' not in u:l[int(m[1])]=u
        g.close();k=sorted(l);p('==',slug,'Folgen',k[:60]);wahl=range(1,9);g=c.new_page();g.goto('https://www.kanald.com.tr/kavak-yelleri/bolumler?page=1&activeSeasonNumber=1',timeout=40000,wait_until='domcontentloaded');g.wait_for_timeout(2500);h=g.evaluate("[...document.querySelectorAll('a[href]')].filter(a=>a.querySelector('time')).map(a=>a.href)");g.goto('https://www.kanald.com.tr/kavak-yelleri/bolumler?page=2&activeSeasonNumber=1',timeout=40000,wait_until='domcontentloaded');g.wait_for_timeout(2500);h+=g.evaluate("[...document.querySelectorAll('a[href]')].filter(a=>a.querySelector('time')).map(a=>a.href)");g.close();p(h[:40]);l={int(re.search(r'(\d+)-bolum',u)[1]):u for u in h if re.search(r'(\d+)-bolum',u)};wahl=[i for i in sorted(l) if i<9][:6];p('gefunden',len(h),sorted(l)[:12])
        for nr in wahl:
            if time.time()-t0>900:break
            g=c.new_page();f=[]
            g.on('request',lambda r:f.append(r.url) if MED.search(r.url) else None)
            try:
                t=time.time();g.goto(l[nr],timeout=40000,wait_until='domcontentloaded')
                for i in range(24):
                    g.wait_for_timeout(500)
                    if i in(3,9):
                        for fr in g.frames:
                            try:fr.evaluate("()=>{[...document.querySelectorAll('button,a,div[role=button]')].forEach(x=>{if(/^(kabul|izin ver|t[üu]m[üu]n[üu] kabul|accept)/i.test((x.innerText||'').trim()))x.click()});let v=document.querySelector('video');if(v)v.play()}")
                            except Exception:pass
                    if any('m3u8' in u for u in f) and i>6:break
                html=g.content();f+=re.findall(r'https?:[^"\'\s<>]+?\.(?:m3u8|mp4)[^"\'\s<>]*',html.replace('\\/','/'))
            except Exception as e:p(nr,'Fehler',str(e)[:80]);g.close();continue
            g.close();f=[u for u in dict.fromkeys(f) if 'ads' not in u.lower() and 'fragman' not in u];f.sort(key=lambda u:'m3u8' not in u);ts=time.time()-t;ok=False
            for u in f[:4]:
                t=time.time();r=subprocess.run(['timeout','200','ffmpeg','-loglevel','error','-user_agent',UA,'-headers','Referer: https://www.kanald.com.tr/\r\n','-i',u,'-map','0:a:0','-t','900','-ac','1','-ar',str(SR),'-f','s16le','-'],capture_output=True);x=np.frombuffer(r.stdout[:len(r.stdout)//2*2],np.int16).astype(np.float32)
                if len(x)<SR*120:p(nr,'kurz',len(x)//SR,re.sub(r'\?.*','',u)[-70:],r.stderr[-90:]);continue
                a,e=abdruck(x);subprocess.run(['timeout','90','ffmpeg','-y','-loglevel','error','-user_agent',UA,'-headers','Referer: https://www.kanald.com.tr/\r\n','-i',u,'-t','36','-vf','fps=1,scale=200:-1,tile=6x6','-frames:v','1','uit/b%d.jpg'%nr]);np.savez_compressed('uit/%s-%d.npz'%(slug,nr),a=a,e=e.astype(np.float32));p(nr,'ok',len(x)//SR,'s  suchen %.0f s laden %.0f s'%(ts,time.time()-t),re.sub(r'\?.*','',u)[-60:]);ok=True;break
            if not ok:p(nr,'nichts',len(f))
