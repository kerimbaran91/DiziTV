import glob
from playwright.sync_api import sync_playwright as P
JS=open('js/kat.js',encoding='utf8').read()
I='<img src="data:image/gif;base64,R0lGODlhAQABAAAAACw=" data-src="/b%d.jpg" width=%d height=%d>'
def karte(c,u,n,w=200,h=112,d=1,cls='t'):return '<div class="%s"><a href="%s">%s</a><a href="%s" class="%s">Video Titel Nummer %d</a>%s</div>'%(c,u,I%(n,w,h),u,cls,n,'<span class=dur>%d:20</span>'%(n%50+3) if d else '')
g=lambda *a,**k:karte(*a,**k)
kopf='<h1>Hauptvideo</h1><div style="width:640px;height:360px;background:#000"></div>'
S={
 'ein Block 24, gleiche Bauart':kopf+''.join(g('item','/video/%d/titel-%d'%(100+i,i),i) for i in range(24)),
 'Slug-Adressen /titel-abc/':kopf+''.join(g('item','/%s-video-titel/'%chr(97+i),i) for i in range(24)),
 'Slug vorn /kanalX/video-y':kopf+''.join(g('item','/%s/video-%d'%(chr(97+i),i),i) for i in range(24)),
 '4 aehnliche + 20 beliebte, andere Bauart':kopf+'<h2>Aehnlich</h2><div class=rel>'+''.join(g('rel-item','/video/%d'%(100+i),i) for i in range(4))+'</div><h2>Beliebt</h2><div class=pop>'+''.join(g('pop-item','/video/%d'%(200+i),i+30,w=160,h=90) for i in range(20))+'</div>',
 '4 mit Dauer + 20 ohne Dauer':kopf+'<div class=rel>'+''.join(g('rel-item','/video/%d'%(100+i),i) for i in range(4))+'</div><div class=pop>'+''.join(g('pop-item','/video/%d'%(200+i),i+30,d=0) for i in range(20))+'</div>',
 '4 mit Dauer + 20 ohne, Slug-Pfade':kopf+'<div class=rel>'+''.join(g('rel-item','/%s/x%d'%(chr(97+i),i),i) for i in range(4))+'</div><div class=pop>'+''.join(g('pop-item','/%s%s/y%d'%(chr(97+i),'q',i),i+30,d=0) for i in range(20))+'</div>',
 'Karussell: 4 sichtbar, Rest breit 0':kopf+'<div style="width:840px;overflow:hidden;white-space:nowrap">'+''.join('<div class=slide style="display:inline-block;%s">'%('' if i<4 else 'display:none')+g('item','/video/%d'%(100+i),i)+'</div>' for i in range(20))+'</div>',
 'Kleine Seitenleiste 80 px':kopf+'<div>'+''.join(g('big','/video/%d'%(100+i),i) for i in range(4))+'</div><aside>'+''.join(g('sm','/video/%d'%(200+i),i+30,w=80,h=45) for i in range(20))+'</aside>',
 'Bauart wechselt je Kachel (Zufallsklassen)':kopf+''.join(g('item '+['neu','hd','top','x4k'][i%4],'/video/%d'%(100+i),i,cls='t') for i in range(24)),
 'Vorschau-Bilder je 4 in Reihen mit Klasse':kopf+''.join('<div class="row r-%s">'%chr(97+r)+''.join('<div class="col c%s">'%chr(97+i)+g('item','/%s/%s'%(chr(97+r),chr(97+i)),r*4+i)+'</div>' for i in range(4))+'</div>' for r in range(6)),
 'NEGATIV 4 Videos + 12 Kategorien (quadratisch)':kopf+''.join(g('item','/video/%d'%(100+i),i) for i in range(4))+''.join(g('kat','/kategorie/%s'%chr(97+i),i+30,w=120,h=120,d=0,cls='n') for i in range(12)),
 'NEGATIV 4 Videos + 12 Werbung fremd':kopf+''.join(g('item','/video/%d'%(100+i),i) for i in range(4))+''.join(g('ad','http://werbung.test/a/%d'%i,i+30,d=0,cls='n') for i in range(12)),
 'NEGATIV 4 Videos + 12 Darsteller hochkant':kopf+''.join(g('item','/video/%d'%(100+i),i) for i in range(4))+''.join(g('star','/star/%s'%chr(97+i),i+30,w=120,h=180,d=0,cls='n') for i in range(12)),
}
with P() as p:
    ex=[x for x in glob.glob('/opt/pw-browsers/chromium*/**/*',recursive=True) if x.endswith(('/chrome','/headless_shell','/chrome-headless-shell'))][0]
    c=p.chromium.launch(executable_path=ex,args=['--no-proxy-server']).new_context(viewport={'width':900,'height':500})
    for n,h in S.items():
        soll=h.count('class="t"');g2=c.new_page()
        def mach(h):
            def f(r):
                if r.request.resource_type=='document':r.fulfill(body='<!doctype html><title>x</title>'+h,content_type='text/html')
                else:r.abort()
            return f
        g2.route('**/*',mach(h));g2.goto('http://seite.test/video/1/haupt');g2.evaluate('window.__dzq=[];window.__dzkv=1;'+JS);g2.wait_for_timeout(500);r=g2.evaluate('window.__dzkr');print('%-46s %2d von %2d  %s'%(n,len(r['list']) if r else -1,soll,g2.evaluate('window.__dzkerr||""')))
