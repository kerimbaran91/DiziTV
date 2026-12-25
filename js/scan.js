(function(){
if(window.__dzs)return;window.__dzs=1;
var Q=window.__dzq=[],S={},M=/mpegurl|dash\+xml|^video\//i,X=/\.(m3u8?|mpd|mp4|m4v|webm|mkv|mov|ogv|avi|flv|3gp|wmv)([?#]|$)/i,n=0;
function rep(o){try{o.f=location.href;var k=JSON.stringify(o);if(S[k])return;S[k]=1;if(window.dzv&&window.dzv.postMessage)window.dzv.postMessage(k);else Q.push(o);}catch(e){}}
function abs(u){try{return u?new URL(u,document.baseURI).href:'';}catch(e){return '';}}
try{var F=window.fetch;if(F)window.fetch=function(){var p=F.apply(this,arguments);try{p.then(function(r){try{var c=r.headers.get('content-type')||'';if(r.url&&(M.test(c)||X.test(r.url)))rep({t:'net',u:r.url,m:c});}catch(e){}},function(){});}catch(e){}return p;};}catch(e){}
try{var XS=XMLHttpRequest.prototype.send;XMLHttpRequest.prototype.send=function(){try{this.addEventListener('load',function(){try{var c=this.getResponseHeader('content-type')||'',u=this.responseURL||'',b=(this.responseType==''||this.responseType=='text')?(this.responseText||'').slice(0,600):'';if(/^\s*#EXTM3U/.test(b))c='application/vnd.apple.mpegurl';else if(/<MPD[\s>]/.test(b))c='application/dash+xml';if(u&&(M.test(c)||X.test(u)))rep({t:'net',u:u,m:c});}catch(e){}});}catch(e){}return XS.apply(this,arguments);};}catch(e){}
try{var CO=URL.createObjectURL;URL.createObjectURL=function(o){var u=CO.apply(URL,arguments);try{var ms=window.MediaSource&&o instanceof MediaSource;if(ms||/^video\//.test(o&&o.type||''))rep({t:'blob',u:u,m:ms?'MediaSource':o.type,z:o.size||0});}catch(e){}return u;};}catch(e){}
try{if(window.MediaSource){var AS=MediaSource.prototype.addSourceBuffer;MediaSource.prototype.addSourceBuffer=function(m){rep({t:'mse',m:m});return AS.apply(this,arguments);};}}catch(e){}
document.addEventListener('encrypted',function(){rep({t:'enc'});},true);
function vid(v){var u=abs(v.currentSrc||v.getAttribute('src'));rep({t:'el',u:u,m:'',w:v.videoWidth||0,h:v.videoHeight||0,d:isFinite(v.duration)?Math.round(v.duration||0):-1,p:abs(v.poster)});[].forEach.call(v.querySelectorAll('source'),function(s){rep({t:'el',u:abs(s.getAttribute('src')),m:s.type||'',w:0,h:0,d:0,p:abs(v.poster)});});}
function vids(R){var a=[].slice.call(R.querySelectorAll('video'));if(n%3==1)[].forEach.call(R.querySelectorAll('*'),function(x){if(x.shadowRoot)a=a.concat(vids(x.shadowRoot));});return a;}
var B='.vjs-big-play-button,.jw-display-icon-display,.jw-icon-display,.plyr__control--overlaid,.mejs__overlay-play,.fp-play,.shaka-play-button,.play-button,.play-btn,[data-plyr=play],button[aria-label*=play i],button[aria-label*=abspielen i],button[aria-label*=oynat i],button[title*=play i]';
function go(V){V.forEach(function(v){if(v.paused&&!v.__dza&&(v.currentSrc||v.getAttribute('src')||v.querySelector('source'))){v.__dza=1;try{var p=v.play();if(p&&p.catch)p.catch(function(){});}catch(e){}}});
 [].forEach.call(document.querySelectorAll(B),function(b){var q=b.getBoundingClientRect(),c=getComputedStyle(b);if(b.__dza||q.width<1||c.visibility=='hidden'||(b.closest&&b.closest('a[href^="http"]'))||V.some(function(v){return !v.paused&&v.currentTime>0;}))return;b.__dza=1;b.click();});}
function tick(){if(window.__dzgo){window.__dzgo=0;n=0;}n++;try{var V=vids(document);V.forEach(vid);
 [].forEach.call(document.querySelectorAll('iframe,frame'),function(f){rep({t:'frame',u:abs(f.getAttribute('src'))});});
 [].forEach.call(document.querySelectorAll('a[href],embed[src],object[data]'),function(a){var u=abs(a.getAttribute('href')||a.getAttribute('src')||a.getAttribute('data'));if(X.test(u))rep({t:'link',u:u,m:a.type||''});});
 [].forEach.call(document.querySelectorAll('meta[property^="og:video"],meta[name="twitter:player:stream"],meta[itemprop=contentUrl],link[itemprop=contentUrl]'),function(m){var u=abs(m.content||m.href);if(X.test(u))rep({t:'link',u:u,m:''});});
 if(n<4)[].forEach.call(document.querySelectorAll('script[type="application/ld+json"]'),function(s){var r=/"contentUrl"\s*:\s*"([^"]+)"/g,k;while(k=r.exec(s.textContent))rep({t:'link',u:abs(k[1].replace(/\\\//g,'/')),m:''});});
 if(window.top===window){var g=document.querySelector('meta[property="og:image"]');rep({t:'page',m:document.title||'',p:abs(g&&g.content)});}
 if(!window.__dzoff&&(n==3||n==6||n==12))go(V);}catch(e){}setTimeout(tick,n<20?700:1500);}
if(document.readyState=='loading')document.addEventListener('DOMContentLoaded',tick);else tick();
})()
