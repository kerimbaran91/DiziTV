import re,json,glob,subprocess,os
from playwright.sync_api import sync_playwright as P
J=open('app/src/main/java/com/kerim/dizitv/Js.java',encoding='utf8').read();g=lambda n:json.loads(re.search(n+r'=(".*");',J).group(1))
import wave,struct,base64,io
b=io.BytesIO();w=wave.open(b,'wb');w.setnchannels(1);w.setsampwidth(2);w.setframerate(8000);w.writeframes(b''.join(struct.pack('<h',(i%40-20)*500) for i in range(80000)));w.close()
with P() as p:
    ex=[x for x in glob.glob('/opt/pw-browsers/chromium*/**/*',recursive=True) if x.endswith(('/chrome','/headless_shell','/chrome-headless-shell'))][0]
    q=p.chromium.launch(executable_path=ex,args=['--autoplay-policy=no-user-gesture-required']).new_page();q.set_content('<div aria-label="video player" style="width:300px;height:200px"><video style="width:100%;height:100%"></video></div>')
    q.evaluate("window.real=Object.getOwnPropertyDescriptor(HTMLMediaElement.prototype,'muted').get;0");q.evaluate(g('MUTE'));q.evaluate("window.n=0;var v=document.querySelector('video');v.src='data:audio/wav;base64,%s';v.addEventListener('volumechange',function(){n++;if(v.muted)v.muted=false;});v.muted=false;"%base64.b64encode(b.getvalue()).decode())
    print(q.evaluate(g('PLAY')));q.wait_for_timeout(2000);print(q.evaluate("({ereignisse:n,seiteSieht:v.muted,wirklichStumm:real.call(v),laeuft:!v.paused,zeit:v.currentTime})"));print(q.evaluate(g('PLAY')))
