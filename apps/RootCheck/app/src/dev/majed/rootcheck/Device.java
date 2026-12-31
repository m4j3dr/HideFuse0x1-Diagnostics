package dev.majed.rootcheck;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;
import android.system.Os;
import android.os.StatFs;
import android.os.SystemClock;
import java.util.Locale;

final class Device {
    final String model, android, patch, arch, kernel;
    final long free,total,ramFree,ramTotal,minutes,time;
    final boolean lowRam;
    static String safe(String raw,int size) {
        if(raw==null)return "—";
        String value=raw.replaceAll("[^a-zA-Z0-9_+. /-]","").trim();
        if(value.length()==0)return "—";
        return value.substring(0,Math.min(size,value.length()));
    }
    Device(String[] publicInfo,long[] metrics,boolean low) {
        model=safe(publicInfo[0],42);android=safe(publicInfo[1],15);patch=safe(publicInfo[2],16);
        arch=safe(publicInfo[3],20);kernel=safe(publicInfo[4],50);
        free=metrics[0];total=metrics[1];ramFree=metrics[2];ramTotal=metrics[3];minutes=metrics[4];
        lowRam=low;time=System.currentTimeMillis();
    }
    static Device read(Context ctx) {
        long free=-1,total=-1,ram=-1,full=-1;
        boolean low=false;
        try {
            StatFs fs = new StatFs(ctx.getFilesDir().getAbsolutePath());
            free=fs.getAvailableBytes();total=fs.getTotalBytes();
        }catch(RuntimeException ignored){}
        try {
            ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
            ((ActivityManager)ctx.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(info);
            ram=info.availMem;full=info.totalMem;low=info.lowMemory;
        }catch(RuntimeException ignored){}
        String kernel="";
        try {kernel=Os.uname().release;} catch (Exception ignored) {}
        return new Device(new String[]{Build.MODEL,Build.VERSION.RELEASE,Build.VERSION.SECURITY_PATCH,
                Build.SUPPORTED_ABIS.length>0?Build.SUPPORTED_ABIS[0]:"",kernel},
                new long[]{free,total,ram,full,SystemClock.elapsedRealtime()/60000},low);
    }
    static String storage(long b) {
        return b<0 ? "—" : String.format(Locale.US,"%.1f GiB",b/1073741824.0);
    }
    static String usage(long f, long t) {
        if(f<0||t<=0||f>t)return "غير متاح";
        return String.format(Locale.US,"%.1f / %.1f GiB",f/1073741824.0,t/1073741824.0);
    }
    String uptime() {
        return String.format(Locale.US,"%dd %02dh %02dm",minutes/1440,(minutes/60)%24,minutes%60);
    }
}
