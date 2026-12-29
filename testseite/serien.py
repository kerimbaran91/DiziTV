"""Erfundene Serienseiten mit verschiedenen Bauarten fuer den Test der Folgenerkennung."""
def seite(p,q):
    if p=='/serie':  # Karten, Staffel-Auswahl mit Adressen, mehrere Seiten, dazu Fremdlinks
        s=int(q.get('staffel','1'));g=int(q.get('page','1'));a=(s-1)*30+(g-1)*10+1;n=30 if s==1 else 15;von=(g-1)*10+1;bis=min(von+9,n)
        return '<title>Testserie - Alle Folgen</title><h1>Testserie</h1><nav><a href="/">Start</a><a href="/kontakt">Kontakt</a></nav><select onchange="location.href=this.value">'+''.join('<option value="/serie?staffel=%d"%s>Staffel %d</option>'%(i,' selected' if i==s else '',i) for i in(1,2))+'</select><div class="folgen-liste">'+''.join('<div class=karte><a href="/folge/%d-%d"><img src="/bild%d.jpg"><h3>Folge %d: Titel %d</h3></a></div>'%(s,i,i,i,i) for i in range(bis,von-1,-1))+'</div><div class="karte"><a href="/trailer">Trailer zu Folge 3</a></div><ul class="pagination">'+''.join('<li><a href="/serie?staffel=%d&page=%d">%d</a></li>'%(s,i,i) for i in range(1,(n+9)//10+1))+'</ul>'
    if p=='/zahlen':  # nur Zahlen wie 1 bis 50, daneben Seitenzahlen
        return '<title>Zahlenserie izle</title><h1>Zahlenserie</h1><div id="bolumler">'+''.join('<a class="nr" href="/zahlenserie-%d-bolum">%d</a>'%(i,i) for i in range(1,51))+'</div><h2>Kommentare</h2><div class="sayfalama"><a href="/zahlen?sayfa=1">1</a><a href="/zahlen?sayfa=2">2</a><a href="/zahlen?sayfa=3">3</a></div><footer><a href="/2024">2024</a><a href="/2025">2025</a><a href="/2026">2026</a></footer>'
    if p=='/knoepfe':  # Knoepfe ohne Adresse, erst per JavaScript erzeugt, Player im verschachtelten iFrame
        return '<title>Knopfserie</title><h1>Knopfserie</h1><div id=l class="episodes"></div><div id=p></div><script>setTimeout(function(){for(let i=1;i<=6;i++){let b=document.createElement("button");b.className="ep";b.textContent="E0"+i;b.onclick=function(){p.innerHTML="<iframe src=\'http://HOST:8001/tief?n="+i+"\' width=300 height=200></iframe>"};l.appendChild(b);}},1500)</script>'
    if p in('/bilder1','/bilder2','/bilder3','/bilder4'):  # 1: hochkantes Cover, 2: gar kein Bild, 3: Bild erst auf der Folgenseite, 4: nur Player der Webseite
        k=p[7:];return '<title>%s</title>'%p[1:]+('<script type="application/ld+json">{"@context":"https://schema.org","@type":"TVSeries","name":"x","image":{"@type":"ImageObject","url":"/cov.jpg"}}</script>' if k=='1' else '')+'<h1>%s</h1><img src="/logo.jpg" class=logo><div class="episodes">'%p[1:].capitalize()+''.join('<a href="/bf%s/%d">Folge %d</a> '%(k,i,i) for i in range(1,5))+'</div>'
    if p[:3]=='/bf' and p[4:5]=='/':
        k,i=p[3],p[5:];return '<title>Folge</title>'+('<meta property="og:image" content="/%s">'%('og%s.jpg'%i if k=='3' else 'logo.jpg') if k in'34' else '')+'<h1>Folge %s</h1>'%i+('<iframe src="http://HOST:8001/baup/nurseite" width=640 height=360 allow="autoplay"></iframe>' if k=='4' else '<video src="/bv%s.mp4" width=640 height=360 controls></video>'%i)
    if p=='/ozetserie':return '<title>Ozetserie</title><h1>Ozetserie</h1><div class="episodes">'+''.join('<a href="/ozf/%d">Folge %d</a> '%(i,i) for i in (1,2))+'</div>'
    if p[:5]=='/ozf/':return '<title>Folge</title><h1>Folge</h1><video src="/oz%s.mp4" width=640 height=360 controls></video>'%p[5:]
    if p=='/introserie':return '<title>Introserie</title><h1>Introserie</h1><div class="episodes">'+''.join('<a href="/ivf/%d">Folge %d</a> '%(i,i) for i in range(1,5))+'</div>'
    if p[:5]=='/ivf/':return '<title>Folge</title><h1>Folge</h1><video src="/iv%s.mp4" width=640 height=360 controls></video>'%p[5:]
    if p=='/unklar':return '<title>Unklar</title><h1>Auswahl</h1><div class=x><a href="/a1">1</a><a href="/a2">2</a><a href="/a3">3</a><a href="/a4">4</a></div>'
    if p=='/blog':return '<title>Blog</title><h1>Neues</h1><article><a href="/blog/10-tipps">10 Tipps</a><a href="/blog/2025/05/post">Beitrag</a></article><div class="pagination"><a href="/blog?page=1">1</a><a href="/blog?page=2">2</a><a href="/blog?page=3">3</a><a href="/blog?page=4">4</a></div>'
    if p.startswith('/folge/') or p.endswith('-bolum') or p[:2]=='/a' and p[2:].isdigit():return '<title>Folge %s</title><h1>Folge</h1><iframe src="http://HOST:8001/tief?n=%s" width=320 height=200></iframe>'%(p,p.split('/')[-1])
    if p=='/tief':return '<title>Player</title><iframe src="http://HOST:8000/player?n=%s" width=300 height=180></iframe>'%q.get('n','')
    if p=='/player':return '<title>Player</title><div class="play-button" style="font-size:40px" onclick="this.outerHTML=\'<video autoplay muted width=280 src=/a.mp4?n=%s></video>\'">&#9654;</div>'%q.get('n','')
    if p=='/reiter':  # Staffeln nur als Knoepfe, Folgen werden ersetzt
        return '<title>Reiterserie</title><h1>Reiterserie</h1><button class="tab" onclick="z(1,this)">1. Sezon</button><button class="tab" onclick="z(2,this)">2. Sezon</button><div id=l class="bolumler"></div><div id=p></div><script>function z(s,b){[].forEach.call(document.querySelectorAll(".tab"),function(x){x.className="tab"});b.className="tab active";setTimeout(function(){l.innerHTML="";for(let i=1;i<=3+s;i++){let c=document.createElement("div");c.className="ep";c.setAttribute("onclick","");c.textContent=i+". Bölüm";c.onclick=function(){p.innerHTML="<iframe src=\'http://HOST:8001/tief?n=s"+s+"e"+i+"\' width=300 height=200></iframe>"};l.appendChild(c)}},400)}z(1,document.querySelector(".tab"))</script>'
    if p=='/start':return '<title>Startserie</title><h1>Startserie</h1><p>Beschreibung</p><nav><a href="/zahlen">Alle Folgen</a><a href="/kontakt">Kontakt</a></nav>'
    if p=='/bloecke':  # zwei Staffeln hintereinander ohne Beschriftung an den Folgen
        return '<title>Blockserie</title><h1>Blockserie</h1><a href="#a">Staffel 1</a><a href="#b">Staffel 2</a>'+''.join('<ul class="episodes" id="%s">'%k+''.join('<li><a href="/watch/%s%d">Episode %d</a></li>'%(k*3,i,i) for i in range(1,6))+'</ul>' for k in 'ab')
    if p=='/portal':return '<title>Portal</title><h1>Neue Folgen</h1><div class="episodes">'+''.join('<a class=e href="/%s-%d-bolum">%s %d. Bölüm</a>'%(n.lower(),i,n,i) for n,i in(('Alfa',12),('Beta',5),('Gama',33),('Delta',7),('Epsilon',21)))+'</div>'
    if p=='/drmfolge':return '<title>DRM-Serie</title><h1>DRM-Serie</h1><div class="episodes"><a href="/leer?folge-1">Folge 1</a><a href="/leer?folge-2">Folge 2</a><a href="/leer?folge-3">Folge 3</a></div>'
    if p in('/wahl','/paar'):return '<title>%s</title><h1>Wahlserie %s</h1><div class="episodes">'%(p,p[1:])+''.join('<a href="/wf%s/%d">Folge %d</a> '%(p,i,i) for i in range(1,6))+'</div>'
    if p.startswith('/wf/'):  # getrennte Bild- und Tonlisten, dazu ganze Streams; bei Folge 3 fehlt 720p, Folge 4 lehnt ab, Folge 5 liefert nur Bild
        k,n=p[4:].split('/');n=int(n);l=['ton','bild'] if k=='paar' else ['ton','bild','klein','ganz'] if n==1 else ['ganz','klein','ton','bild'] if n==2 else ['bild','klein','ton'] if n==3 else ['kleinzu','ton'] if n==4 else ['kleinstumm','ton']
        return '<title>Folge</title><h1>Folge %d</h1>'%n+'<script>%s</script>'%';'.join('fetch("/w/%s.m3u8?f=%d").then(r=>r.text())'%(x,n) for x in l)
    if p.startswith('/st') and p[3:4].isdigit():  # oben Staffel 1 2 3 4, unten Episoden 1 2 3: fuenf Bauarten
        t=p[3:].split('/');b=t[0];cur=int(t[1]) if len(t)>1 else 1;N={1:3,2:5,3:2,4:6};A=lambda h,x,c='':'<a%s href="%s">%s</a>'%(c,h,x)
        if b=='1':return '<title>Serie Eins</title><h1>Serie Eins</h1><div class="nav"><ul><li><span><strong>Staffeln:</strong></span></li>'+''.join('<li>'+A('/st1/%d'%i,i,' class="active"' if i==cur else '')+'</li>' for i in N)+'</ul><hr><ul><li><span>Episoden:</span></li>'+''.join('<li>'+A('/stream/eins/staffel-%d/episode-%d'%(cur,i),i)+'</li>' for i in range(1,N[cur]+1))+'</ul></div>'
        if b=='2':return '<title>Serie Zwei</title><h1>Serie Zwei</h1><div>Staffel '+' '.join(A('/st2/%d'%i,i) for i in N)+'</div><div>Episoden '+' '.join(A('/zwei-%d-%d.html'%(cur,i),i) for i in range(1,N[cur]+1))+'</div>'
        if b=='3':return '<title>Serie Drei</title><h1>Serie Drei</h1><p>Staffel</p><div id=a>'+''.join('<button onclick="z(%d,this)">%d</button>'%(i,i) for i in N)+'</div><p>Episoden</p><div id=l></div><div id=p></div><script>N={1:3,2:5,3:2,4:6};function z(s,b){[].forEach.call(a.children,x=>x.className="");b.className="active";l.innerHTML="";for(let i=1;i<=N[s];i++){let c=document.createElement("button");c.textContent=i;c.onclick=()=>{p.innerHTML="<iframe src=\'http://HOST:8001/tief?n=s"+s+"e"+i+"\' width=300 height=200></iframe>"};l.appendChild(c)}}z(1,a.firstChild)</script>'
        if b=='4':return '<title>Serie Vier</title><h1>Serie Vier</h1>'+''.join('<h3>Staffel %d</h3><div class="season episodes">'%k+''.join(A('/vier/%d/%d'%(k,i),i) for i in range(1,n+1))+'</div>' for k,n in N.items())
        if b=='5':return '<title>Serie Fuenf</title><h1>Serie Fuenf</h1><nav class="season-list">'+''.join(A('/serie/fuenf/season-%d'%i,i) if i!=1 else A('/st5',1) for i in N)+'</nav><section class="ep-grid">'+''.join(A('/watch/fuenf-s1-e%d'%i,i) for i in range(1,8))+'</section>'
    if p.startswith('/serie/fuenf/season-'):
        c=int(p[-1]);return '<title>Serie Fuenf</title><h1>Serie Fuenf</h1><nav class="season-list">'+''.join('<a href="%s">%d</a>'%('/st5' if i==1 else '/serie/fuenf/season-%d'%i,i) for i in(1,2,3,4))+'</nav><section class="ep-grid">'+''.join('<a href="/watch/fuenf-s%d-e%d">%d</a>'%(c,i,i) for i in range(1,c+2))+'</section>'
    if p.startswith('/bau/'):
        k=p[5:];return '<title>%s</title><h1>%s</h1><div class="episodes"><a href="/bauf/%s?folge-1">Folge 1</a><a href="/bauf/%s?folge-2">Folge 2</a></div>'%(k,k,k,k)
    if p.startswith('/bauf/'):return '<title>Folge</title><h1>Folge</h1><p>Text</p><iframe src="http://HOST:8001/baup/%s" width=640 height=360 allow="autoplay" allowfullscreen></iframe>'%p[6:]
    if p.startswith('/baup/'):return '<style>body{margin:0;background:#000;color:#fff}video{width:100vw;height:100vh}.play-button{width:80px;height:80px;margin:120px auto;background:red}</style>'+BAU[p[6:]]
L='/lang.mp4'
VID="<video autoplay src=/lang.mp4></video>"
BAU={
'sofort':VID,
'nach10s':'<div id=x></div><script>setTimeout(()=>{x.innerHTML=\'<div class="play-button" onclick="go()">P</div>\'},10000);function go(){x.innerHTML="%s"}</script>'%VID,
'zweiklick':'<div id=x><div class="play-button" onclick="k()">P</div></div><script>var n=0;function k(){n++;if(n==1)window.open("https://example.com/");else x.innerHTML="%s"}</script>'%VID,
'echteklick':'<div id=x><div class="play-button">P</div></div><script>x.firstChild.onclick=e=>{if(e.isTrusted)x.innerHTML="%s"}</script>'%VID,
'unbekannt':'<div id=x style="width:100vw;height:100vh;cursor:pointer"><svg width=80 height=80><path d="M10 10 L70 40 L10 70 z" fill=red /></svg></div><script>x.onclick=()=>{x.onclick=null;x.innerHTML="%s"}</script>'%VID,
'langsam':VID+'<script src=/langsam.js></script>',
'worker':'<video id=v autoplay muted></video><script>var m=new MediaSource();v.src=URL.createObjectURL(m);m.onsourceopen=()=>{var b=m.addSourceBuffer(\'video/webm; codecs="vp9"\');fetch("/mse.webm").then(r=>r.arrayBuffer()).then(a=>b.appendBuffer(a))};new Worker(URL.createObjectURL(new Blob(["fetch(\'"+location.origin+"/api/lang?id=6\')"])))</script>',
'mime':'<button class="play-button" onclick="k()">P</button><script>function k(){fetch("/api/lang?id=5")}</script>',
'schatten':'<div id=s></div><script>setTimeout(()=>{s.attachShadow({mode:"closed"}).innerHTML="%s"},500)</script>'%VID,
'vorspann':'<div id=x class="preroll"><video id=v autoplay src=/kurz.mp4></video></div><script>v.onended=()=>{x.className="player";x.innerHTML="%s"}</script>'%VID,
'hintergrund':'<video autoplay muted loop src=/kurz.mp4 style="width:200px;height:110px"></video><div id=x></div><script>setTimeout(()=>{x.innerHTML="%s"},1500)</script>'%VID,
'nurseite':'<video id=v style="width:300px;height:170px"></video><button class="play-button" onclick="v.play()">P</button><script>var m=new MediaSource();v.src=URL.createObjectURL(m);m.onsourceopen=()=>{var b=m.addSourceBuffer(\'video/webm; codecs="vp9"\');fetch("/geheim").then(r=>r.arrayBuffer()).then(a=>{var q=new Uint8Array(a);for(var i=0;i<q.length;i++)q[i]^=90;b.appendBuffer(q);b.addEventListener("updateend",()=>m.endOfStream(),{once:true})})}</script>',
'origin':'<script>fetch("http://"+location.hostname+":8000/nurmitorigin/strom").then(r=>r.text())</script>',
}
# Die Seite spielt selbst (Media Source, im Netz verschluesselt), der gefundene Stream ist fuer die App aber unbrauchbar
SELBST='<div id=k></div><script>function selbst(){k.innerHTML="<video id=v autoplay></video>";var m=new MediaSource();v.src=URL.createObjectURL(m);m.onsourceopen=()=>{var b=m.addSourceBuffer(\'video/webm; codecs="vp9"\');fetch("/geheim").then(r=>r.arrayBuffer()).then(a=>{var q=new Uint8Array(a);for(var i=0;i<q.length;i++)q[i]^=90;b.appendBuffer(q)})}}</script>'
BAU.update({
'einmal':SELBST+'<script>fetch("/einmal/"+Math.random()+"/x.m3u8").then(r=>r.text()).then(selbst)</script>',
'stumm':SELBST+'<script>fetch("/stummliste/x.m3u8").then(r=>r.text()).then(selbst)</script>',
'stummklick':SELBST+'<button class="play-button" onclick="this.remove();fetch(\'/stummliste/x.m3u8\').then(r=>r.text()).then(selbst)">P</button>',
'tropf':'<script>fetch("/tropfliste/x.m3u8").then(r=>r.text())</script>',
'referer':'<script>fetch("/refliste/x.m3u8").then(r=>r.text())</script>',
'werbungdann':SELBST+'<div id=w class="preroll"><video autoplay src=/zehn.mp4 id=z></video></div><script>z.onended=()=>{w.remove();selbst()}</script>',
})
