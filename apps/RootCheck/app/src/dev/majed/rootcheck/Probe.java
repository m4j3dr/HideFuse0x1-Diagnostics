package dev.majed.rootcheck;

import java.io.*;
import java.util.*;

final class Probe {
    static final int OUTPUT_LIMIT=820000;
    enum Status { NOT_RUN, GRANTED, UNAVAILABLE, BLOCKED, START_ERROR, DECLINED, EXITED, NONROOT, TIMEOUT, INVALID, ERROR }
    static final class Module {
        final String id, problem;
        final boolean disabled, pending;
        final Set<String> files=new LinkedHashSet<>(),replace=new LinkedHashSet<>(),services=new LinkedHashSet<>();
        final Map<String,Integer> properties=new LinkedHashMap<>();
        final Set<String> repeated=new HashSet<>();
        String scope="",declared="";
        boolean enabled(){return !disabled&&!pending&&!id.equals("?");}
        boolean record(String key,String value,Map<String,Integer> pool){
            if(!enabled()||!scope.isEmpty())return false;
            switch(key) {
                case "scope":
                    if(!value.equals("ok")&&!value.equals("partial"))return false;
                    scope=value;return true;
                case "declared":
                    if(!declared.isEmpty()||!value.matches("[A-Za-z0-9_.-]{1,84}"))return false;
                    declared=value;return true;
                case "cfg":
                    int sep=value.indexOf('=');
                    if(value.length()>190||sep<1||!value.matches("[A-Za-z0-9_.-]+=[ -~]*"))return false;
                    String name=value.substring(0,sep),v=value.substring(sep+1);
                    // Intern values only during this parse. Keep opaque ordinals, never raw values.
                    Integer token=pool.get(v);
                    if(token==null) {token=pool.size();pool.put(v,token);}
                    Integer old=properties.put(name,token);
                    if(old!=null&&!old.equals(token))repeated.add(name);
                    return true;
                case "svc":
                    if(!value.matches("[a-zA-Z0-9_.@+-]{1,96}"))return false;
                    services.add(value);return true;
                case "target":case "replace":
                    if(value.length()>180||!value.matches("/(system|vendor|product|system_ext|odm|oem)(/[a-zA-Z0-9_.,@+=-]+)*"))return false;
                    if(value.contains("/../")||value.contains("/./")||value.endsWith("/..")||value.endsWith("/."))return false;
                    if(value.matches("/system/(vendor|product|system_ext|odm|oem)(/.*)?"))value=value.substring(7);
                    if(key.equals("target"))files.add(value);else replace.add(value);
                    return true;
                default:return false;
            }
        }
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
    final String code;
    final List<Module> modules;
    private final Map<String,String> fields;
    final int pending, disabled, flagged;
    Probe(Status s) { this(s,s==Status.NOT_RUN || s==Status.GRANTED ? "" : "SU-"+s.name()); }
    Probe(Status s,String code) { this(s,new HashMap<>(),new ArrayList<>(),code); }
    static Probe identityOnly(boolean verifiedTwice,String code) {
        Map<String,String> f=new HashMap<>();
        f.put("uid","0");
        if(verifiedTwice)f.put("euid","0");
        return new Probe(Status.GRANTED,f,new ArrayList<>(),code);
    }
    boolean incomplete(){ return granted()&&!code.isEmpty(); }
    private Probe(Status s,Map<String,String> f, List<Module> m,String diagnostic) {
        code=diagnostic;status=s;fields=Collections.unmodifiableMap(f);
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
        if(input==null || input.length()>OUTPUT_LIMIT || input.indexOf(0)>=0)return invalid();
        String msg=input.replace("\r\n","\n");
        if(!msg.startsWith("RC/1\n")||!msg.endsWith("\nend\n"))return invalid();
        String[] lines=msg.split("\n",-1);
        Map<String,String> f=new HashMap<>();
        List<Module> items=new ArrayList<>();
        Map<String,Integer> pool=new HashMap<>();
        Set<String> ids=new HashSet<>();int facts=0;Module current=null;
        for(int i=1;i<lines.length-2;i++) {
            String l=lines[i];
            int sep=l.indexOf('=');
            if(sep<1 || l.length()>198)return invalid();
            String key=l.substring(0,sep), val=l.substring(sep+1);
            if(key.equals("mod")){
                if(items.size()>=128)return invalid();
                String[] a=val.split("\\|",-1);
                if(a.length!=4||!a[0].matches("[A-Za-z0-9_.-]{1,84}|\\?")||!a[1].matches("[01]")||
                        !a[2].matches("[01]")||!a[3].matches(META))return invalid();
                if(!a[0].equals("?")&&!ids.add(a[0]))return invalid();
                current=new Module(a);items.add(current);continue;
            }
            if(Fuse.field(key)){
                if(!Fuse.accept(f,key,val))return invalid();
                continue;
            }
            if(key.equals("scope")||key.equals("declared")||key.equals("cfg")||
                    key.equals("svc")||key.equals("target")||key.equals("replace")){
                if(++facts>3900||current==null||!current.record(key,val,pool))return invalid();
                continue;
            }
            if(f.containsKey(key))return invalid();
            String allowed;
            switch(key) {
                case "verified":allowed="1";break;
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
        for(String needed:new String[]{"verified","ready","se","policy","data","reason","inventory"})
            if(!f.containsKey(needed))return invalid();
        if("unknown".equals(f.get("inventory")) && !items.isEmpty())return invalid();
        if(f.containsKey("staged")&&Integer.parseInt(f.get("staged"))>128)return invalid();
        return new Probe(Status.GRANTED,f,items,"");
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
    // Only the fixed resource inside the signed APK is sent. Never accept commands from intents.
    static Probe run(android.content.res.Resources res) throws InterruptedException {
        final String check;
        try { check=bounded(res.openRawResource(R.raw.diagnostic),20000); }
        catch(Exception e){return new Probe(Status.ERROR,"APP-SCRIPT");}
        return SuSession.check(name -> new ProcessBuilder(name).start(),check,45000);
    }
}
