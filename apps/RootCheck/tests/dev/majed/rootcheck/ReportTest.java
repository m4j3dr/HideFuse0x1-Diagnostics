package dev.majed.rootcheck;
import android.graphics.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.annotation.GraphicsMode.Mode.NATIVE;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ar-rSA-w412dp-h915dp-xhdpi")
@GraphicsMode(NATIVE)
public class ReportTest {
    static Device phone(){return new Device(new String[]{"SM-S938B","15","2026-10-01","arm64-v8a","6.6.30-android15"},
              new long[]{54000000000L,244000000000L,4800000000L,12200000000L,4631L},false);}
    static String data() throws Exception{return Files.readString(Paths.get("work/data"));}
    static Review sample()throws Exception{return new Review(phone(),Probe.parse(data()));}
    @Test public void all() throws Exception {
        Review r=sample();
        for(long[] pair:new long[][]{{0,0},{-1,-1},{100,0},{999,10},{6000000000L,9000000000L},{0L,9000000000L}}){
            Device dev=new Device(new String[]{"SM-S938B","15","","arm64","6.6"},
                 new long[]{pair[0],pair[1],-1,-1,45},false);
            Review x=new Review(dev,new Probe(Probe.Status.NOT_RUN));
            assertEquals(pair[0]==0 && pair[1]>0 ? 1:0,x.alerts);
        }
        assertTrue(r.probe.granted());
        assertEquals(9,r.probe.modules.size());assertEquals(6,r.probe.flagged);
        assertEquals(1,r.probe.pending);assertEquals(1,r.probe.disabled);
        assertTrue(r.alerts>=2);
        Report limited=new Report(r,false);
        assertTrue(new Report(r,true).text().contains("GoodMod"));
        for(Probe.Module m:r.probe.modules)assertFalse(limited.text().contains(m.id));
        try(FileOutputStream o=new FileOutputStream("work/redacted.txt")){limited.save(o,false);}
        assertEquals(limited.text(),Files.readString(Paths.get("work/redacted.txt")));
        assertEquals("Enforcing",r.probe.policy());
        assertEquals("تعارض",Probe.parse(data().replace("policy=1","policy=0")).policy());
        assertEquals("Permissive",Probe.parse(data().replace("policy=1","policy=0").replace("Enforcing","Permissive")).policy());
        for(String s:new String[]{"RC/1\nuid=103\nend\n",data().replace("euid=0","euid=12")})
            assertEquals(Probe.Status.NONROOT,Probe.parse(s).status);
        for(String s:new String[]{null,"",data()+"output","uid=0\n",data().replace("end\n",""),data().replace("ready=1","uid=0"),
                data().replace("GoodMod","Bad\n").trim(),data().replace("GoodMod","|injection"),data().replace("0|0|ok","0|0|bad"),data().replace("ready=1","ready=5")})
            assertEquals(Probe.Status.INVALID,Probe.parse(s).status);
        for(Probe.Status status:Probe.Status.values())if(status!=Probe.Status.GRANTED){
            Review test=new Review(phone(),new Probe(status));assertFalse(test.probe.granted());
            assertFalse(new Report(test,false).text().contains("UID 0"));
        }
        Review ro=new Review(phone(),Probe.parse(data().replace("data=rw","data=ro").replace("reason=normal","reason=panic")));
        assertEquals(Review.FAIL,ro.findings.get(0).severity);
        assertTrue(ro.alerts>r.alerts);
        StringBuilder many=new StringBuilder(data().substring(0,data().indexOf("mod=")));
        for(int j=0;j<128;j++)many.append("mod=Z"+"a".repeat(79)+j+"|0|0|ok\n");
        many.append("inventory=ok\nstaged=0\nend\n");
        Review max=new Review(phone(),Probe.parse(many.toString()));
        assertEquals(128,max.probe.modules.size());
        Report.Paginator pages=new Report.Paginator(new Report(max,true));
        int i=0;
        while(pages.more()){
            Bitmap b=Bitmap.createBitmap(1190,1684,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(b);c.scale(2,2);pages.draw(c,++i);
            if(i==1||i==2||!pages.more()){
                try(FileOutputStream stream=new FileOutputStream("work/max"+i+".png")){
                    b.compress(Bitmap.CompressFormat.PNG,100,stream);}
            }
            b.recycle();assertTrue(i<40);
        }
        assertTrue(i>=5);
        System.out.println("128 modules rendered on "+i+" pages");
        Report.Paginator regular=new Report.Paginator(limited);
        i=0;
        while(regular.more()){
            Bitmap b=Bitmap.createBitmap(893,1263,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(b);c.scale(1.5f,1.5f);regular.draw(c,++i);
            try(FileOutputStream o=new FileOutputStream("work/report"+i+".png")){b.compress(Bitmap.CompressFormat.PNG,100,o);}
            b.recycle();assertTrue(i<10);
        }
    }
    @Test public void pdf() throws Exception {
        try(FileOutputStream o=new FileOutputStream("work/report.pdf")){new Report(sample(),false).save(o,true);}
        assertTrue(Files.size(Paths.get("work/report.pdf"))>2000);
    }
    static String conflictData()throws Exception {return Files.readString(Paths.get("work/conflicts"));}
    static Conflict.Log decode(String s,Probe p)throws Exception{
        return Conflict.Log.read(new ByteArrayInputStream(s.getBytes("UTF-8")),p);
    }
    @Test public void signalsAndRedaction() throws Exception {
        Probe p=Probe.parse(conflictData());
        assertTrue(p.granted());assertEquals(14,p.modules.size());
        Conflict a=new Conflict(p,null);
        assertEquals(12,a.active);assertEquals(12,a.scanned);assertEquals(2,a.excluded);
        assertEquals(1,a.agreements);assertTrue(a.partial);
        Set<Conflict.Kind> kinds=new HashSet<>();
        for(Conflict.Issue i:a.issues){
            kinds.add(i.kind);
            for(int n:i.owners)assertTrue(p.modules.get(n).enabled());
            if(i.kind==Conflict.Kind.FILE){
                assertEquals(2,i.owners.size());assertTrue(i.samples.contains("/vendor/etc/audio.xml"));
                assertTrue(i.participants(true,3).contains("AudioOne"));
                assertTrue(i.participants(true,3).contains("AudioTwo"));
            }
        }
        for(Conflict.Kind k:Conflict.Kind.values())if(!k.log())assertTrue(k.name(),kinds.contains(k));
        String path="/data/adb/modules/AudioOne/service.sh: ";
        Conflict.Log l=decode(path+"line 4: syntax error SECRET\n"+
                path+"syntax error\n"+path+"exec format error\n"+path+"x: permission denied\n"+
                path+"another: not found\n"+"/data/adb/modules/OfflineMod/service.sh: not found\n"+
                "/data/adb/modules/Unknown/service.sh: not found\n"+"/data/adb/modules/AudioOne/service.sh.bak: not found\n"+
                "/data/adb/modules/AudioOneX/service.sh: permission denied\n"+"No such file\n"+
                path+"/data/adb/modules/AudioTwo/service.sh: syntax error\n",p);
        assertEquals(5,l.lines);
        Review r=new Review(phone(),p,new Fuse(new Fuse.Bit[]{Fuse.Bit.ZERO,Fuse.Bit.NONE},p),new PlayCheck("مفعّل","مفعّل"),l);
        assertEquals(4,r.analysis.logged);assertTrue(r.analysis.issues.get(0).kind.log());
        for(boolean include:new boolean[]{false,true}){
            String text=new Report(r,include).text();
            for(String secret:new String[]{"SECRET","demo.sound","demo.tone","Header.ttf","SHOULD_NOT_EXIST","/data/adb/","audio.xml"})
                assertFalse(secret,text.contains(secret));
            assertTrue(text.contains("قراءات متعارضة"));assertTrue(text.contains("Play Integrity"));
            for(Probe.Module m:p.modules)assertEquals(include,text.contains(m.id));
        }
        try(FileOutputStream out=new FileOutputStream("work/conflicts.pdf")){new Report(r,false).save(out,true);}
    }
    @Test public void fuseEvidence() throws Exception {
        for(String s:new String[]{"0","0x0","0x00","\"0\""," 0X000 "})assertEquals(Fuse.Bit.ZERO,Fuse.Bit.parse(s));
        for(String s:new String[]{"1","0x01","0X1","01","\"1\""})assertEquals(Fuse.Bit.ONE,Fuse.Bit.parse(s));
        for(String s:new String[]{"11","2","0x10","0x","-1","0 1","garbage"})assertEquals(Fuse.Bit.INVALID,Fuse.Bit.parse(s));
        Fuse.Bit[] none={Fuse.Bit.NONE,Fuse.Bit.NONE};
        String raw=data();
        Probe p=Probe.parse(raw);assertTrue(p.granted());
        assertEquals(Fuse.Bit.ONE,new Fuse(none,p).result);
        assertEquals(4,new Fuse(none,p).count);
        assertEquals(Fuse.Bit.CONFLICT,new Fuse(new Fuse.Bit[]{Fuse.Bit.ZERO,Fuse.Bit.ONE},p).result);
        assertEquals(Fuse.Bit.CONFLICT,new Fuse(none,Probe.parse(raw.replace("knoxC=0x01","knoxC=1\nknoxC=0"))).result);
        assertEquals(Fuse.Bit.INVALID,new Fuse(none,Probe.parse(raw.replace("knoxB=1","knoxB=invalid"))).result);
        assertEquals(Fuse.Bit.NONE,new Fuse(none,new Probe(Probe.Status.NOT_RUN)).result);
        assertEquals(Fuse.Bit.ZERO,new Fuse(new Fuse.Bit[]{Fuse.Bit.ZERO,Fuse.Bit.NONE},new Probe(Probe.Status.DECLINED)).result);
        assertEquals(Fuse.Bit.NONE,new Fuse(none,Probe.parse(raw.replaceAll("knox[A-D]=.*\\n",""))).result);
    }
    @Test public void falsePositivesAndInvalidRecords()throws Exception {
        String h=data().split("mod=")[0],f="inventory=ok\nend\n";
        String first="mod=Music|0|0|ok\ncfg=shared=ok\nreplace=/system/a\nscope=ok\n";
        String next="mod=MusicPlus|0|0|ok\ncfg=shared=ok\ntarget=/system/album/item\nscope=ok\n";
        String off="mod=Other|1|0|ok\n";
        Probe p=Probe.parse(h+first+next+off+f);
        assertTrue(p.granted());Conflict a=new Conflict(p,null);assertFalse(a.partial);
        assertTrue(a.issues.isEmpty());assertEquals(1,a.agreements);
        for(String row:new String[]{"target=/system/../bad","target=/data/private","cfg=bad value","svc=bad space","svc=","scope=unexpected","replace=/system/s/./etc"})
            assertFalse(Probe.parse(h+"mod=A|0|0|ok\n"+row+"\n"+f).granted());
        for(String prefix:new String[]{first,off,""})
            assertFalse(Probe.parse(h+prefix+"cfg=shared=other\n"+f).granted());
        assertFalse(Probe.parse(h+first+first+f).granted());
        for(String input:new String[]{"%PDF ..","a\u0000b","x".repeat(1024*1024+1)})
            try{decode(input,p);fail();}catch(IOException expected){}
    }
    @Test public void scaleLimits()throws Exception{
        StringBuilder t=new StringBuilder(data().split("mod=")[0]);
        for(int i=0;i<120;i++){
            t.append("mod=Unit"+i+"|0|0|ok\n");
            for(int j=0;j<30;j++)t.append("target=/system/etc/folder"+j+"/item.xml\n");
            t.append("scope=ok\n");
        }
        t.append("inventory=ok\nend\n");
        Probe p=Probe.parse(t.toString());
        assertTrue(p.hasInventory());Conflict a=new Conflict(p,null);
        assertEquals(3600,a.paths);assertEquals(1,a.issues.size());
        assertEquals(30,a.issues.get(0).count);assertEquals(120,a.issues.get(0).owners.size());
    }
    @Test public void messageCategoriesAndReducedReport()throws Exception {
        assertEquals(AppMessage.ROOT,AppMessage.interpret("تَمَّ اكتشاف الرُّوت"));
        assertEquals(AppMessage.ROOT,AppMessage.interpret("تم الكشف عن الروت"));
        assertEquals(AppMessage.ROOT,AppMessage.interpret("This app does not work on rooted devices."));
        assertEquals(AppMessage.INTEGRITY,AppMessage.interpret("Play Integrity failed"));
        assertEquals(AppMessage.NETWORK,AppMessage.interpret("Play Integrity NETWORK_ERROR"));
        assertEquals(AppMessage.CERT,AppMessage.interpret("هذا الجهاز غير مُعتمَد"));
        assertEquals(AppMessage.RETRY,AppMessage.interpret("GOOGLE_SERVER_UNAVAILABLE"));
        assertEquals(AppMessage.STORE,AppMessage.interpret("Play Integrity PLAY_STORE_VERSION_OUTDATED"));
        assertEquals(AppMessage.SERVICES,AppMessage.interpret("PLAY_SERVICES_VERSION_OUTDATED"));
        for(String unclear:new String[]{"root cause","لم يتم اكتشاف الروت","No root detected","Device is not rooted","Root access required","غير معروف","-15",""})
            assertEquals(unclear,AppMessage.UNKNOWN,AppMessage.interpret(unclear));
        Probe p=Probe.fromSession(Files.readString(Paths.get("work/basic")),"",true);
        Review r=new Review(phone(),p);
        assertFalse(r.fuse.deep);assertTrue(r.analysis.issues.isEmpty());
        String text=new Report(r,false).text();
        assertTrue(text.contains("فحص مبسّط"));assertTrue(text.contains("لم تُجرَ المقارنة"));
        assertFalse(text.contains("لا تداخل ظاهر"));assertFalse(text.contains("GoodMod"));
        assertFalse(text.contains("لم يكتمل فحص جميع ملفاتها"));
        assertTrue(text.contains("الإجمالي 9"));
    }
}
