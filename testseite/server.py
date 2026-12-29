"""Testseite mit allen Quellenarten. Port 8000 = Seite, Port 8001 = fremde Seite im iFrame."""
import sys;sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
import time,serien,katalog,urllib.parse,http.server,threading,os,subprocess,functools,re
D='/tmp/ts';os.makedirs(D,exist_ok=True);os.chdir(D)
def ff(*a):subprocess.run(['ffmpeg','-y','-loglevel','error',*a],check=True)
def src(s,c,d=40):return['-f','lavfi','-i',f'testsrc2=s={s}:r=25:d={d}','-f','lavfi','-i',f'sine=f=440:d={d}','-c:v',c,'-pix_fmt','yuv420p','-g','50','-t',str(d)]
if not os.path.exists('ok'):
    ff(*src('1280x720','libx264'),'-c:a','aac','-movflags','+faststart','a.mp4');ff(*src('640x360','libvpx-vp9'),'-deadline','realtime','-cpu-used','8','-c:a','libopus','b.webm')
    os.makedirs('hls',exist_ok=True);os.makedirs('dash',exist_ok=True)
    for n,s in(('lo','640x360'),('hi','1280x720')):ff(*src(s,'libx264'),'-c:a','aac','-hls_time','4','-hls_playlist_type','vod','-hls_segment_filename',f'hls/{n}%d.ts',f'hls/{n}.m3u8')
    open('hls/master.m3u8','w').write('#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360\nlo.m3u8\n#EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720\nhi.m3u8\n')
    ff(*src('854x480','libx264'),'-c:a','aac','-f','dash','-seg_duration','4','dash/m.mpd')
    ff(*src('320x240','libx264',3),'-c:a','aac','-movflags','+faststart','kurz.mp4')
    open('hls/live.m3u8','w').write(open('hls/lo.m3u8').read().replace('#EXT-X-PLAYLIST-TYPE:VOD\n','').replace('#EXT-X-ENDLIST',''))
    m=open('dash/m.mpd').read();open('dash/drm.mpd','w').write(re.sub(r'(<AdaptationSet[^>]*>)',r'\1<ContentProtection schemeIdUri="urn:uuid:edef8ba9-79d6-4ace-a3c8-27dcd51d21ed"/>',m))
    ff('-stream_loop','3','-i','a.mp4','-c','copy','-movflags','+faststart','lang.mp4');ff('-i','lang.mp4','-c','copy','-hls_time','4','-hls_playlist_type','vod','-hls_segment_filename','hls/lang%d.ts','hls/lang.m3u8')
    ff('-i','b.webm','-an','-c','copy','mse.webm')
    open('geheim','wb').write(bytes(x^90 for x in open('mse.webm','rb').read()))
    ff(*src('640x360','libx264',10),'-c:a','aac','-movflags','+faststart','zehn.mp4')
    os.makedirs('w',exist_ok=True)
    for n,q,m in(('ganz','a.mp4',[]),('klein','hls/lo.m3u8',[]),('bild','a.mp4',['-an']),('ton','a.mp4',['-vn']),('kleinbild','hls/lo.m3u8',['-an'])):ff('-i',q,*m,'-c','copy','-hls_time','4','-hls_playlist_type','vod','-hls_segment_filename',f'w/{n}%d.ts',f'w/{n}.m3u8')
    for n in range(1,5):ff('-f','lavfi','-i','testsrc2=s=640x360:r=25:d=60','-vf','hue=h=%d'%(n*80)+(",drawbox=x=0:y=0:w=iw:h=ih:color=black:t=fill:enable='lt(t,9)'" if n==2 else ''),'-c:v','libx264','-pix_fmt','yuv420p','-g','50','-movflags','+faststart','bv%d.mp4'%n);ff('-f','lavfi','-i','mandelbrot=s=480x270','-vf','hue=h=%d'%(n*70),'-frames:v','1','og%d.jpg'%n)
    ff('-f','lavfi','-i','mandelbrot=s=400x600','-frames:v','1','cov.jpg');ff('-f','lavfi','-i','color=c=red:s=300x300','-frames:v','1','logo.jpg')
    ff('-f','lavfi','-i','testsrc2=s=640x480:r=25:d=90','-c:v','libx264','-pix_fmt','yuv420p','-g','50','-movflags','+faststart','vier.mp4');ff('-f','lavfi','-i','testsrc2=s=640x268:r=25:d=90','-vf','pad=640:360:0:46','-c:v','libx264','-pix_fmt','yuv420p','-g','50','-movflags','+faststart','balken.mp4')
    # Introserie: Szene, gleiche Musik (30 s), Rest; die Szene ist jedes Mal anders lang
    import random,math,array,wave
    def musik(saat,s):
        z=random.Random(saat);r=array.array('h')
        for k in range(int(s/.3)):
            t=[(z.uniform(320,2800),z.uniform(0,6)) for _ in range(5)];r.extend(int(sum(math.sin(2*math.pi*f*i/12000+q) for f,q in t)*3500) for i in range(3600))
        return r
    for n,v in enumerate((18,33,24,39),1):
        with wave.open('iv.wav','wb') as w:w.setnchannels(1);w.setsampwidth(2);w.setframerate(12000);w.writeframes((array.array('h',[0]*72000)+musik(n,v-6)+musik(99,30)+musik(50+n,60)).tobytes())
        ff('-f','lavfi','-i',f'testsrc2=s=640x360:r=25:d={v+90}','-i','iv.wav','-c:v','libx264','-pix_fmt','yuv420p','-g','50','-c:a','aac','-ar','48000','-ac','2','-shortest','-movflags','+faststart',f'iv{n}.mp4')
    for n in (1,2):ff('-f','lavfi','-i','testsrc2=s=1280x720:r=25:d=240','-f','lavfi','-i','sine=f=%d:d=240'%(300*n),'-vf',"drawtext=text='ÖZET':fontsize=44:fontcolor=white:box=1:boxcolor=black@0.7:boxborderw=12:x=60:y=60:enable='lt(t,%d)'"%(75*n),'-c:v','libx264','-preset','ultrafast','-pix_fmt','yuv420p','-g','50','-c:a','aac','-shortest','-movflags','+faststart',f'oz{n}.mp4')
    open('ok','w').write('1')
P={'/':'''<title>Alle Formate</title><h3>MP4</h3><video src="/a.mp4" width=200 preload=metadata></video><h3>WebM im Shadow DOM</h3><div id=s></div><h3>iFrame fremde Seite</h3><iframe src="http://HOST:8001/rahmen" width=300 height=200></iframe>
<h3>Erst nach Klick</h3><button class="play-button" id=k>Start</button><div id=z></div><a href="/verboten.mp4">Download</a>
<script>document.querySelector('#s').attachShadow({mode:'open'}).innerHTML='<video src="/b.webm" width=200 preload=metadata></video>';
k.onclick=function(){fetch('/api/strom').then(r=>r.text()).then(function(){});var x=new XMLHttpRequest();x.open('GET','/dash/m.mpd');x.send();var y=new XMLHttpRequest();y.open('GET','/dash/drm.mpd');y.send();
var m=new MediaSource(),v=document.createElement('video');v.muted=true;v.src=URL.createObjectURL(m);z.appendChild(v);m.onsourceopen=async function(){var b=m.addSourceBuffer('video/webm; codecs="vp9,opus"');b.appendBuffer(await(await fetch('/b.webm')).arrayBuffer());};};</script>''',
'/rahmen':'<title>r</title><video id=v width=200></video><script>setTimeout(function(){v.src="/versteckt";},1500)</script>',
'/klick':'''<title>Erst nach Klick</title><style>body{margin:0}div{position:fixed;inset:0;display:flex;align-items:center;justify-content:center;font-size:40px;background:#246}</style><div onclick="this.innerHTML='&lt;video width=300 autoplay muted src=/kurz.mp4>&lt;/video>'">Hier klicken</div>''',
'/umleitung':'',
'/werbung':'''<title>Seite mit Werbung</title><script src="https://googleads.g.doubleclick.net/pagead/x.js"></script><style>body{margin:0}#d{position:fixed;inset:0;display:flex;align-items:center;justify-content:center;background:#264;font-size:40px}</style>
<div id=d onclick="this.innerHTML='&lt;video width=300 autoplay muted src=/kurz.mp4>&lt;/video>'">Film starten</div><div id=u style="position:fixed;inset:0;z-index:9999" onclick="window.open('https://popads.net/x')"></div>
<video src="https://ad.doubleclick.net/spot.mp4" width=1></video><script>setTimeout(function(){location.href='https://popads.net/weg'},3000)</script>''',
'/fremd':'''<title>Fremder Link</title><style>body{margin:0}a{position:fixed;inset:0;display:flex;align-items:center;justify-content:center;font-size:40px;background:#426}</style><a href="https://example.com/" target=_blank>Anderer Link</a>''',
'/leer':'<title>Ohne Video</title><p>Nur Text</p>'}
EINMAL=set()
class H(http.server.SimpleHTTPRequestHandler):
    protocol_version='HTTP/1.1'
    def log_message(s,*a):pass
    def do_GET(s):
        p=s.path.split('?')[0];t=None
        if p=='/umleitung':
            s.send_response(302);s.send_header('Location','http://%s:8001/rahmen'%s.headers['Host'].split(':')[0]);s.send_header('Content-Length','0');s.end_headers();return
        if p.startswith('/nur/'):return s.out(200,'text/html; charset=utf-8',('<title>Nur %s</title><a href="/%s">Video</a>'%(p[5:],p[5:])).encode())
        if p=='/kat/haupt.m3u8':return s.out(200,'application/vnd.apple.mpegurl',b'#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360\n/hls/lo.m3u8\n#EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720\n/hls/lang.m3u8\n')
        x=katalog.seite(p,dict(urllib.parse.parse_qsl(urllib.parse.urlparse(s.path).query)))
        if x:return s.out(200,'text/html; charset=utf-8',x.replace('HOST',s.headers['Host'].split(':')[0]).encode())
        x=serien.seite(p,dict(urllib.parse.parse_qsl(urllib.parse.urlparse(s.path).query)))
        if x:return s.out(200,'text/html; charset=utf-8',x.replace('HOST',s.headers['Host'].split(':')[0]).encode())
        if p in P:return s.out(200,'text/html; charset=utf-8',P[p].replace('HOST',s.headers['Host'].split(':')[0]).encode())
        if p.startswith('/w/'):
            k=p[3:].split('.')[0];x={'kleinzu':'klein','kleinstumm':'kleinbild'}.get(k,k)
            return s.out(200,'application/vnd.apple.mpegurl',open(D+'/w/%s.m3u8'%x).read().replace(x,('/zu/' if k=='kleinzu' else '/ws/')+x).encode())
        if p.startswith('/zu/'):return s.out(403,'text/plain',b'nein')
        if p.startswith('/ws/'):return s.out(200,'video/mp2t',open(D+'/w/'+p[4:],'rb').read())
        if p.startswith('/einmal/'):
            if p in EINMAL:return s.out(403,'text/plain',b'schon benutzt')
            EINMAL.add(p);return s.liste('/hls/lang')
        if p.startswith('/stummliste/'):return s.liste('/stumm/lang')
        if p.startswith('/stumm/'):time.sleep(90);return
        if p.startswith('/tropfliste/'):return s.liste('/tropf/lang')
        if p.startswith('/tropf/'):
            b=open(D+'/hls/'+p[7:],'rb').read()
            if not p.endswith('lang0.ts'):return s.out(200,'video/mp2t',b)
            s.send_response(200);s.send_header('Content-Type','video/mp2t');s.send_header('Content-Length',str(len(b)));s.end_headers()
            try:
                n=len(b)//30+1
                for i in range(0,len(b),n):s.wfile.write(b[i:i+n]);s.wfile.flush();time.sleep(.3)
            except OSError:pass
            return
        if p.startswith('/refliste/') or p.startswith('/ref/'):
            if ':8001' not in s.headers.get('Referer',''):return s.out(403,'text/plain',b'Referer fehlt')
            return s.liste('/ref/lang') if p.startswith('/refliste/') else s.out(200,'video/mp2t',open(D+'/hls/'+p[5:],'rb').read())
        if p=='/langsam.js':time.sleep(8);return s.out(200,'text/javascript',b'')
        if p=='/api/lang':return s.out(200,'application/vnd.apple.mpegurl',open(D+'/hls/lang.m3u8').read().replace('lang','/hls/lang').encode())
        if p.startswith('/nurmitorigin/'):
            if ':8001' not in s.headers.get('Origin',''):return s.out(403,'text/plain',b'Origin fehlt')
            return s.out(200,'application/vnd.apple.mpegurl',open(D+'/hls/lang.m3u8').read().replace('lang','/hls/lang').encode())
        if p=='/verboten.mp4':return s.out(403,'text/plain',b'nein')
        if p=='/api/strom':p='/hls/master.m3u8';b=open(D+p).read().replace('lo.m3u8','/hls/lo.m3u8').replace('hi.m3u8','/hls/hi.m3u8').encode();return s.out(200,'application/vnd.apple.mpegurl',b)
        if p=='/versteckt':p='/a.mp4'
        f=D+p
        if not os.path.isfile(f):return s.out(404,'text/plain',b'')
        t={'mp4':'video/mp4','webm':'video/webm','m3u8':'application/vnd.apple.mpegurl','mpd':'application/dash+xml','ts':'video/mp2t','m4s':'video/iso.segment'}.get(p.split('.')[-1],'application/octet-stream');b=open(f,'rb').read();r=re.match(r'bytes=(\d+)-(\d*)',s.headers.get('Range',''))
        if r:a=int(r[1]);e=min(int(r[2] or len(b)-1),len(b)-1);return s.out(206,t,b[a:e+1],f'bytes {a}-{e}/{len(b)}')
        s.out(200,t,b)
    def liste(s,z):return s.out(200,'application/vnd.apple.mpegurl',open(D+'/hls/lang.m3u8').read().replace('lang',z).encode())
    def out(s,c,t,b,cr=None):
        s.send_response(c);s.send_header('Content-Type',t);s.send_header('Content-Length',str(len(b)));s.send_header('Accept-Ranges','bytes');s.send_header('Access-Control-Allow-Origin','*')
        if cr:s.send_header('Content-Range',cr)
        s.end_headers()
        try:s.wfile.write(b)
        except OSError:pass
if __name__=='__main__':
    threading.Thread(target=http.server.ThreadingHTTPServer(('0.0.0.0',8001),H).serve_forever,daemon=True).start();print('bereit',flush=True);http.server.ThreadingHTTPServer(('0.0.0.0',8000),H).serve_forever()
