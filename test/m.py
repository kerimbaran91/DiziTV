import re,json,glob
from playwright.sync_api import sync_playwright as P
J=open('app/src/main/java/com/kerim/dizitv/Js.java',encoding='utf8').read();g=lambda n:json.loads(re.search(n+r'=(".*");',J).group(1))
def page(a,b,nx,s):return '<meta property="og:image" content="https://i/x.jpg"><title>K</title><span>%d.Sezon</span>'%s+''.join('<a href="/kucuk-aga/bolumler/%d-bolum"><figure><img src="data:x" data-src="//image.kanald.com.tr/i/%d.jpg?a=1&amp;b=2"><time>01:30:00</time><h3>%d.Bölüm</h3></figure></a>'%(i,i,i) for i in range(a,b,-1))+'<a href="/baska/bolumler/1"><time>1</time><h3>1.Bölüm</h3></a>'+(''.join('<li><a href="?page=%d&activeSeasonNumber=%d">%d</a></li>'%(k,s,k) for k in range(1,nx+1)))
with P() as p:
    ex=[x for x in glob.glob('/opt/pw-browsers/chromium*/**/*',recursive=True) if x.endswith(('/chrome','/headless_shell','/chrome-headless-shell'))][0]
    q=p.chromium.launch(executable_path=ex).new_page();q.route('**/*',lambda r:r.fulfill(content_type='text/html; charset=utf-8',body=page(50,20,2,2) if 'page=1' in r.request.url else page(20,0,2,2)) if 'bolumler' in r.request.url else r.abort())
    for k in(1,2):
        q.goto('https://www.kanald.com.tr/kucuk-aga/bolumler?page=%d&activeSeasonNumber=2'%k);o=json.loads(q.evaluate(g('LIST').replace('__P__',str(k)).replace('__S__','kucuk-aga')));print(len(o['e']),o['e'][0],'naechste',o['n'],'staffeln',o['s'],o['l'],o['r'])
    q.set_content('<div aria-label="Video Player"><video></video></div>');q.evaluate(g('MUTE'));print(q.evaluate("(()=>{var v=document.querySelector('video');v.play().catch(()=>{});return v.muted})()"),q.evaluate(g('PLAY')))
