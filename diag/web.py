import os,re
from playwright.sync_api import sync_playwright as P
os.makedirs('uit',exist_ok=True);out=open('uit/result.txt','w')
def p(*a):
    s=' '.join(str(x) for x in a);print(s,flush=True);out.write(s+'\n');out.flush()
with P() as q:
    b=q.chromium.launch();c=b.new_context(locale='tr-TR',user_agent='Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36')
    for u in ('https://www.kanald.com.tr/kavakyelleri','https://www.kanald.com.tr/kavakyelleri/bolumler','https://www.kanald.com.tr/kavak-yelleri','https://www.kanald.com.tr/arsiv-diziler','https://www.kanald.com.tr/diziler/arsiv','https://www.kanald.com.tr/diziler','https://www.teve2.com.tr/diziler/kavak-yelleri','https://www.teve2.com.tr/kavak-yelleri','https://www.teve2.com.tr/diziler/arsiv/kavak-yelleri','https://www.teve2.com.tr/diziler/arsiv/kavak-yelleri/bolumler','https://www.teve2.com.tr/diziler/arsiv'):
        g=c.new_page()
        try:
            r=g.goto(u,timeout=30000,wait_until='domcontentloaded');g.wait_for_timeout(2000);h=list(dict.fromkeys(g.evaluate("[...document.querySelectorAll('a[href]')].map(a=>a.href)")))
            p('==',r.status,u,'->',g.url,g.title()[:70]);[p('  ',x) for x in h if re.search('kavak',x,re.I)][:0] if False else None
            for x in [x for x in h if re.search('kavak',x,re.I)][:14]:p('  ',x)
        except Exception as e:p('==',u,str(e)[:90])
        g.close()
