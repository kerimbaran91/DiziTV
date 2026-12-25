import re,json,glob
from playwright.sync_api import sync_playwright as P
J=open('app/src/main/java/com/kerim/dizitv/Js.java',encoding='utf8').read();s=json.loads(re.search(r'PLAY=(".*");',J).group(1)).replace('__N__','1')
with P() as p:
    ex=[x for x in glob.glob('/opt/pw-browsers/chromium*/**/*',recursive=True) if x.endswith(('/chrome','/headless_shell','/chrome-headless-shell'))][0]
    q=p.chromium.launch(executable_path=ex).new_page();q.set_content('<p>x</p><div style="position:fixed;inset:0">Wir verwenden Cookies, bitte zustimmen</div>');q.evaluate(s);q.wait_for_timeout(1500);print(q.evaluate(s))
