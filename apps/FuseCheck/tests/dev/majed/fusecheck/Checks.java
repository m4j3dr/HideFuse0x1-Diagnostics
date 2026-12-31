package dev.majed.fusecheck;
import static dev.majed.fusecheck.Fuse.*;
import static dev.majed.fusecheck.Fuse.Bit.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class Checks {
    private static int checks;
    static void is(Object actual,Object expected) {
        checks++;
        if (!Objects.equals(actual,expected)) throw new AssertionError("#"+checks+": got "+actual+" needed "+expected);
    }
    static Batch b(String a, String b) {
        return Batch.decode("@KF1-basic\n"+a+"\n@KF2\n"+b+"\n@KF-end\n",false);
    }
    static Batch r(String a, String b,String c,String d) {
        return Batch.decode("\n@KF1-root\n"+a+"\n@KF2\n"+b+"\n@KF3\n"+c+
                "\n@KF4\n"+d+"\n@KF-end\n",true);
    }
    static String shell(boolean root, String uid, String metadata, String line) throws Exception {
        Path temp=Files.createTempDirectory("fixture");
        Files.writeString(temp.resolve("bootconfig"),metadata);
        Files.writeString(temp.resolve("cmdline"),line);
        String script=(root ? Reader.ROOT : Reader.BASIC)
                .replace("/system/bin/id -u","printf '"+uid+"'")
                .replace("/system/bin/getprop ro.boot.warranty_bit","printf '1\\n'")
                .replace("/system/bin/getprop ro.warranty_bit","printf '\\n'")
                .replace("/system/bin/grep","/usr/bin/grep").replace("/system/bin/tr","/usr/bin/tr")
                .replace("/proc/bootconfig","bootconfig").replace("/proc/cmdline","cmdline");
        Process p=new ProcessBuilder("/bin/sh","-c",script).directory(temp.toFile()).start();
        String out=new String(p.getInputStream().readAllBytes(),StandardCharsets.UTF_8);
        is(p.waitFor(),root && !uid.equals("0") ? 43:0);
        for(String file:new String[]{"bootconfig","cmdline"})Files.delete(temp.resolve(file));
        Files.delete(temp);
        return out;
    }
    public static void main(String[] args) throws Exception {
        for(String s:new String[]{"0","0X0","000"," 0x00 ","\"0\"","\t0 "}) is(Bit.parse(s),ZERO);
        for(String s:new String[]{"1","0X1","01"," 0x01 ","\"0x1\"","\t1 "}) is(Bit.parse(s),ONE);
        for(String s:new String[]{"11","2","-1","0x","00x1","0 1","0.1","true","0x10","null","0x1x","0x0/0x1","0x1\"","\"","\"\"","\"1\" bad","!","١"}) is(Bit.parse(s),INVALID);
        is(Bit.parse(null),NONE);is(Bit.parse("  "),NONE);
        is(b("0","1").access,Access.SUCCESS);
        Batch empty=Batch.stopped(Access.SKIPPED);
        is(new Fuse(b("",""),empty).overall,NONE);
        is(new Fuse(b("0","1"),empty).overall,CONFLICT);
        is(new Fuse(b("0", "garbage"),empty).overall,INVALID);
        is(new Fuse(b("1", ""),r("0","","","")).overall,CONFLICT);
        is(new Fuse(b("1", ""),r("1","","androidboot.warranty_bit = \"0\"","")).overall,CONFLICT);
        is(new Fuse(b("", ""),r("","","androidboot.warranty_bit = \"0x01\"","")).overall,ONE);
        is(new Fuse(b("", ""),r("","","","androidboot.warranty_bit=0")).overall,ZERO);
        is(new Fuse(b("0", ""),r("","","","androidboot.warranty_bit=3")).overall,INVALID);
        is(new Fuse(b("", ""),r("","","","androidboot.warranty_bit=0\nandroidboot.warranty_bit=1")).overall,CONFLICT);
        is(new Fuse(b("", ""),r("","","androidboot.warranty_bit=","")).overall,INVALID);
        is(new Fuse(b("", ""),r("","","androidboot.anything=0","")).overall,INVALID);
        is(new Fuse(b("", ""),r("","","","")).overall,NONE);
        for(Access a:Access.values()) if(a!=Access.SUCCESS) {
            is(new Fuse(b("1",""),Batch.stopped(a)).overall,ONE);
            is(new Fuse(b("",""),Batch.stopped(a)).overall,NONE);
            is(new Fuse(b("1",""),Batch.stopped(a)).valid,1);
        }
        for(String raw:new String[]{"0","\n@KF1-root\n0\n@KF2\n0\n","@KF1-basic\n0\n@KF2\n1\n@KF-end\n","@KF1-root\n0\n@KF3\n@KF2\n@KF4\n@KF-end\n","x".repeat(4500),"",null})
            is(Batch.decode(raw,true).access, Access.ERROR);
        String meta="androidboot.serialno = \"private\"\n androidboot.warranty_bit = \"0x01\"\nandroidboot.warranty_bit_other=0\n";
        String line="androidboot.notes=private androidboot.warranty_bit=1 unrelated=private";
        String basic=shell(false,"1000",meta,line);
        is(Batch.decode(basic,false).get(0),ONE);is(Batch.decode(basic,false).validCount(),1);
        is(shell(true,"2000",meta,line),"");
        String s=shell(true,"0",meta,line);
        is(s.contains("private"),false);
        Batch full=Batch.decode(s,true);
        is(full.validCount(),3);is(full.get(2),ONE);is(full.get(3),ONE);
        is(new Fuse(b("1",""),full).overall,ONE);
        is(new Fuse(b("1",""),Batch.decode(shell(true,"0",meta,"androidboot.warranty_bit=0"),true)).overall,CONFLICT);
        System.out.println("OK  "+checks+" checks: reporting, conflicts, missing values, bound, access, filtered shell fixtures");
    }
}
