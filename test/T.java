package com.kerim.dizitv;
public class T { static int bad; static void eq(Object a,Object b){ if(!a.equals(b)){bad++;System.out.println("FEHLER "+a+" != "+b);} }
 public static void main(String[] z){
  eq(Store.number("Küçük Ağa 49. Bölüm"),49);eq(Store.number("7.Bölüm"),7);eq(Store.number("KÜÇÜK AĞA 12. BÖLÜM"),12);eq(Store.number("Küçük Ağa Son Bölüm"),100000);eq(Store.number("Haber"),0);
  eq(String.valueOf(Store.slug("https://www.kanald.com.tr/kucuk-aga/bolumler/kucuk-aga-1-bolum")),"kucuk-aga");eq(String.valueOf(Store.slug("schau: kanald.com.tr/kucuk-aga")),"kucuk-aga");eq(String.valueOf(Store.slug("https://www.kanald.com.tr/diziler")),"null");eq(String.valueOf(Store.slug("https://kanald.com.tr.boese.de/x")),"null");eq(String.valueOf(Store.slug("https://boese-kanald.com.tr/x")),"null");
  eq(Store.clip("7. Bölüm Fragmanı"),true);eq(Store.clip("7. Bölüm"),false);
  Series s=new Series();s.id="kucuk-aga";for(int i=50;i>=1;i--){Ep e=new Ep();e.url="u"+i;e.title=i==50?"Küçük Ağa Son Bölüm":i>30?"Küçük Ağa "+i+". Bölüm":i+".Bölüm";e.num=Store.number(e.title);e.season=i>23?2:1;s.eps.add(e);}Store.finish(s);
  eq(s.name,"Küçük Ağa");eq(s.eps.get(0).num,1);eq(s.eps.get(22).season,1);eq(s.eps.get(23).num,24);eq(s.eps.get(49).num,50);eq(s.seasons().toString(),"[1, 2]");
  Ep e=new Ep();e.dur="01:49:23";eq(e.secs(),6563);eq(Web.fits(30,6563),false);eq(Web.fits(6560,6563),true);
  System.out.println(bad==0?"Alle Tests ok":"Fehler: "+bad);}}
