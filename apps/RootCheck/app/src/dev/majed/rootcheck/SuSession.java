package dev.majed.rootcheck;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.*;
import java.util.regex.*;
import static dev.majed.rootcheck.Probe.Status.*;

/** One user-initiated read-only session. No file probes before exec, no retry after launch. */
final class SuSession {
    private SuSession() {}
    interface Launcher { Process start(String name) throws IOException; }

    private static final Pattern ERRNO=Pattern.compile("\\b(?:error|errno)\\s*[=:]\\s*([0-9]{1,4})\\b");
    private static Probe failedStart(IOException error) {
        String number="";
        for(Throwable e=error;e!=null;e=e.getCause()) {
            String s=String.valueOf(e.getMessage()).toLowerCase(Locale.ROOT);
            Matcher m=ERRNO.matcher(s);
            if(m.find()) number=m.group(1);
            if("13".equals(number)||s.contains("eacces")||s.contains("permission denied"))
                return new Probe(BLOCKED,"SU-EACCES");
            if("1".equals(number)||s.contains("eperm")||s.contains("operation not permitted"))
                return new Probe(BLOCKED,"SU-EPERM");
            if("2".equals(number)||s.contains("enoent")||s.contains("no such file or directory"))
                return new Probe(UNAVAILABLE,"SU-ENOENT");
        }
        return new Probe(START_ERROR,number.isEmpty()?"SU-START":"SU-ERR-"+number);
    }

    static Probe check(Launcher launcher,String script,long millis) throws InterruptedException {
        return check(launcher,script,millis,false);
    }
    static Probe check(Launcher launcher,String script,long millis,boolean basic) throws InterruptedException {
        if(Thread.currentThread().isInterrupted()) throw new InterruptedException();
        Process process;
        try {
            // Some managers implement this path at exec time. File.exists() is not authoritative.
            try { process=launcher.start("/system/bin/su"); }
            catch(IOException first) {
                Probe failure=failedStart(first);
                if(failure.status!=UNAVAILABLE)return failure;
                // Only if no process was started. An explicit denial is always final.
                if(Thread.currentThread().isInterrupted()) throw new InterruptedException();
                process=launcher.start("su");
            }
        } catch(SecurityException e){return new Probe(BLOCKED,"SU-SECURITY");}
          catch(IOException e){return failedStart(e);}
        return communicate(process,script,millis,basic);
    }

    // Drain both pipes continuously, even after the memory cap. Never save raw stderr.
    private static final class Capture implements Runnable {
        final InputStream source;
        private final ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        private final int limit;
        volatile boolean overflow, failed;
        Capture(InputStream in,int cap){source=in;limit=cap;}
        @Override public void run() {
            try(InputStream in=source) {
                byte[] buf=new byte[2048];int count;
                while((count=in.read(buf))!=-1) {
                    int keep=Math.min(count,limit-bytes.size());
                    if(keep>0)bytes.write(buf,0,keep);
                    if(keep<count)overflow=true;
                }
            } catch(IOException e){failed=true;}
        }
        String text(){return new String(bytes.toByteArray(),StandardCharsets.UTF_8);}
    }
    private static Thread worker(String name,Runnable job) {
        Thread t=new Thread(job,name);t.setDaemon(true);t.start();return t;
    }
    private static void close(Closeable c){try{c.close();}catch(IOException ignored){}}
    private static Probe communicate(final Process p,final String script,long millis,boolean basic) throws InterruptedException {
        Capture out=new Capture(p.getInputStream(),Probe.OUTPUT_LIMIT);
        Capture err=new Capture(p.getErrorStream(),4096);
        final OutputStream input=p.getOutputStream();
        // Writing can also block while the permission dialog is up. Keep it off the waiter.
        FutureTask<Boolean> writer=new FutureTask<>(()->{
            try(OutputStream dest=input) {
                dest.write(script.getBytes(StandardCharsets.UTF_8));
                dest.flush();
                return true;
            } catch(IOException e){return false;}
        });
        Thread stdout=null,stderr=null,sender=null;
        try {
            stdout=worker("rc-output",out);stderr=worker("rc-errors",err);
            sender=worker("rc-input",writer);
            boolean done=p.waitFor(millis,TimeUnit.MILLISECONDS);
            if(!done) p.destroyForcibly();
            // Allow a bounded drain after exit. Never wait indefinitely on inherited pipes.
            long deadline=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(1000);
            for(Thread t:new Thread[]{stdout,stderr,sender}){
                long left=deadline-System.nanoTime();
                if(left>0)t.join(1+TimeUnit.NANOSECONDS.toMillis(left));
            }
            boolean sent=false;
            try {sent=writer.isDone()&&writer.get();}
            catch(ExecutionException ignored){}
            return result(out.text(),err.text(),done?p.exitValue():-1,!done,
                    out.overflow,out.failed||stdout.isAlive(),sent,basic);
        } finally {
            if(p.isAlive())p.destroyForcibly();
            writer.cancel(true);
            if(stdout!=null)stdout.interrupt();
            if(stderr!=null)stderr.interrupt();
            if(sender!=null)sender.interrupt();
            close(input);close(out.source);close(err.source);
        }
    }

    private static final String ONE="RC/1\nuid=0\nverified=1\n", TWO="RC/1\nuid=0\neuid=0\nverified=1\n";
    private static final Pattern DENIED=Pattern.compile("(?i)\\b(denied|not allowed|rejected|not permitted)\\b");
    private static Probe result(String raw,String err,int exit,boolean timeout,
                                boolean overflow,boolean failedRead,boolean sent,boolean basic) {
        String msg=raw.replace("\r\n","\n");
        int start=msg.indexOf("RC/1\n");
        boolean unique=start>=0&&start<=1024&&(start==0||msg.charAt(start-1)=='\n')
                &&msg.indexOf("\nRC/1\n",start)<0&&msg.indexOf(0)<0;
        if(unique)msg=msg.substring(start);
        boolean twice=msg.startsWith(TWO);
        boolean proof=unique&&(twice||msg.startsWith(ONE));
        if(proof) {
            // A second identity or a repeated frame makes the whole result untrustworthy.
            String tail="\n"+msg.substring(twice?TWO.length():ONE.length());
            if(tail.contains("\nuid=")||tail.contains("\neuid=")||tail.contains("\nverified="))
                return new Probe(INVALID,"SU-FRAME");
            String fault=timeout?"TIME":overflow?"LIMIT":exit!=0?"EXIT-"+exit:failedRead?"PIPE":"";
            Probe parsed=Probe.fromSession(msg,fault.isEmpty()?"":"EXTRA-"+fault,basic);
            if(parsed.granted())return parsed;
            return Probe.identityOnly(twice,"SCAN-"+(fault.isEmpty()?"DATA":fault));
        }
        if(timeout)return new Probe(TIMEOUT,"SU-TIME");
        if(overflow)return new Probe(INVALID,"SU-LIMIT");
        if(unique&&Probe.parse(msg).status==NONROOT)return new Probe(NONROOT,"SU-UID");
        if(!unique&&(DENIED.matcher(err).find()||DENIED.matcher(raw).find()))
            return new Probe(DECLINED,"SU-DENIED");
        if(exit!=0)return new Probe(EXITED,"SU-EXIT-"+exit);
        if(failedRead||!sent)return new Probe(ERROR,"SU-PIPE");
        return new Probe(INVALID,raw.trim().isEmpty()?"SU-EMPTY":"SU-FRAME");
    }
}
