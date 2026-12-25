import re,json,glob
from playwright.sync_api import sync_playwright as P
J=open('app/src/main/java/com/kerim/dizitv/Js.java',encoding='utf8').read();s=json.loads(re.search(r'PLAY=(".*");',J).group(1))
with P() as p:
    ex=[x for x in glob.glob('/opt/pw-browsers/chromium*/**/*',recursive=True) if x.endswith(('/chrome','/headless_shell','/chrome-headless-shell'))][0]
    b=p.chromium.launch(executable_path=ex)
    for w,h in((400,780),(780,360),(960,540)):
        q=b.new_page(viewport={'width':w,'height':h});q.set_content('<div style="height:280px"></div><div role=region aria-label="Video Player" style="width:100%;aspect-ratio:16/9;position:relative"><video></video><button id=B style="position:absolute;left:40%;top:40%">x</button><div><button id=C>pip</button></div></div><div style="height:900px"></div><nav style="position:fixed;bottom:0;left:0;right:0;height:88px;background:#000"></nav>')
        q.evaluate("window.n=0;window.pip=0;B.onclick=()=>{n++;B.style.display='none'};C.onclick=()=>pip++;0")
        a=json.loads(q.evaluate(s.replace('__N__','1')));c=json.loads(q.evaluate(s.replace('__N__','2')));print(w,h,'Knopf gedrueckt:',q.evaluate('n'),'falscher Knopf:',q.evaluate('pip'),a['c'],c['c'])
