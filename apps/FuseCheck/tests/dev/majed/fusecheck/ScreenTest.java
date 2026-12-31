package dev.majed.fusecheck;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;
import static dev.majed.fusecheck.Fuse.*;
import static org.robolectric.Shadows.shadowOf;
import static org.robolectric.annotation.GraphicsMode.Mode.NATIVE;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="ar-rSA-w412dp-h915dp-xhdpi")
@GraphicsMode(NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class ScreenTest {
    @Before public void setUp() {
        ShadowBuild.setManufacturer("samsung");
        ShadowBuild.setModel("SM-S938B");
    }
    private static void snap(View v,String name, int width,int height) throws Exception {
        int w = View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY);
        int h = View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY);
        v.measure(w,h);v.layout(0,0,width,height);
        if(v instanceof ScrollView) {
            for(String desc:new String[]{"فحص معمّق بالروت","فحص عادي","نسخ تقرير الفحص","دليل التحقّق اليدوي من وضع التنزيل","عن الفحص والخصوصية"}) {
                View btn=find(v,desc);
                assertNotNull(name+" missing "+desc,btn);
                assertTrue(name+" collapsed button "+desc+" h="+btn.getHeight(),btn.getHeight()>=96);
                assertTrue(name+" narrow button "+desc,btn.getWidth()>=96);
            }
        }
        Bitmap bmp=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(bmp);
        c.drawColor(Color.parseColor("#090F19"));
        v.draw(c);
        try(FileOutputStream out=new FileOutputStream("work/"+name+".png")) {
            assertTrue(bmp.compress(Bitmap.CompressFormat.PNG,100,out));
        }
        bmp.recycle();
    }
    static <T> T field(Object owner, String name, Class<T> type) throws Exception {
        Field f=owner.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return type.cast(f.get(owner));
    }
    static View find(View v,String desc){
        if (desc.contentEquals(v.getContentDescription()==null?"":v.getContentDescription())) return v;
        if(v instanceof ViewGroup) {
            ViewGroup g=(ViewGroup)v;
            for(int k=0;k<g.getChildCount();k++) {
                View x=find(g.getChildAt(k),desc);if(x!=null)return x;
            }
        }
        return null;
    }
    static void waitDone(ScanSession s) throws InterruptedException {
        for(int n=0;n<200 && s.running;n++) {
            Thread.sleep(15);ShadowLooper.idleMainLooper();
        }
        assertFalse(s.running);
        assertNotNull(s.last);
    }
    static Fuse fake(String prop,String rootBit) {
        Batch normal=Batch.decode("@KF1-basic\n"+prop+"\n@KF2\n\n@KF-end\n",false);
        Batch r=(rootBit==null? Batch.stopped(Access.SKIPPED) :
              Batch.decode("@KF1-root\n"+rootBit+"\n@KF2\n\n@KF3\nandroidboot.warranty_bit = \""+rootBit+"\"\n@KF4\n\n@KF-end\n",true));
        return new Fuse(normal,r);
    }
    @Test public void screensAndConsent() throws Exception {
        java.nio.file.Path requests=Paths.get("work/requests");
        Files.deleteIfExists(requests);
        ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a=c.get();
        ScanSession s=field(a,"session",ScanSession.class);
        waitDone(s);
        assertFalse(Files.exists(requests));
        View main=field(a,"scroll",ScrollView.class);
        s.last=fake("",null);a.render();
        snap(main,"unknown",824,1690);
        View guide=find(main,"دليل التحقّق اليدوي من وضع التنزيل");
        assertNotNull(guide);guide.performClick();
        Dialog d=field(a,"dialog",Dialog.class);
        assertTrue(d.isShowing());
        snap(d.getWindow().getDecorView(),"guide",744,1530);
        d.dismiss();
        find(main,"فحص معمّق بالروت").performClick();
        d=field(a,"dialog",Dialog.class);assertTrue(d.isShowing());
        snap(d.getWindow().getDecorView(),"consent",744,930);
        find(d.getWindow().getDecorView(),"إلغاء").performClick();
        assertFalse(d.isShowing());
        assertFalse(Files.exists(requests));
        find(main,"فحص معمّق بالروت").performClick();
        d=field(a,"dialog",Dialog.class);
        find(d.getWindow().getDecorView(),"طلب صلاحية الروت").performClick();
        assertTrue(s.running);
        c.recreate();
        a=c.get();s=field(a,"session",ScanSession.class);waitDone(s);
        assertEquals(Access.SUCCESS,s.last.root.access);
        assertTrue("Rotation should retain the active probe", s.deep);
        assertEquals(Bit.ONE,s.last.overall);
        assertEquals(1,Files.readAllLines(requests).size());
        main=field(a,"scroll",ScrollView.class);
        s.last=fake("1","1");a.render();snap(main,"tripped",824,1690);
        find(main,"نسخ تقرير الفحص").performClick();
        android.content.ClipboardManager clip=(android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
        String report=clip.getPrimaryClip().getItemAt(0).getText().toString();
        assertTrue(report.contains("0x1") && report.contains("SM-S938B"));
        assertFalse(report.contains("androidboot.") || report.contains("serial") || report.contains("su -c"));
        s.last=fake("0","1");a.render();snap(main,"mixed",824,1690);
        assertEquals(Bit.CONFLICT,s.last.overall);
        s.last=fake("0",null);a.render();snap(main,"zero",824,1690);
        find(main,"فحص عادي").performClick();
        waitDone(s);
        assertEquals(Access.SKIPPED,s.last.root.access);
        assertEquals(1,Files.readAllLines(requests).size());
        c.pause().stop().destroy();
    }
    @Test @Config(qualifiers="ar-rSA-w320dp-h690dp-xhdpi")
    public void smallDisplay() throws Exception {
        ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a=c.get();
        ScanSession s=field(a,"session",ScanSession.class);
        waitDone(s);s.last=fake("0","1");a.render();
        snap(field(a,"scroll",ScrollView.class),"small",640,1680);
        c.pause().stop().destroy();
    }
    @Test @Config(qualifiers="en-rUS-w384dp-h830dp-xhdpi")
    public void deniedAndEnglish() throws Exception {
        ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a=c.get();
        ScanSession s=field(a,"session",ScanSession.class);
        waitDone(s);
        s.last=new Fuse(fake("1",null).basic,Batch.stopped(Access.DENIED));a.render();
        snap(field(a,"scroll",ScrollView.class),"denied",768,1560);
        c.pause().stop().destroy();
    }
}
