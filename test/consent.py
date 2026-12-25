import re,json,glob
from playwright.sync_api import sync_playwright as P
J=open('app/src/main/java/com/kerim/dizitv/Js.java',encoding='utf8').read();g=lambda n:json.loads(re.search(n+r'=(".*");',J).group(1))
A='<div class="fc-consent-root"><div class="fc-dialog" role="dialog"><h1>KanalD izninizi istiyor</h1><button class="fc-button fc-cta-manage-options"><p>Seçenekleri yönetin</p></button><button class="fc-button fc-cta-consent"><p>İzin ver</p></button></div></div>'
B='<div role=dialog><button>Seçenekleri yönetin</button><button> İzin ver </button></div>'
C='<button>İzin ver</button><div role=dialog><button>Abone ol</button></div>'
with P() as p:
    ex=[x for x in glob.glob('/opt/pw-browsers/chromium*/**/*',recursive=True) if x.endswith(('/chrome','/headless_shell','/chrome-headless-shell'))][0]
    b=p.chromium.launch(executable_path=ex)
    for n,h in(('Google-Fenster',A),('gleicher Text, andere Klassen',B),('kein Einwilligungsfenster',C)):
        q=b.new_page();q.set_content(h);q.evaluate("window.l=[];document.querySelectorAll('button').forEach(x=>x.onclick=()=>{l.push(x.textContent.trim());(x.closest('[role=dialog]')||x).remove()});0")
        r=[q.evaluate(g('CONSENT')) for _ in range(2)];print(n,r,q.evaluate('l'))
