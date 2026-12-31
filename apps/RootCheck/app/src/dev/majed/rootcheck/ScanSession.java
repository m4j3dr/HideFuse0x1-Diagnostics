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
    int tab;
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
        if(running||saving||pending!=null||stopped)return;
        running=true;deep=useRoot;tab=0;showAll=false;redraw();
        worker.execute(()->{
            Probe result=new Probe(Probe.Status.NOT_RUN);
            if(useRoot){
                try {result=Probe.run(ctx.getResources());}
                catch(InterruptedException ex){Thread.currentThread().interrupt();return;}
                catch(RuntimeException ex){result=new Probe(Probe.Status.ERROR);}
            }
            final Review done=new Review(Device.read(ctx),result);
            ui.post(()->{
                if(stopped)return;
                running=false;last=done;redraw();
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
