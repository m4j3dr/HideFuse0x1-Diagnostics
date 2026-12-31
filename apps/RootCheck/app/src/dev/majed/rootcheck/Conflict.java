package dev.majed.rootcheck;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import static dev.majed.rootcheck.Review.*;
import dev.majed.rootcheck.Probe.Module;

/** Compare declarations, not package names. No observations from unrelated processes. */
final class Conflict {
    enum Kind {
        SYNTAX("خطأ في نص الإقلاع","ورد في السجل","ورد خطأ في صياغة سكربت الإضافة.","راجع توافق الإصدار مع مدير الروت واستخدم إصدارًا مصحّحًا من المطوّر."),
        MISSING("ملف أو أمر مفقود","ورد في السجل","أبلغ سكربت الإضافة عن ملف أو أمر غير موجود.","راجع متطلبات الإصدار وتأكد من اكتمال حزمة الإضافة من مصدرها الأصلي."),
        ACCESS("تعذّر الوصول","ورد في السجل","سجّل سكربت الإضافة منع الوصول.","راجع توافق الإضافة مع نظامك. أبقِ الحماية مفعّلة وأرسل نوع الخطأ لمطوّرها."),
        FORMAT("صيغة غير متوافقة","ورد في السجل","سُجّل خطأ في صيغة ملف تنفيذي.","تحقّق من دعم الحزمة لمعمارية المعالج وإصدار أندرويد في تبويب الجهاز."),
        ID("معرّف مكرّر","قرينة قوية","تحمل مجلدات مختلفة المعرّف نفسه في ملفات التعريف.","راجع مصدر الحزمتين وإصداريهما قبل أي تحديث. لا تحذف المجلدات يدويًا."),
        PROP("قيم مختلفة لإعداد واحد","قرينة قوية","تضبط إضافات مختلفة الخاصية نفسها بقيم متباينة في system.prop.","راجع إعدادات الإضافات واختر إضافة واحدة لإدارة الوظيفة المشتركة."),
        SELF("قيم متناقضة داخل إضافة","قرينة قوية","تكرر تعريف إعداد بقيم مختلفة في ملف system.prop نفسه.","راجع إصدار الحزمة وإعداداتها، وأبلغ المطوّر عن التعريف المكرّر."),
        INIT("خدمة مكرّرة","قرينة قوية","تعرّف ملفات الإقلاع خدمة بالاسم نفسه.","راجع ما إذا كانت إحدى الإضافات تستبدل الأخرى عمدًا. تحقّق من متطلبات الخدمتين."),
        REPLACE("استبدال مجلد مشترك","تداخل محتمل","تطلب إضافة استبدال مجلد يضم ملفات من إضافة أخرى.","راجع خيارات تركيب المجلدات وتوافق الحزمتين مع مدير الروت."),
        TYPE("ملف ومجلد في مسار واحد","قرينة قوية","هناك ملف في موضع تحتاج إليه إضافة أخرى كمجلد.","تحقّق من إصدار الحزمتين ودعمهما لتقسيم ملفات الجهاز."),
        FILE("مسار ملف مشترك","تداخل محتمل","تقدّم أكثر من إضافة ملفًا في المسار نفسه. لم تُقارن محتويات الملفات.","راجع وظيفة الملف والإضافات. إذا ظهر عطل، اختبر تغييرًا واحدًا قابلًا للتراجع."),
        META("خلل في ملف التعريف","فحص مباشر","ملف التعريف يحتاج إلى مراجعة.","راجع حالة الإضافة وتحقّق من سلامة الحزمة الأصلية قبل إعادة تثبيتها.");
        final String label,category,evidence,advice;
        Kind(String l,String c,String e,String a){label=l;category=c;evidence=e;advice=a;}
        boolean log(){return ordinal()<=FORMAT.ordinal();}
        int rank(){return log()?0:this==META?3:this==FILE||this==REPLACE?2:1;}
    }

    /** Persist only a category, a participant index and counts for an optional log. */
    static final class Log {
        final Map<Integer,EnumMap<Kind,Integer>> hits=new TreeMap<>();
        int lines;
        private static final Pattern PATH=Pattern.compile("(?:^|[\\s:'\"(=])/data/adb/modules/([A-Za-z0-9_.-]{1,84})/(post-fs-data|service|boot-completed|post-mount|late-load)\\.sh(?=[:\\s\\[\\]'\"]|$)");
        static Log read(InputStream source,Probe p) throws IOException {
            if(source==null)throw new IOException();
            String text=Probe.bounded(source,1024*1024);
            if(text.indexOf(0)>=0||text.startsWith("%PDF")||text.indexOf('\ufffd')>=0)throw new IOException();
            Map<String,Integer> known=new HashMap<>();
            for(int i=0;i<p.modules.size();i++)if(p.modules.get(i).enabled())known.put(p.modules.get(i).id,i);
            Log log=new Log();
            try(BufferedReader br=new BufferedReader(new StringReader(text))){
                String line;
                while((line=br.readLine())!=null){
                    if(line.length()>4096)continue;
                    Matcher m=PATH.matcher(line);
                    if(!m.find())continue;
                    Integer at=known.get(m.group(1));int end=m.end();
                    if(at==null||m.find())continue;
                    String tail=line.substring(end).toLowerCase(Locale.ROOT);
                    Kind kind=null;
                    if(tail.contains("syntax error")||tail.contains("unexpected token")||tail.contains("unterminated"))kind=Kind.SYNTAX;
                    else if(tail.contains("exec format error")||tail.contains("wrong elf class"))kind=Kind.FORMAT;
                    else if(tail.contains("permission denied")||tail.contains("operation not permitted"))kind=Kind.ACCESS;
                    else if(tail.contains("not found")||tail.contains("no such file or directory"))kind=Kind.MISSING;
                    if(kind==null)continue;
                    EnumMap<Kind,Integer> byType=log.hits.get(at);
                    if(byType==null){byType=new EnumMap<>(Kind.class);log.hits.put(at,byType);}
                    byType.put(kind,byType.getOrDefault(kind,0)+1);log.lines++;
                }
            }
            return log;
        }
    }
    static final String CAVEAT="تحدّد المقارنة مواضع التداخل في الملفات المقروءة. لا تثبت أن الإضافات حُمّلت أو أن إحداها سبّبت العطل.";
    static final String ACTION="قبل تغيير أي شيء، احفظ نسخة احتياطية وتأكد من وجود وسيلة استعادة. راجع اعتماد الإضافات على بعضها. اختبر إضافة اختيارية واحدة من المدير ثم أعد الفحص وقارن العَرَض. تجنّب تغيير إضافات الإقلاع والحماية.";
    final class Issue {
        final Kind kind;
        final List<Integer> owners;
        final List<String> samples=new ArrayList<>();
        int count;
        Issue(Kind k,Set<Integer> participants){kind=k;owners=new ArrayList<>(participants);}
        String participants(boolean names,int max){
            StringBuilder b=new StringBuilder();
            for(int i=0;i<owners.size()&&i<max;i++){
                if(i>0)b.append("، ");
                b.append(owner(owners.get(i),names));
            }
            if(owners.size()>max)b.append(" و").append(owners.size()-max).append(" أخرى");
            return b.toString();
        }
        String detail(){
            String s=kind==Kind.META?probe.modules.get(owners.get(0)).detail():kind.evidence;
            if(kind.log())s+=" عدد الأسطر المطابقة "+count+".";
            else if(count>1)s+=" تكرّر التداخل في "+count+" مواضع.";
            return s;
        }
        Row row(boolean names){
            return new Row(WARN,kind.label,kind.category,participants(names,3)+"\n"+detail()+" "+kind.advice);
        }
    }
    private final Probe probe;
    final Log log;
    final List<Issue> issues=new ArrayList<>();
    private final Map<String,Issue> buckets=new LinkedHashMap<>();
    final int[] involvement;
    int active,scanned,paths,props,services,agreements,strong,potential,logged,excluded,metadata;
    boolean partial;
    Conflict(Probe p,Log context) {
        probe=p;log=context;involvement=new int[p.modules.size()];
        if(!p.hasInventory()||p.basicOnly())return;
        partial="partial".equals(p.get("inventory"))||p.extraFailed();
        Map<String,Set<Integer>> ids=new TreeMap<>(),fileMap=new TreeMap<>(),masks=new TreeMap<>(),settings=new TreeMap<>(),init=new TreeMap<>();
        for(int i=0;i<p.modules.size();i++){
            Module m=p.modules.get(i);
            if(!m.enabled()){excluded++;if("?".equals(m.id))partial=true;continue;}
            active++;
            if(!"ok".equals(m.scope))partial=true;
            if(!m.scope.isEmpty())scanned++;
            if(m.needsReview())add(Kind.META,Collections.singleton(i),null,1);
            if(!m.declared.isEmpty())put(ids,m.declared,i);
            for(String s:m.files)put(fileMap,s,i);
            for(String s:m.replace)put(masks,s,i);
            for(String s:m.properties.keySet())put(settings,s,i);
            for(String s:m.repeated)add(Kind.SELF,Collections.singleton(i),null,1);
            for(String s:m.services)put(init,s,i);
            paths+=m.files.size();props+=m.properties.size();services+=m.services.size();
        }
        duplicate(ids,Kind.ID);duplicate(init,Kind.INIT);duplicate(fileMap,Kind.FILE);
        for(Map.Entry<String,Set<Integer>> e:settings.entrySet()) {
            if(e.getValue().size()<2)continue;
            Set<Integer> tokens=new HashSet<>();
            for(int i:e.getValue())tokens.add(p.modules.get(i).properties.get(e.getKey()));
            if(tokens.size()>1)add(Kind.PROP,e.getValue(),null,1);else agreements++;
        }
        // Check complete path components, never substrings such as /etc/a vs /etc/abc.
        for(Map.Entry<String,Set<Integer>> entry:fileMap.entrySet()){
            String path=entry.getKey();
            int last=path.lastIndexOf('/');
            while(last>0){
                String parent=path.substring(0,last);
                overlap(masks.get(parent),entry.getValue(),Kind.REPLACE,parent);
                overlap(fileMap.get(parent),entry.getValue(),Kind.TYPE,parent);
                last=path.lastIndexOf('/',last-1);
            }
        }
        if(log!=null)for(Map.Entry<Integer,EnumMap<Kind,Integer>> byId:log.hits.entrySet())
            for(Map.Entry<Kind,Integer> hit:byId.getValue().entrySet())
                add(hit.getKey(),Collections.singleton(byId.getKey()),null,hit.getValue());
        issues.addAll(buckets.values());
        Collections.sort(issues,(a,b)->{
            int c=Integer.compare(a.kind.rank(),b.kind.rank());
            if(c==0)c=Integer.compare(b.count,a.count);
            if(c==0)c=a.kind.compareTo(b.kind);
            return c;
        });
        for(Issue x:issues){
            if(x.kind.log())logged++;
            else if(x.kind.rank()==1)strong++;else if(x.kind==Kind.META)metadata++;else potential++;
            for(int i:x.owners)involvement[i]++;
        }
    }
    String owner(int i,boolean names){
        Module m=probe.modules.get(i);
        return names&&!m.id.equals("?")?"\u2066"+m.id+"\u2069":"الإضافة "+(i+1);
    }
    private static void put(Map<String,Set<Integer>> map,String value,int i){
        Set<Integer> indexes=map.get(value);
        if(indexes==null){indexes=new TreeSet<>();map.put(value,indexes);}
        indexes.add(i);
    }
    private void overlap(Set<Integer> a,Set<Integer> b,Kind kind,String key){
        if(a==null)return;
        if(a.size()==1&&b.size()==1&&a.equals(b))return;
        Set<Integer> both=new TreeSet<>(a);both.addAll(b);
        add(kind,both,key,1);
    }
    private void duplicate(Map<String,Set<Integer>> map,Kind k){
        for(Map.Entry<String,Set<Integer>> entry:map.entrySet())if(entry.getValue().size()>1)
            add(k,entry.getValue(),entry.getKey(),1);
    }
    private void add(Kind k,Set<Integer> ids,String sample,int amount){
        String group=k.name()+ids.toString();
        Issue issue=buckets.get(group);
        if(issue==null){issue=new Issue(k,ids);buckets.put(group,issue);}
        if(sample!=null&&issue.samples.size()<3&&!issue.samples.contains(sample))issue.samples.add(sample);
        issue.count+=amount;
    }
    List<Issue> forModule(int index){
        if(index<0)return issues;
        List<Issue> selected=new ArrayList<>();
        for(Issue issue:issues)if(issue.owners.contains(index))selected.add(issue);
        return selected;
    }
    String priority(boolean names){
        if(issues.isEmpty())return "";
        Issue top=issues.get(0);
        String label=top.kind.log()?"أول خطأ مرتبط بالسجل":top.kind==Kind.META?"ملف تعريف للمراجعة":"ابدأ بالمقارنة";
        return label+"\n"+top.participants(names,3)+"\n"+top.kind.label;
    }
    String coverage(){
        return "الإضافات المفحوصة من المفعّلة "+scanned+" / "+active+". المسارات "+paths+"، والإعدادات "+props+"، وتعريفات الخدمات "+services+"."
                +(metadata>0?" ملاحظات على ملفات التعريف "+metadata+".":"")
                +(agreements>0?" استُبعد "+agreements+" من الإعدادات المتطابقة.":"")
                +(partial?" التغطية جزئية بسبب حدود القراءة أو روابط أو بيانات غير متاحة.":"");
    }
    String summary(){
        if(active==0)return "لا توجد إضافات مفعّلة قابلة للمقارنة ضمن المجلدات المتاحة.";
        if(scanned==0)return "اكتملت قراءة القائمة فقط. أعد الفحص المعمّق لمقارنة الملفات والإعدادات.";
        if(issues.isEmpty())return partial?"لم يظهر تداخل ضمن الجزء المقروء.":"لم يظهر تداخل في التعريفات المقروءة.";
        return "راجع الأدلة والحلول قبل تغيير أي إضافة.";
    }
    List<Row> reportRows(boolean names){
        List<Row> rows=new ArrayList<>();
        rows.add(new Row(INFO,"تغطية المقارنة",partial?"جزئية":"ضمن حدود الفحص",coverage()));
        if(!issues.isEmpty())rows.add(new Row(INFO,"أولوية المراجعة","بحسب الدليل",priority(names)+"\n"+CAVEAT));
        if(log!=null)rows.add(new Row(INFO,"سجل اختاره المستخدم",log.lines+" أسطر مطابقة","قد يعود السجل إلى تشغيل سابق. لا يتضمن التقرير نصوص السجل."));
        for(int i=0;i<Math.min(40,issues.size());i++)rows.add(issues.get(i).row(names));
        if(issues.size()>40)rows.add(new Row(INFO,"اختصار التقرير","أول 40 نتيجة","تتوفر بقية النتائج داخل التطبيق."));
        if(!issues.isEmpty())rows.add(new Row(INFO,"خطوة التحقق","تجربة واحدة",ACTION));
        return rows;
    }
}
