package dev.majed.fusecheck;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import static dev.majed.fusecheck.Fuse.Access;
import static dev.majed.fusecheck.Fuse.Batch;

final class Reader {
    // No command in this class is built from device data, UI text, intents or user input.
    private static final String PROPS =
            "/system/bin/getprop ro.boot.warranty_bit\n" +
            "printf '\\n@KF2\\n'\n" +
            "/system/bin/getprop ro.warranty_bit\n";
    private static final String END = "printf '\\n@KF-end\\n'\n";
    static final String BASIC =
            "printf '@KF1-basic\\n'\n" + PROPS + END;
    // Ask for a single noninteractive run. Filter the two boot sources before returning
    // any output to the application. Do not collect serial numbers or other boot flags.
    static final String ROOT =
            "[ \"$(/system/bin/id -u)\" = 0 ] || exit 43\n" +
            "printf '@KF1-root\\n'\n" + PROPS +
            "printf '\\n@KF3\\n'\n" +
            "/system/bin/grep -E '^[[:space:]]*androidboot[.]warranty_bit[[:space:]]*=' /proc/bootconfig\n" +
            "printf '\\n@KF4\\n'\n" +
            "/system/bin/tr ' ' '\\n' < /proc/cmdline | /system/bin/grep '^androidboot[.]warranty_bit='\n" +
            END;

    private static String limited(InputStream source) throws IOException {
        try (InputStream in=source; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[512];
            int n;
            while ((n=in.read(buffer))!=-1) {
                if (out.size()+n>4096) throw new IOException("output limit");
                out.write(buffer,0,n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
    static Batch read(boolean root) throws InterruptedException {
        final Process p;
        try {
            ProcessBuilder pb = root ? new ProcessBuilder("su","-c",ROOT)
                                     : new ProcessBuilder("/system/bin/sh","-c",BASIC);
            pb.redirectError(new File("/dev/null"));
            p = pb.start();
        } catch (IOException | SecurityException e) {
            return Batch.stopped(root ? Access.NO_TOOL : Access.ERROR);
        }
        FutureTask<String> output = new FutureTask<>(() -> limited(p.getInputStream()));
        try {
            p.getOutputStream().close();
            Thread pump = new Thread(output,"fuse-read");
            pump.setDaemon(true);
            pump.start();
            if (!p.waitFor(root ? 35 : 4,TimeUnit.SECONDS)) return Batch.stopped(Access.TIMED_OUT);
            if (p.exitValue()!=0) return Batch.stopped(root ? Access.DENIED : Access.ERROR);
            return Batch.decode(output.get(2,TimeUnit.SECONDS),root);
        } catch (InterruptedException interrupted) {
            throw interrupted;
        } catch (Exception e) {
            return Batch.stopped(Access.ERROR);
        } finally {
            if (p.isAlive()) p.destroyForcibly();
            output.cancel(true);
            try { p.getInputStream().close(); } catch(IOException ignored) {}
            try { p.getErrorStream().close(); } catch(IOException ignored) {}
        }
    }
}
