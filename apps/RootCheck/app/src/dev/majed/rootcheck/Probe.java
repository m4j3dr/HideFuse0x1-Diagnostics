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
    boolean basicOnly(){return "basic".equals(get("extra"));}
    boolean extraFailed(){return get("extra").startsWith("EXTRA-");}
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
        if(msg.contains("\nend\nRC/2\n")){
            if(!msg.endsWith("\ncomplete\n"))return invalid();
            return fromSession(msg,"",false);
        }
        return parseCore(msg,false);
    }
    private static Probe parseCore(String msg,boolean inventoryOnly) {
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
                if(inventoryOnly||!Fuse.accept(f,key,val))return invalid();
                continue;
            }
            if(key.equals("scope")||key.equals("declared")||key.equals("cfg")||
                    key.equals("svc")||key.equals("target")||key.equals("replace")){
                if(inventoryOnly||++facts>3900||current==null||!current.record(key,val,pool))return invalid();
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
    // RC/1 ends before any optional work. A truncated or invalid RC/2 can never
    // supply identity, inventory or enablement. Keep only complete owner groups.
    static Probe fromSession(String msg,String fault,boolean basic) {
        int end=msg.indexOf("\nend\n");
        if(end<0||end>20000||msg.length()>OUTPUT_LIMIT||msg.indexOf(0)>=0)return invalid();
        Probe core=parseCore(msg.substring(0,end+5),true);
        if(!core.granted())return core;
        String tail=msg.substring(end+5);
        Map<String,String> data=new HashMap<>(core.fields);
        List<Module> modules=new ArrayList<>(core.modules);
        if(!fault.isEmpty())data.put("extra",fault);
        else if(basic&&tail.isEmpty())data.put("extra","basic");
        else if(!basic&&tail.startsWith("RC/2\n")&&tail.endsWith("\ncomplete\n")){
            data.put("extended","1");
            if(!merge(tail.substring(5,tail.length()-9),data,modules))
                data.put("extra","EXTRA-RECORD");
        }else data.put("extra","EXTRA-DATA");
        return new Probe(Status.GRANTED,data,modules,"");
    }
    private static boolean merge(String body,Map<String,String> fields,List<Module> modules) {
        Map<String,Integer> owners=new HashMap<>(), pool=new HashMap<>();
        for(int i=0;i<modules.size();i++)if(modules.get(i).enabled())owners.put(modules.get(i).id,i);
        Set<Integer> seen=new HashSet<>(),bad=new HashSet<>();
        Integer index=null;
        boolean ok=true,inModules=false;
        int at=0,records=0;
        while(at<body.length()){
            int stop=body.indexOf('\n',at);
            if(stop<0||++records>4100){ok=false;if(index!=null)bad.add(index);break;}
            String line=body.substring(at,stop);
            at=stop+1;
            if(line.startsWith("owner=")){
                inModules=true;
                index=owners.get(line.substring(6));
                if(index==null)ok=false;
                else if(!seen.add(index))bad.add(index);
                continue;
            }
            int sep=line.indexOf('=');
            String key=sep>0?line.substring(0,sep):"",value=line.substring(sep+1);
            if(!inModules&&Fuse.field(key)){
                if(!Fuse.accept(fields,key,value)){Fuse.accept(fields,key,"invalid");ok=false;}
            }else if(index==null)ok=false;
            else if(!bad.contains(index)&&(line.length()>198||!modules.get(index).record(key,value,pool)))
                bad.add(index);
        }
        for(int i:owners.values()){
            Module m=modules.get(i);
            if(bad.contains(i)||m.scope.isEmpty()){
                // Drop even previously accepted facts for a malformed or duplicate owner.
                modules.set(i,new Module(new String[]{m.id,"0","0",m.problem}));
                ok=false;
            }
        }
        return ok;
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
    static final String EXTENSION="# RC2_READ_ONLY_EXTENSIONS\n";
    static String script(String full,boolean basic)throws IOException{
        int cut=full.indexOf(EXTENSION);
        if(cut<=0||cut!=full.lastIndexOf(EXTENSION))throw new IOException("script boundary");
        return basic?full.substring(0,cut)+"exit 0\n":full;
    }
    static Probe run(android.content.res.Resources res,boolean basic) throws InterruptedException {
        final String check;
        try { check=script(bounded(res.openRawResource(R.raw.diagnostic),20000),basic); }
        catch(Exception e){return new Probe(Status.ERROR,"APP-SCRIPT");}
        return SuSession.check(name -> new ProcessBuilder(name).start(),check,45000,basic);
    }
}
