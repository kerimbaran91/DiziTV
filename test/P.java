package com.kerim.dizitv;
import java.util.*;
public class P { static int bad; static void eq(Object a,Object b){ if(!String.valueOf(a).equals(String.valueOf(b))){bad++;System.out.println("FEHLER "+a+" != "+b);} }
 static Probe.Src c(String u){Probe.Src s=new Probe.Src();s.url=u;s.kind=Probe.kind(u,"");Probe.check(s,new HashMap<String,String>());System.out.println(u.replace("http://127.0.0.1:8000","")+" -> "+s.type()+" ok="+s.ok+" "+s.res()+" "+s.secs+"s live="+s.live+" "+Probe.size(s.size)+" "+s.mime+" "+s.error);return s;}
 public static void main(String[] z){String B="http://127.0.0.1:8000";
  eq(c(B+"/a.mp4").type(),"MP4");eq(c(B+"/b.webm").type(),"WebM");Probe.Src s=c(B+"/api/strom");eq(s.type(),"HLS");eq(s.res(),"1280x720, 640x360");eq(Math.round(s.secs),40);s=c(B+"/dash/m.mpd");eq(s.type(),"DASH");eq(s.res(),"854x480");eq(Math.round(s.secs),40);
  s=c(B+"/dash/drm.mpd");eq(s.drm,true);eq(s.ok,false);eq(c(B+"/verboten.mp4").ok,false);eq(c(B+"/versteckt").type(),"MP4");eq(c(B+"/leer").media,false);eq(c(B+"/nur/b.webm").media,false);eq(c(B+"/nur/dash/drm.mpd").media,false);eq(c(B+"/kurz.mp4").ok,true);eq(c(B+"/hls/live.m3u8").live,true);eq(c(B+"/umleitung").media,false);eq(c("http://127.0.0.1:9/x.mp4").ok,false);
  eq(Probe.link("Schau https://Beispiel.de/a?b=1 an"),"https://Beispiel.de/a?b=1");eq(Probe.link("www.voe.sx/e/abc"),"https://www.voe.sx/e/abc");eq(Probe.link("kanald.com.tr/canli-yayin"),"https://kanald.com.tr/canli-yayin");eq(Probe.link("192.168.1.5:8000/x"),"http://192.168.1.5:8000/x");eq(Probe.link("hallo welt"),null);eq(Probe.link("ftp://x"),null);
  eq(Probe.iso("PT1H2M3.5S"),3723.5);System.out.println(bad==0?"Alle Pruefungen ok":"Fehler: "+bad);}}
