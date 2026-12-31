package dev.majed.rootcheck;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import static org.junit.Assert.*;
import static dev.majed.rootcheck.Probe.Status.*;

/** Local pipes and fixed simulated manager responses only. Never runs real su. */
public class SessionTest {
    private static final String SCRIPT="printf 'test request only'\n";
    private static String valid() throws Exception {return Files.readString(Paths.get("work/data"));}
    private static Process child(String command) throws IOException {
        return new ProcessBuilder("/bin/sh","-c",command).start();
    }
    private static Probe attempt(String response) throws Exception {
        return SuSession.check(name -> child(response),SCRIPT,3500);
    }
    private static Probe startError(Exception e,List<String> calls)throws Exception {
        return SuSession.check(name -> {
            calls.add(name);
            if(e instanceof SecurityException)throw (SecurityException)e;
            throw (IOException)e;
        },SCRIPT,3500);
    }
    @Test public void absolutePathAndStdin() throws Exception {
        List<String> calls=new ArrayList<>();
        Probe p=SuSession.check(name -> {
            calls.add(name);
            return child("/bin/cat >work/sent; /bin/cat work/data");
        },SCRIPT,3500);
        assertEquals(Collections.singletonList("/system/bin/su"),calls);
        assertEquals(SCRIPT,Files.readString(Paths.get("work/sent")));
        assertTrue(p.granted());assertFalse(p.incomplete());assertEquals(9,p.modules.size());
    }
    @Test public void pathFallbackOnlyWhenMissing() throws Exception {
        List<String> calls=new ArrayList<>();
        Probe p=SuSession.check(name->{
            calls.add(name);
            if(name.startsWith("/"))throw new IOException("error=2, No such file or directory");
            return child("/bin/cat >/dev/null; /bin/cat work/data");
        },SCRIPT,3500);
        assertTrue(p.granted()); assertEquals(Arrays.asList("/system/bin/su","su"),calls);
        calls.clear();p=startError(new IOException("Cannot run: error=2, broken"),calls);
        assertEquals(UNAVAILABLE,p.status);assertEquals("SU-ENOENT",p.code);assertEquals(2,calls.size());
    }
    @Test public void errorsAreDistinctAndPrivate() throws Exception {
        for(String error:new String[]{"error=13, Permission denied","EPERM (Operation not permitted)","error=1, Operation not permitted","EACCES"}) {
            List<String> calls=new ArrayList<>();
            Probe p=startError(new IOException(error+" SECRET"),calls);
            assertEquals(BLOCKED,p.status);assertEquals(1,calls.size()); assertFalse(p.code.contains("SECRET"));
        }
        List<String> calls=new ArrayList<>();
        Probe p=startError(new SecurityException("SECRET"),calls);
        assertEquals(BLOCKED,p.status);assertEquals(1,calls.size());assertEquals("SU-SECURITY",p.code);
        calls.clear();p=startError(new IOException("SECRET error=24, Too many open files"),calls);
        assertEquals(START_ERROR,p.status);assertEquals("SU-ERR-24",p.code);assertEquals(1,calls.size());
    }
    @Test public void denialStopsWithOneRequest()throws Exception {
        List<String> calls=new ArrayList<>();
        Probe p=SuSession.check(name->{calls.add(name);return child("echo 'Permission denied: SECRET' >&2; exit 1");},SCRIPT,3500);
        assertEquals(DECLINED,p.status);assertEquals(1,calls.size());assertEquals("SU-DENIED",p.code);
        assertFalse(p.granted());
        p=attempt("exit 41");assertEquals(EXITED,p.status);assertEquals("SU-EXIT-41",p.code);
        p=attempt("/bin/cat >/dev/null");assertEquals(INVALID,p.status);assertEquals("SU-EMPTY",p.code);
    }
    @Test public void independentIdentityAndMetadata() throws Exception {
        Probe p=attempt("/bin/cat >/dev/null; printf 'RC/1\\nuid=10333\\nend\\n'");
        assertEquals(NONROOT,p.status);
        p=attempt("/bin/cat >/dev/null; /usr/bin/head -n 4 work/data; exit 3");
        assertTrue(p.granted());assertTrue(p.incomplete());assertFalse(p.hasInventory());assertTrue(p.modules.isEmpty());
        p=attempt("/bin/cat >/dev/null; /usr/bin/head -n 2 work/data; exit 3");
        assertFalse(p.granted());
        for(String s:new String[]{valid().replace("euid=0","euid=22"),valid().replace("ready=1","uid=4"),valid()+valid(),
                "uid=0\n","RC/1\nuid=0\nend\n",valid().replace("verified=1","verified=0")}) {
            Files.writeString(Paths.get("work/bad"),s);
            p=attempt("/bin/cat >/dev/null; /bin/cat work/bad");
            assertFalse(p.granted());
        }
    }
    @Test public void stderrDrainedAndBannerIgnored()throws Exception {
        Probe p=attempt("/bin/cat >/dev/null; printf 'Welcome\\n'; /usr/bin/head -c 250000 /dev/zero >&2; /bin/cat work/data");
        assertTrue(p.granted());assertFalse(p.incomplete());assertEquals(9,p.modules.size());
        p=attempt("/bin/cat >/dev/null; /usr/bin/head -c 40000 /dev/zero; /bin/cat work/data");
        assertFalse(p.granted()); assertEquals(INVALID,p.status);
    }
    @Test public void timeoutBeforeAndAfterIdentity() throws Exception {
        for(boolean after:new boolean[]{false,true}){
            AtomicReference<Process> proc=new AtomicReference<>();
            Probe p=SuSession.check(name -> {
                Process c=child((after?"/usr/bin/head -n 4 work/data; ":"")+"exec /bin/sleep 6");
                proc.set(c);return c;
            },SCRIPT,500);
            if(after){
                assertTrue(p.granted());assertTrue(p.incomplete());assertEquals("SCAN-TIME",p.code);
            } else {
                assertEquals(TIMEOUT,p.status);assertFalse(p.granted());
            }
            assertTrue(proc.get().waitFor(2,java.util.concurrent.TimeUnit.SECONDS));
        }
    }
    @Test public void interruptionClosesSession()throws Exception {
        AtomicReference<Process> proc=new AtomicReference<>();
        AtomicReference<Throwable> result=new AtomicReference<>();
        Thread scan=new Thread(()->{
            try {SuSession.check(name->{Process c=child("exec /bin/sleep 8");proc.set(c);return c;},SCRIPT,45000);}
            catch(Throwable e){result.set(e);}
        });
        scan.start();
        for(int i=0;proc.get()==null&&i<100;i++)Thread.sleep(10);
        scan.interrupt();scan.join(2200);
        assertFalse(scan.isAlive());assertTrue(result.get() instanceof InterruptedException);
        assertTrue(proc.get().waitFor(2,java.util.concurrent.TimeUnit.SECONDS));
    }
    @Test public void inventorySurvivesExtensionFailure()throws Exception {
        String data=Files.readString(Paths.get("work/fourteen"));
        Probe normal=attempt("/bin/cat >/dev/null; /bin/cat work/fourteen");
        assertTrue(normal.hasInventory());assertFalse(normal.extraFailed());
        assertEquals(14,normal.modules.size());assertEquals(1,normal.disabled);
        assertEquals(0,normal.flagged);assertEquals(13,new Conflict(normal,null).scanned);
        assertFalse(new Conflict(normal,null).partial);
        Files.writeString(Paths.get("work/embedded"),data.replace("declared=Unit1\n","declared=Unit1\ncfg=a=RC/1\n"));
        assertTrue(attempt("/bin/cat >/dev/null; /bin/cat work/embedded").hasInventory());
        for(String ending:new String[]{"","RC/2\nowner=Unit1\n","RC/2\nowner=Unit1\nscope=ok\ncomplete\nnoise\n"}){
            Files.writeString(Paths.get("work/unfinished"),data.split("RC/2\n")[0]+ending);
            Probe p=attempt("/bin/cat >/dev/null; /bin/cat work/unfinished");
            assertTrue(p.hasInventory());assertEquals(14,p.modules.size());assertTrue(p.extraFailed());
            assertEquals("EXTRA-DATA",p.get("extra"));
            assertTrue(new Conflict(p,null).partial);
        }
        Probe timed=SuSession.check(name->child("/bin/cat >/dev/null; /bin/cat work/basic; exec /bin/sleep 4"),SCRIPT,500);
        assertEquals(9,timed.modules.size());assertEquals("EXTRA-TIME",timed.get("extra"));
        Probe exited=attempt("/bin/cat >/dev/null; /bin/cat work/basic; exit 33");
        assertEquals("EXTRA-EXIT-33",exited.get("extra"));assertTrue(exited.hasInventory());
        Probe limit=attempt("/bin/cat >/dev/null; /bin/cat work/basic; /usr/bin/head -c 850000 /dev/zero | /usr/bin/tr '\\000' x");
        assertEquals("EXTRA-LIMIT",limit.get("extra"));assertTrue(limit.hasInventory());
        for(String key:new String[]{"uid=0","euid=99","verified=1","RC/1"}){
            Files.writeString(Paths.get("work/spoof"),data.replace("owner=Unit1\n",key+"\n"));
            assertFalse(attempt("/bin/cat >/dev/null; /bin/cat work/spoof").granted());
        }
    }
    @Test public void isolatedMalformedExtensionAndBasicMode()throws Exception {
        String data=Files.readString(Paths.get("work/fourteen"));
        for(String invalid:new String[]{"declared=ok|Unit1","target=/system/../bad","cfg=not a key","owner=Unit1","scope=bad"}){
            Probe p=Probe.parse(data.replace("declared=Unit1\n","target=/system/ignored\n"+invalid+"\n"));
            assertTrue(p.hasInventory());assertEquals("EXTRA-RECORD",p.get("extra"));
            assertEquals(14,p.modules.size());assertEquals(12,new Conflict(p,null).scanned);
            assertEquals("ONE",p.get("knoxC"));
            for(Probe.Module m:p.modules)if(m.id.equals("Unit1")){
                assertTrue(m.files.isEmpty());assertTrue(m.scope.isEmpty());
            }
        }
        Probe badBit=Probe.parse(data.replace("knoxA=0x1","knoxA=oops"));
        assertEquals(13,new Conflict(badBit,null).scanned);
        assertEquals("INVALID",badBit.get("knoxA"));
        String full=Files.readString(Paths.get("app/res/raw/diagnostic.sh"));
        assertEquals(full,Probe.script(full,false));
        String basic=Probe.script(full,true);
        assertEquals(full.substring(0,full.indexOf(Probe.EXTENSION))+"exit 0\n",basic);
        assertFalse(basic.contains("scan_extra"));assertFalse(basic.contains("warranty"));
        Probe p=SuSession.check(name->child("/bin/cat > work/sent-basic; /bin/cat work/basic"),basic,3500,true);
        assertTrue(p.basicOnly());assertTrue(p.hasInventory());assertFalse(p.extraFailed());
        assertEquals(basic,Files.readString(Paths.get("work/sent-basic")));
    }
}
