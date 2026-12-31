package dev.majed.fusecheck;
final class AccessCheck {
    public static void main(String[] args) throws Exception {
        long start=System.currentTimeMillis();
        Fuse.Batch res=Reader.read(true);
        if(!res.access.name().equals(args[0]))throw new AssertionError(res.access+" vs "+args[0]);
        if (res.validCount()!=0) throw new AssertionError("stale result");
        System.out.println("OK "+args[0]+" "+(System.currentTimeMillis()-start)+" ms");
    }
}
