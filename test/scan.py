import glob,json
from playwright.sync_api import sync_playwright as P
with P() as p:
    ex=[x for x in glob.glob('/opt/pw-browsers/chromium*/**/*',recursive=True) if x.endswith(('/chrome','/headless_shell','/chrome-headless-shell'))][0]
    b=p.chromium.launch(executable_path=ex,args=['--autoplay-policy=no-user-gesture-required','--no-proxy-server']);c=b.new_context();c.add_init_script(open('js/scan.js',encoding='utf8').read());q=c.new_page();q.goto('http://127.0.0.1:8000/');q.wait_for_timeout(7000)
    for f in q.frames:
        print('##',f.url)
        for o in f.evaluate('__dzq'):print('  ',{k:v for k,v in o.items() if k!='f' and v})
