# Reagiert die Seite auf volumechange mit "Ton an", entsteht dann eine Endlosschleife?
import re,json,glob
from playwright.sync_api import sync_playwright as P
J=open('app/src/main/java/com/kerim/dizitv/Js.java',encoding='utf8').read();g=lambda n:json.loads(re.search(n+r'=(".*");',J).group(1))
with P() as p:
    ex=[x for x in glob.glob('/opt/pw-browsers/chromium*/**/*',recursive=True) if x.endswith(('/chrome','/headless_shell','/chrome-headless-shell'))][0]
    q=p.chromium.launch(executable_path=ex).new_page();q.set_content('<div aria-label="video player"><video></video></div>')
    q.evaluate(g('MUTE'));q.evaluate("window.n=0;var v=document.querySelector('video');v.addEventListener('volumechange',function(){n++;if(v.muted)v.muted=false;});v.muted=true;")
    q.wait_for_timeout(2000);print('volumechange in 2 s:',q.evaluate('n'))
