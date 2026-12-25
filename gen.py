import json
from PIL import Image,ImageDraw,ImageFont
q=lambda f:json.dumps(open('js/'+f+'.js',encoding='utf8').read().strip())
open('app/src/main/java/com/kerim/dizitv/Js.java','w').write('package com.kerim.dizitv;\nclass Js {\n static final String LIST=%s;\n static final String PLAY=%s;\n static final String CONSENT=%s;\n static final String SCAN=%s;\n static final String CLEAN=%s;\n static final String EPS=%s;\n static final String KAT=%s;\n}\n'%(q('list'),q('play'),q('consent'),q('scan'),q('clean'),q('eps'),q('kat')))
f='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
def art(n,w,h,s,two):
    i=Image.new('RGB',(w*2,h*2),(35,38,41));d=ImageDraw.Draw(i);F=ImageFont.truetype(f,s*2)
    if two: L=[(('dizi','white'),(' tv',(33,150,243)))]
    else: L=[(('dizi','white'),),(('tv',(33,150,243)),)]
    y=h-(len(L)-1)*s*0.5*1.05
    for l in L:
        x=w-sum(d.textlength(t,font=F) for t,_ in l)/2
        for t,c in l: d.text((x,y),t,font=F,fill=c,anchor='lm');x+=d.textlength(t,font=F)
        y+=s*2*0.95
    i.resize((w,h),Image.LANCZOS).save('app/src/main/res/drawable/%s.png'%n)
art('banner',640,360,128,1);art('icon',256,256,84,0)
