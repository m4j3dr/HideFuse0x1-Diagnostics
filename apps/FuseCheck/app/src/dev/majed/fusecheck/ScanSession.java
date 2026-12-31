package dev.majed.fusecheck;

import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A single foreground measurement. Rotation can only reconnect to it, never ask for root again. */
final class ScanSession {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private MainActivity owner;
    private boolean stopped;
    boolean running, deep;
    Fuse last;
    void attach(MainActivity a) { owner=a; }
    void detach(boolean finish) {
        owner=null;
        if (finish) {
            stopped=true;
            worker.shutdownNow();
            last=null;
        }
    }
    void scan(boolean elevated) {
        if (running || stopped) return;
        running=true;
        deep=elevated;
        if (owner!=null) owner.render();
        worker.execute(() -> {
            Fuse.Batch ordinary=Fuse.Batch.stopped(Fuse.Access.ERROR);
            Fuse.Batch privileged=Fuse.Batch.stopped(elevated ? Fuse.Access.ERROR : Fuse.Access.SKIPPED);
            try {
                ordinary=Reader.read(false);
                if (elevated && !Thread.currentThread().isInterrupted()) privileged=Reader.read(true);
            } catch (InterruptedException end) {
                Thread.currentThread().interrupt();
                return;
            } catch (RuntimeException failure) {
                // Leave the error flag in place. Never infer 0 on any exceptional path.
            }
            final Fuse snapshot=new Fuse(ordinary,privileged);
            ui.post(() -> {
                if (stopped) return;
                running=false;
                last=snapshot;
                if (owner!=null) owner.render();
            });
        });
    }
}
