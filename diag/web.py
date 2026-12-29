import os,re,subprocess,time
from playwright.sync_api import sync_playwright as P
os.makedirs('uit',exist_ok=True);out=open('uit/result.txt','w')
def p(*a):
    s=' '.join(str(x) for x in a);print(s,flush=True);out.write(s+'\n');out.flush()
UA='Mozilla/5.0 (Linux; Android 14; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36';t0=time.time()
with P() as q:
    b=q.chromium.launch(args=['--autoplay-policy=no-user-gesture-required']);c=b.new_context(user_agent=UA,locale='tr-TR')
    for nr in (8,10,13,18,25,35,45,57,65,80,100,120,145,160):
        if time.time()-t0>800:break
        g=c.new_page();f=[];g.on('request',lambda r:f.append(r.url) if '.m3u8' in r.url else None)
        try:
            r=g.goto('https://www.kanald.com.tr/kavakyelleri/bolumler/%d-bolum'%nr,timeout=30000,wait_until='domcontentloaded')
            for i in range(16):
                g.wait_for_timeout(500)
                if f and i>4:break
            f+=re.findall(r'https?:[^"\'\s<>]+?\.m3u8[^"\'\s<>]*',g.content().replace('\\/','/'))
        except Exception as e:p(nr,str(e)[:80])
        g.close()
        if not f:p(nr,'nichts');continue
        t=time.time();subprocess.run(['timeout','100','ffmpeg','-y','-loglevel','error','-user_agent',UA,'-headers','Referer: https://www.kanald.com.tr/\r\n','-skip_frame','nokey','-i',f[0],'-t','420','-an','-vf','fps=1/12,scale=300:-1,tile=6x6','-frames:v','1','uit/o%d.jpg'%nr]);p(nr,'%.0f s'%(time.time()-t),os.path.exists('uit/o%d.jpg'%nr))
