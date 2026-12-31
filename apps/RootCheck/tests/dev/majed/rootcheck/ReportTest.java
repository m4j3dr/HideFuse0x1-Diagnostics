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
}
