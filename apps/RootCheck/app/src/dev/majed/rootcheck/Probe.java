package dev.majed.rootcheck;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

final class Probe {
    enum Status { NOT_RUN, GRANTED, UNAVAILABLE, DECLINED, NONROOT, TIMEOUT, INVALID, ERROR }
    static final class Module {
        final String id, problem;
        final boolean disabled, pending;
        Module(String[] parts) {
            id=parts[0];disabled=parts[1].equals("1");pending=parts[2].equals("1");problem=parts[3];
        }
        String detail() {
            switch (problem) {
                case "ok": return "اجتاز ملف التعريف الفحوص الأساسية.";
                case "folder": return "تعذّر عرض معرّف هذا المجلد.";
                case "unreadable": return "تعذّرت قراءة ملف التعريف ضمن حدود الفحص.";
                case "missing": return "ملف التعريف مفقود. تأكد أن هذا المجلد يخص إضافة.";
                case "empty": return "ملف التعريف فارغ.";
                case "identity": return "معرّف الإضافة مفقود أو مكرّر.";
                case "mismatch": return "معرّف الإضافة يختلف عن اسم المجلد.";
                case "name": return "اسم الإضافة مفقود في ملف التعريف.";
                case "version": return "رقم الإصدار مفقود أو غير رقمي.";
                case "lines": return "ملف التعريف يستخدم نهايات أسطر ويندوز.";
                default: return "تعذّر تقييم الملف.";
            }
        }
        boolean needsReview(){return !problem.equals("ok");}
        String state(){ return pending? "بانتظار الإزالة":disabled? "معطّلة":"مفعّلة في الإعدادات"; }
    }
    final Status status;
    final List<Module> modules;
    private final Map<String,String> fields;
    final int pending, disabled, flagged;
    Probe(Status s) { this(s,new HashMap<>(),new ArrayList<>()); }
    private Probe(Status s,Map<String,String> f, List<Module> m) {
        status=s;fields=Collections.unmodifiableMap(f);
        int rm=0,off=0,bad=0;
        for(Module a:m) {
            if(a.pending) rm++;else if(a.disabled) off++;
            if(a.needsReview())bad++;
        }
        pending=rm;disabled=off;flagged=bad;
        Collections.sort(m,(a,b)-> {
            int p=Boolean.compare(b.needsReview(),a.needsReview());
            return p==0?a.id.compareToIgnoreCase(b.id):p;
        });
        modules=Collections.unmodifiableList(m);
    }
    boolean granted(){ return status==Status.GRANTED; }
    String get(String k){String s=fields.get(k);return s==null?"":s;}
    boolean hasInventory(){ return granted() && (get("inventory").equals("ok")||get("inventory").equals("partial")); }
    String policy(){
        String a=get("se"),b=get("policy");
        String c="1".equals(b)?"Enforcing":"0".equals(b)?"Permissive":"";
        if(!a.isEmpty()&&!c.isEmpty()&&!a.equals(c)) return "تعارض";
        if(!a.isEmpty()) return a;
        return c.isEmpty()?"غير متاح":c;
    }
    static final String META="ok|folder|unreadable|missing|empty|identity|mismatch|name|version|lines";
    static Probe invalid(){return new Probe(Status.INVALID);}
    static Probe parse(String input) {
        if(input==null || input.length()>32768 || input.indexOf(0)>=0)return invalid();
        String msg=input.replace("\r\n","\n");
        if(!msg.startsWith("RC/1\n")||!msg.endsWith("\nend\n"))return invalid();
        String[] lines=msg.split("\n",-1);
        Map<String,String> f=new HashMap<>();
        List<Module> items=new ArrayList<>();
        for(int i=1;i<lines.length-2;i++) {
            String l=lines[i];
            int sep=l.indexOf('=');
            if(sep<1 || l.length()>135)return invalid();
            String key=l.substring(0,sep), val=l.substring(sep+1);
            if(key.equals("mod")){
                if(items.size()>=128)return invalid();
                String[] a=val.split("\\|",-1);
                if(a.length!=4||!a[0].matches("[A-Za-z0-9_.-]{1,84}|\\?")||!a[1].matches("[01]")||
                        !a[2].matches("[01]")||!a[3].matches(META))return invalid();
                items.add(new Module(a));continue;
            }
            if(f.containsKey(key))return invalid();
            String allowed;
            switch(key) {
                case "uid":case "euid": allowed="[0-9]{1,10}";break;
                case "se": allowed="Enforcing|Permissive|Disabled|";break;
                case "policy":case "ready": allowed="[01]?";break;
                case "reason": allowed="normal|panic|thermal|watchdog|unknown";break;
                case "data": allowed="rw|ro|unknown";break;
                case "inventory":allowed="unknown|partial|ok";break;
                case "staged":allowed="[0-9]{1,3}";break;
                default:return invalid();
            }
            if(!val.matches(allowed))return invalid();
            f.put(key,val);
        }
        if(!f.containsKey("uid"))return invalid();
        if(!"0".equals(f.get("uid")) || (f.containsKey("euid")&&!"0".equals(f.get("euid"))))
            return new Probe(Status.NONROOT);
        for(String needed:new String[]{"ready","se","policy","data","reason","inventory"})
            if(!f.containsKey(needed))return invalid();
        if("unknown".equals(f.get("inventory")) && !items.isEmpty())return invalid();
        if(f.containsKey("staged")&&Integer.parseInt(f.get("staged"))>128)return invalid();
        return new Probe(Status.GRANTED,f,items);
    }
    static String bounded(InputStream stream, int n) throws IOException {
        try (InputStream source=stream; ByteArrayOutputStream target=new ByteArrayOutputStream()){
            byte[] data=new byte[2048];int count;
            while((count=source.read(data))!=-1) {
                if(target.size()+count>n)throw new IOException("size");
                target.write(data,0,count);
            }
            return target.toString("UTF-8");
        }
    }
    // The only permitted command is the unmodified signed resource. No parameters from intents.
    static Probe run(android.content.res.Resources res) throws InterruptedException {
        String check;
        try { check=bounded(res.openRawResource(R.raw.diagnostic),12288); }
        catch(Exception e){return new Probe(Status.ERROR);}
        final Process proc;
        try {
            proc=new ProcessBuilder("su","-c",check).redirectError(new File("/dev/null")).start();
        } catch(IOException | SecurityException e) {return new Probe(Status.UNAVAILABLE);}
        FutureTask<String> output=new FutureTask<>(()->bounded(proc.getInputStream(),32768));
        try {
            proc.getOutputStream().close();
            Thread t=new Thread(output,"result-reader");t.setDaemon(true);t.start();
            if(!proc.waitFor(45, TimeUnit.SECONDS))return new Probe(Status.TIMEOUT);
            if(proc.exitValue()!=0)return new Probe(Status.DECLINED);
            return parse(output.get(2,TimeUnit.SECONDS));
        } catch(InterruptedException e){throw e;}
        catch(Exception e){return new Probe(Status.ERROR);}
        finally{
            if(proc.isAlive())proc.destroyForcibly();
            output.cancel(true);
            try{proc.getInputStream().close();}catch(IOException ignored){}
            try{proc.getErrorStream().close();}catch(IOException ignored){}
        }
    }
}
