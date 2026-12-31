package dev.majed.rootcheck;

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
            for(String desc:new String[]{"النتائج","التقرير","الإضافات","الجهاز","عن الفحص والخصوصية","فحص الفيوز","سلامة Google Play","التعارضات"}) {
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
    static void click(View target,String name) {
        View v=find(target,name);assertNotNull(name,v);assertTrue(name,v.isEnabled());assertTrue(name,v.performClick());
    }
    static Dialog dialog(MainActivity a)throws Exception{
        return field(a,"dialog",Dialog.class);
    }
    static void waitForSave(ScanSession s)throws Exception{
        for(int i=0;i<300&&s.saving;i++){Thread.sleep(30);ShadowLooper.idleMainLooper();}
        assertFalse(s.saving);
    }
    @Test public void activityAndExport() throws Exception {
        java.nio.file.Path requests=Paths.get("work/requests");
        Files.deleteIfExists(requests);
        ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a=c.get();ScanSession s=field(a,"session",ScanSession.class);waitDone(s);
        View v=field(a,"scroll",ScrollView.class);
        assertEquals(Probe.Status.NOT_RUN,s.last.probe.status);assertFalse(Files.exists(requests));
        snap(v,"home",824,1690);
        click(v,"فحص معمّق بالروت");
        Dialog d=dialog(a);assertTrue(d.isShowing());
        click(d.getWindow().getDecorView(),"إلغاء");assertFalse(d.isShowing());assertFalse(Files.exists(requests));
        click(v,"فحص معمّق بالروت");click(dialog(a).getWindow().getDecorView(),"طلب صلاحية الروت");
        assertTrue(s.running);
        c.recreate();a=c.get();
        s=field(a,"session",ScanSession.class);waitDone(s);
        assertEquals(Probe.Status.GRANTED,s.last.probe.status);
        assertEquals(1,Files.readAllLines(requests).size());
        assertEquals(9,s.last.probe.modules.size());
        v=field(a,"scroll",ScrollView.class);snap(v,"deep",824,1690);
        click(v,"الإضافات");snap(v,"module",824,1690);
        click(v,"الجهاز");snap(v,"device",824,1690);
        click(v,"النتائج");click(v,"التقرير");
        View screen=dialog(a).getWindow().getDecorView();
        snap(screen,"export",740,1080);
        assertFalse(((CheckBox)find(screen,"تضمين معرّفات الإضافات")).isChecked());
        click(screen,"نسخ نص التقرير");
        android.content.ClipboardManager clipboard=(android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
        String text=clipboard.getPrimaryClip().getItemAt(0).getText().toString();
        assertTrue(text.contains("UID 0"));assertFalse(text.contains("GoodMod"));
        for(boolean pdf:new boolean[]{false,true}){
            click(v,"التقرير");screen=dialog(a).getWindow().getDecorView();
            if(!pdf){CheckBox toggle=(CheckBox)find(screen,"تضمين معرّفات الإضافات"); assertTrue(toggle.isEnabled());toggle.performClick();assertTrue(toggle.isChecked());}
            click(screen,pdf?"حفظ بصيغة PDF":"حفظ بصيغة TXT");
            assertNotNull(s.pending);assertEquals(!pdf,s.pending.names);
            assertEquals(pdf,s.wantsPdf);
            ShadowActivity.IntentForResult picked=shadowOf(a).getNextStartedActivityForResult();
            assertEquals(Intent.ACTION_CREATE_DOCUMENT,picked.intent.getAction());
            assertEquals(pdf?"application/pdf":"text/plain",picked.intent.getType());
            assertTrue(picked.intent.getStringExtra(Intent.EXTRA_TITLE).endsWith(pdf?".pdf":".txt"));
            android.net.Uri uri=android.net.Uri.parse("content://tests/export/"+(pdf?"pdf":"txt"));
            ByteArrayOutputStream b=new ByteArrayOutputStream();
            shadowOf(a.getContentResolver()).registerOutputStream(uri,b);
            a.onActivityResult(picked.requestCode,Activity.RESULT_OK,new Intent().setData(uri));
            waitForSave(s);assertTrue("empty export",b.size()>512);
            if(pdf){
                assertTrue(b.toString("ISO-8859-1").startsWith("%PDF-"));
                Files.write(Paths.get("work/ui-saved.pdf"),b.toByteArray());
            } else assertTrue(b.toString("UTF-8").contains("GoodMod"));
            assertNull(s.pending);
        }
        click(v,"التقرير");click(dialog(a).getWindow().getDecorView(),"حفظ بصيغة TXT");
        a.onActivityResult(803,Activity.RESULT_CANCELED,null);
        assertNull(s.pending);assertFalse(s.saving);
        click(v,"الجهاز");click(v,"تحديث بيانات الجهاز دون روت");
        waitDone(s);assertEquals(Probe.Status.NOT_RUN,s.last.probe.status);
        assertEquals(1,Files.readAllLines(requests).size());
        c.pause().stop().destroy();
    }
    @Test @Config(qualifiers="ar-rSA-w320dp-h690dp-xhdpi")
    public void small()throws Exception{
        ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a=c.get();ScanSession s=field(a,"session",ScanSession.class);waitDone(s);
        s.last=new Review(ReportTest.phone(),new Probe(Probe.Status.DECLINED,"SU-DENIED"));a.render();
        snap(field(a,"scroll",ScrollView.class),"denied",640,1570);
        c.pause().stop().destroy();
    }
    @Test @Config(qualifiers="ar-rSA-w360dp-h780dp-xhdpi")
    public void helpAndPartialResult() throws Exception {
        ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a=c.get(); ScanSession s=field(a,"session",ScanSession.class);waitDone(s);
        View v=field(a,"scroll",ScrollView.class);
        for(Probe p:new Probe[]{new Probe(Probe.Status.UNAVAILABLE,"SU-ENOENT"),new Probe(Probe.Status.BLOCKED,"SU-EACCES")}) {
            s.last=new Review(ReportTest.phone(),p);a.render();
            snap(v,p.code,720,1580);
            assertTrue(new Report(s.last,false).text().contains(p.code));
            click(v,"فتح معلومات التطبيق");
            Intent intent=shadowOf(a).getNextStartedActivity();
            assertEquals(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,intent.getAction());
            assertEquals("package:dev.majed.rootcheck",intent.getDataString());
        }
        s.last=new Review(ReportTest.phone(),Probe.identityOnly(true,"SCAN-TIME"));a.render();
        snap(v,"partial",720,1580);
        assertNull(find(v,"فتح معلومات التطبيق"));
        String report=new Report(s.last,false).text();
        assertTrue(report.contains("الروت يعمل"));
        assertTrue(report.contains("UID 0"));
        assertTrue(report.contains("SCAN-TIME"));
        assertTrue(report.contains("1.1.1"));
        assertFalse(report.contains("سياسة SELinux"));
        assertFalse(report.contains("لم تظهر مشكلات"));
        c.pause().stop().destroy();
    }
    @Test @Config(qualifiers="ar-rSA-w360dp-h780dp-xhdpi")
    public void recoverInventoryAndInterpretMessage()throws Exception{
        java.nio.file.Path requests=Paths.get("work/requests");
        Files.deleteIfExists(requests);
        ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a=c.get(); ScanSession s=field(a,"session",ScanSession.class);waitDone(s);
        View v=field(a,"scroll",ScrollView.class);
        snap(v,"before",720,1550);
        click(v,"تشخيص رسالة رفض تطبيق");
        View d=dialog(a).getWindow().getDecorView();
        snap(d,"message",665,1200);
        EditText text=(EditText)find(d,"نص رسالة الرفض");
        assertFalse(text.isSaveEnabled());
        click(d,"تحليل الرسالة");assertNotNull(text.getError());
        text.setText("PRIVATE Root detected");
        click(d,"تحليل الرسالة");
        assertEquals(0,text.length());
        d=dialog(a).getWindow().getDecorView();
        snap(d,"advice",665,1500);
        assertFalse(new Report(s.last,false).text().contains("PRIVATE"));
        click(d,"التحقق الرسمي من السلامة");
        click(dialog(a).getWindow().getDecorView(),"إغلاق");
        assertFalse(Files.exists(requests));
        s.last=new Review(ReportTest.phone(),Probe.identityOnly(true,"SCAN-DATA"));a.render();
        click(v,"استعادة فحص الإضافات");
        click(dialog(a).getWindow().getDecorView(),"إلغاء");assertFalse(Files.exists(requests));
        click(v,"الإضافات");
        snap(v,"fix",720,1600);
        click(v,"استعادة فحص الإضافات");
        d=dialog(a).getWindow().getDecorView();snap(d,"recovery",665,1300);
        click(d,"بدء الاستعادة بالروت");waitDone(s);
        assertEquals(1,s.tab);assertTrue(s.last.probe.basicOnly());
        assertEquals(9,s.last.probe.modules.size());assertEquals(1,Files.readAllLines(requests).size());
        snap(v,"restored",720,1650);click(v,"التعارضات");
        assertNull(find(v,"تحليل سجل اختياري"));
        click(v,"بدء المقارنة بالروت");click(dialog(a).getWindow().getDecorView(),"طلب صلاحية الروت");
        waitDone(s);
        assertFalse(s.last.probe.basicOnly());assertTrue(s.last.fuse.deep);
        assertEquals(2,Files.readAllLines(requests).size());
        s.last=new Review(ReportTest.phone(),Probe.parse(Files.readString(Paths.get("work/fourteen"))));
        a.render();click(v,"الإضافات");snap(v,"fourteen",720,1670);
        assertNull(find(v,"عرض جميع الإضافات"));assertEquals(14,s.last.moduleRows(true).size());
        c.pause().stop().destroy();
    }
    @Test @Config(qualifiers="ar-rSA-w360dp-h780dp-xhdpi")
    public void integratedToolsAndLog()throws Exception {
        ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a=c.get();ScanSession s=field(a,"session",ScanSession.class);waitDone(s);
        View v=field(a,"scroll",ScrollView.class);
        snap(v,"normal",720,1500);
        click(v,"فحص الفيوز");
        View dial=dialog(a).getWindow().getDecorView();
        assertNotNull(find(dial,"تحقق معمّق بالروت"));
        click(dial,"إغلاق");
        click(v,"سلامة Google Play");dial=dialog(a).getWindow().getDecorView();
        assertNotNull(find(dial,"فتح متجر Play"));snap(dial,"play",670,1460);click(dial,"إغلاق");
        Probe p=Probe.parse(ReportTest.conflictData());
        s.last=new Review(ReportTest.phone(),p,new Fuse(new Fuse.Bit[]{Fuse.Bit.ZERO,Fuse.Bit.ONE},p),new PlayCheck("مفعّل","مفعّل"),null);
        a.render();snap(v,"integrated",720,1550);click(v,"فحص الفيوز");
        dial=dialog(a).getWindow().getDecorView();snap(dial,"knox",670,1470);
        assertNull(find(dial,"تحقق معمّق بالروت"));click(dial,"إغلاق");
        click(v,"الإضافات");click(v,"أدلة هذه الإضافة");
        assertTrue(s.filter>=0);assertEquals(3,s.tab);
        assertEquals(s.last.analysis.involvement[s.filter],s.last.analysis.forModule(s.filter).size());
        click(v,"عرض كل النتائج");assertEquals(-1,s.filter);click(v,"النتائج");
        click(v,"التعارضات");snap(v,"list",720,2500);
        click(v,"التالية");assertEquals(1,s.page);click(v,"السابقة");assertEquals(0,s.page);
        click(v,"تحليل سجل اختياري");click(dialog(a).getWindow().getDecorView(),"اختيار ملف نصي");
        ShadowActivity.IntentForResult picked=shadowOf(a).getNextStartedActivityForResult();
        assertEquals(Intent.ACTION_OPEN_DOCUMENT,picked.intent.getAction());
        android.net.Uri uri=android.net.Uri.parse("content://tests/log");
        shadowOf(a.getContentResolver()).registerInputStream(uri,new ByteArrayInputStream("/data/adb/modules/AudioOne/service.sh: syntax error".getBytes("UTF-8")));
        a.onActivityResult(picked.requestCode,Activity.RESULT_OK,new Intent().setData(uri));waitDone(s);
        assertEquals(1,s.last.analysis.log.lines);assertEquals(3,s.tab);
        snap(v,"withlog",720,2200);
        click(v,"إزالة نتائج السجل");waitDone(s);assertNull(s.last.analysis.log);
        c.pause().stop().destroy();
    }
}
