import glob,json,time,http.server,threading,urllib.parse
from playwright.sync_api import sync_playwright as P
M='#EXTM3U\n#EXT-X-TARGETDURATION:4\n#EXTINF:4,\nhttp://127.0.0.1:8066/s0.ts\n#EXT-X-ENDLIST'
F="fetch('/api/strom?x=1').then(r=>r.text())"
G={
'lazy_iframe_unten':'<div style="height:9000px">Text</div><iframe loading=lazy src=/spieler width=640 height=360></iframe>',
'data_src_beim_scrollen':'<div style="height:5000px">Text</div><div id=x style="width:640px;height:360px"></div><script>new IntersectionObserver(e=>{if(e[0].isIntersecting&&!x.d){x.d=1;%s}}).observe(x)</script>'%F,
'json_vor_play':'<script>fetch("/api/info").then(r=>r.json())</script>',
'manifest_als_blob':'<video id=v></video><script>v.src=URL.createObjectURL(new Blob([%s],{type:"application/vnd.apple.mpegurl"}))</script>'%json.dumps(M),
'manifest_als_data':'<video id=v></video><script>v.src="data:application/vnd.apple.mpegurl;base64,"+btoa(%s)</script>'%json.dumps(M),
'manifest_per_post':'<script>fetch("/api/strom",{method:"POST",body:"id=1"}).then(r=>r.text())</script>',
'nach_menue_klick':'<style>.a{display:inline-block;padding:9px;cursor:pointer}</style><span class=a id=q>Player 1</span><span class=a>Player 2</span><script>q.onclick=()=>{%s}</script>'%F,
'drei_iframes_tief':'<iframe src=/r1 width=640 height=360></iframe>',
'canvas_player':'<canvas id=c width=640 height=360 style="cursor:pointer;background:#000"></canvas><script>c.onclick=()=>{%s}</script>'%F,
}
class H(http.server.BaseHTTPRequestHandler):
    def log_message(s,*a):pass
    def do_POST(s):s.rfile.read(int(s.headers.get('content-length',0)));s.do_GET()
    def do_GET(s):
        p=urllib.parse.urlparse(s.path).path;t='text/html';b=''
        if p=='/api/strom':t='application/octet-stream';b=M
        elif p=='/api/info':t='application/json';b=json.dumps({'file':'http://127.0.0.1:8066/filme/x.m3u8'})
        elif p=='/spieler':b='<script>%s</script>'%F
        elif p in('/r1','/r2'):b='<iframe src=%s width=600 height=340></iframe>'%('/r2' if p=='/r1' else '/spieler')
        else:b=G.get(p[1:],'')
        if t=='text/html':b='<!doctype html><title>t</title>'+b
        b=b.encode();s.send_response(200);s.send_header('content-type',t);s.send_header('content-length',str(len(b)));s.end_headers();s.wfile.write(b)
threading.Thread(target=http.server.ThreadingHTTPServer(('127.0.0.1',8066),H).serve_forever,daemon=True).start()
with P() as p:
    ex=[x for x in glob.glob('/opt/pw-browsers/chromium*/**/*',recursive=True) if x.endswith(('/chrome','/headless_shell','/chrome-headless-shell'))][0]
    c=p.chromium.launch(executable_path=ex,args=['--no-proxy-server','--autoplay-policy=no-user-gesture-required']).new_context(viewport={'width':900,'height':500});J=open('/home/claude/dizitv/js/scan.js',encoding='utf8').read()
    print('== neue Bauarten')
    for k in G:
        g=c.new_page();L=[];t0=time.time();g.expose_binding('__m',lambda s,x:L.append((round((time.time()-t0)*1000),json.loads(x))));g.add_init_script('window.dzv={postMessage:x=>window.__m(x),addEventListener(){}};'+J);g.goto('http://127.0.0.1:8066/'+k,wait_until='commit');i=0;hit=None;S=0;S=0
        while time.time()-t0<20 and not hit:
            g.wait_for_timeout(30)
            if time.time()-t0>1.5 and not S:
                S=1
                for fr in g.frames:
                    try:fr.evaluate('window.__dzcmd&&__dzcmd({cmd:"such"})')
                    except Exception:pass
            while i<len(L):
                z,o=L[i];i+=1
                if o['t']=='tap':g.mouse.click(o['x']*900,o['y']*500)
                if o['t']=='mem' or o['t'] in('net','script','link') and ('strom' in o['u'] or 'm3u8' in o['u']):hit=(z,o['t']);break
        print('%-24s'%k,hit or 'NICHT GEFUNDEN',sorted({o['t'] for _,o in L}));g.close()
