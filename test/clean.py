import glob
from playwright.sync_api import sync_playwright as P
with P() as p:
    ex=[x for x in glob.glob('/opt/pw-browsers/chromium*/**/*',recursive=True) if x.endswith(('/chrome','/headless_shell','/chrome-headless-shell'))][0]
    b=p.chromium.launch(executable_path=ex,args=['--no-proxy-server']);c=b.new_context();c.add_init_script(open('js/clean.js').read().replace('__CSS__','".banner{display:none!important}"'));q=c.new_page()
    q.goto('http://127.0.0.1:8000/werbung',wait_until='commit');q.wait_for_timeout(1500);print('Flaeche weg:',q.evaluate("getComputedStyle(u).display"),'| Inhalt da:',q.evaluate("getComputedStyle(d).display"),'| oben liegt:',q.evaluate("document.elementFromPoint(300,300).id"))
    q.goto('http://127.0.0.1:8000/klick');q.wait_for_timeout(1000);print('Klickseite unveraendert:',q.evaluate("getComputedStyle(document.querySelector('div')).display"))
