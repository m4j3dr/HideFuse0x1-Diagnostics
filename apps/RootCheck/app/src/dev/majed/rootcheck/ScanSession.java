package dev.majed.rootcheck;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.util.concurrent.*;

final class ScanSession {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Context ctx;
    private MainActivity owner;
    private boolean stopped;
    boolean running,deep,saving,showAll;
    int tab,page,filter=-1;
    boolean importing;
    Report pending;
    boolean wantsPdf;
    Review last;
    ScanSession(Context context){ctx=context.getApplicationContext();}
    void attach(MainActivity a){owner=a;}
    void detach(boolean finish){
        owner=null;
        if(finish) {
            stopped=true;
            if(saving)worker.shutdown();else worker.shutdownNow();
            last=null;pending=null;
        }
    }
    void redraw(){if(owner!=null)owner.render();}
    void scan(boolean useRoot) {
        scan(useRoot,false);
    }
    void scan(boolean useRoot,boolean basic) {
        if(running||saving||pending!=null||stopped)return;
        running=true;deep=useRoot;tab=basic?1:0;page=0;filter=-1;showAll=false;redraw();
        worker.execute(()->{
            Probe result=new Probe(Probe.Status.NOT_RUN);
            if(useRoot){
                try {result=Probe.run(ctx.getResources(),basic);}
                catch(InterruptedException ex){Thread.currentThread().interrupt();return;}
                catch(RuntimeException ex){result=new Probe(Probe.Status.ERROR);}
            }
            Fuse.Bit[] plain;
            try {plain=Fuse.basic();}
            catch(InterruptedException ex){Thread.currentThread().interrupt();return;}
            catch(RuntimeException ex){plain=new Fuse.Bit[]{Fuse.Bit.NONE,Fuse.Bit.NONE};}
            final Review done=new Review(Device.read(ctx),result,new Fuse(plain,result),PlayCheck.read(ctx),null);
            ui.post(()->{
                if(stopped)return;
                running=false;last=done;redraw();
            });
        });
    }
    void evidence(Uri uri) {
        if(stopped||running||saving||pending!=null||last==null||!last.probe.hasInventory()||last.probe.basicOnly())return;
        final Review base=last;
        running=importing=true;tab=3;page=0;filter=-1;redraw();
        worker.execute(()->{
            Review result=null;
            try{
                Conflict.Log log=null;
                if(uri!=null){
                    try(InputStream in=ctx.getContentResolver().openInputStream(uri)){
                        log=Conflict.Log.read(in,base.probe);
                    }
                }
                result=new Review(base.phone,base.probe,base.fuse,base.play,log);
            }catch(IOException|RuntimeException invalid){ /* leave the previous snapshot intact */ }
            final Review updated=result;
            ui.post(()->{
                if(stopped)return;
                running=importing=false;
                if(updated!=null)last=updated;
                redraw();
                if(updated==null&&owner!=null)owner.message("تعذّرت قراءة الملف. اختر سجلًا نصيًا بصيغة UTF-8 لا يتجاوز ١ ميبيبايت.");
            });
        });
    }
    void export(Uri uri, Report report,boolean pdf) {
        saving=true;redraw();
        worker.execute(()->{
            boolean success=false;
            try(OutputStream out=ctx.getContentResolver().openOutputStream(uri,"wt")){
                if(out==null)throw new IOException();
                report.save(out,pdf);success=true;
            }catch(Exception e){success=false;}
            final boolean saved=success;
            ui.post(()->{
                if(stopped)return;
                saving=false;redraw();
                if(owner!=null)owner.message(saved?"حُفظ التقرير في المكان الذي اخترته":"تعذّر حفظ التقرير. اختر موقعًا آخر أو جرّب التقرير النصي.");
            });
        });
    }
}
