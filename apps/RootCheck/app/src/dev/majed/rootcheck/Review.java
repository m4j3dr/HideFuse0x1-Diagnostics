package dev.majed.rootcheck;

import java.text.SimpleDateFormat;
import java.util.*;
import static dev.majed.rootcheck.Probe.Status.*;

final class Review {
    static final int OK=0, INFO=1, WARN=2, FAIL=3;
    static final String MAIN="نتائج الفحص", SYSTEM="بيانات الجهاز", MODULES="تفاصيل الإضافات";
    static final class Row {
        final String name,value,text;
        final int severity;
        Row(int s,String n,String v,String t){severity=s;name=n;value=v;text=t;}
        String tag(){
            return severity==FAIL ? "مشكلة" : severity==WARN?"تنبيه":severity==OK?"سليم":"معلومة";
        }
    }
    final Probe probe;
    final Device phone;
    final List<Row> findings=new ArrayList<>(), device=new ArrayList<>();
    final String title, summary;
    int alerts=0,errors=0;
    private void add(int severity,String name,String val,String detail) {
        findings.add(new Row(severity,name,val,detail));
        if(severity==WARN)alerts++;
        if(severity==FAIL)errors++;
    }
    private void info(String name,String value){device.add(new Row(INFO,name,value,""));}
    static final String CAUTION="علامات الإضافات توضّح إعداداتها فقط. لا تثبت تحميلها أو وجود تعارض بينها.";
    static final String PLAIN="لم يُطلب الروت. الفحص الحالي يقتصر على بيانات الجهاز المتاحة.";
    Review(Device d,Probe p) {
        probe=p;phone=d;
        switch(p.status) {
            case GRANTED:
                add(OK,"صلاحية الروت","UID 0",p.get("euid").equals("0") ?
                        "تطابقت هوية الأمر مع هوية العملية الفعلية." :
                        "نُفّذ أمر الروت بنجاح. تعذّر التحقق من مصدر ثانٍ لهوية العملية.");
                break;
            case UNAVAILABLE:add(FAIL,"الوصول إلى الروت","غير متاح","تعذّر بدء أداة su. تأكد من عمل مدير الروت ومن إتاحة الصلاحية لهذا التطبيق.");break;
            case NONROOT:add(FAIL,"هوية العملية","دون صلاحية","لم يعمل الأمر بهوية الروت. راجع ملف الصلاحيات الخاص بفاحص الروت في المدير.");break;
            case DECLINED:add(FAIL,"طلب الروت","لم يكتمل","قد يكون الطلب مرفوضًا أو توقف الأمر بخطأ. راجع قرار الإذن وسجل الطلب في مدير الروت.");break;
            case TIMEOUT:add(WARN,"مدة الفحص","انتهت المهلة","لم يكتمل الطلب خلال ٤٥ ثانية. افتح مدير الروت وتحقق من نافذة الإذن ثم أعد المحاولة.");break;
            case INVALID:case ERROR:add(WARN,"استجابة الروت","غير مكتملة","تعذّر التحقق من الاستجابة. أعد المحاولة بعد اكتمال تشغيل الجهاز.");break;
            default:add(INFO,"الوصول إلى الروت","لم يُختبر","ابدأ الفحص المعمّق للتحقق من الصلاحية والإضافات وحالة الإقلاع.");
        }
        if(p.granted()) {
            String sel=p.policy();
            if(sel.equals("Enforcing"))add(OK,"سياسة SELinux",sel,"النظام يطبّق قيود الوصول.");
            else if(sel.equals("Permissive")||sel.equals("Disabled"))add(WARN,"سياسة SELinux",sel,"سياسة الحماية غير مُطبّقة بالكامل. راجع إعدادات النظام والنواة مع مطوّر الروم.");
            else add(WARN,"سياسة SELinux",sel,"لم نتمكن من تأكيد وضع الحماية. راجع حالة النظام.");
            String m=p.get("data");
            if(m.equals("ro"))add(FAIL,"قسم البيانات","للقراءة فقط","قد يتعذّر حفظ التغييرات. احتفظ بنسخة احتياطية وافحص التخزين قبل تحديث الإضافات.");
            else if(m.equals("rw"))add(OK,"قسم البيانات","قراءة وكتابة","تسمح خيارات التركيب بالكتابة. لم ينشئ الفحص ملفًا تجريبيًا.");
            else add(INFO,"قسم البيانات","غير متاح","تعذّرت معرفة وضع تركيب قسم البيانات.");
            String ready=p.get("ready");
            add(ready.equals("1")?OK:ready.equals("0")?WARN:INFO,"اكتمال الإقلاع",
                    ready.equals("1")?"مكتمل":ready.equals("0")?"قيد التشغيل":"غير متاح",
                    ready.equals("1")?"أبلغ أندرويد عن اكتمال الإقلاع.":"أعد الفحص بعد استقرار النظام إذا استمرت المشكلة.");
            String reason=p.get("reason");
            switch(reason){
                case "panic":add(WARN,"سبب الإقلاع","توقّف النواة","سجّل النظام توقّفًا للنواة. راجع توقيت آخر تحديث للنواة أو الإضافات. السبب المباشر غير محسوم.");break;
                case "watchdog":add(WARN,"سبب الإقلاع","توقّف الاستجابة","يشير سجل الإقلاع إلى توقّف الاستجابة. راجع حدوث تجمّد متكرر قبل إعادة التشغيل.");break;
                case "thermal":add(WARN,"سبب الإقلاع","الحرارة","وردت إشارة حرارية. إذا تكرّر الإغلاق، راجع دعم الجهاز.");break;
                default:add(INFO,"سبب الإقلاع",reason.equals("normal")?"إعادة تشغيل أو تشغيل":"غير محدد","لا يكفي سبب الإقلاع وحده لتحديد الإضافة المتسبّبة في مشكلة.");
            }
            if(p.hasInventory()){
                int n=p.modules.size(),active=n-p.disabled-p.pending;
                add(p.flagged>0?WARN:OK,"ملفات الإضافات",p.flagged>0?"للمراجعة "+p.flagged:"فُحص "+n,
                        p.flagged>0?"راجع الإضافات المميزة في تبويب الإضافات وتحقّق من حزمها الأصلية.":
                        "لم تظهر مشاكل في بنية ملفات التعريف التي أمكن فحصها.");
                add(INFO,"حالة الإضافات","الإجمالي "+n,
                        "مفعّلة في الإعدادات "+active+"، معطّلة "+p.disabled+"، بانتظار الإزالة "+p.pending+".");
                if(p.get("inventory").equals("partial"))add(WARN,"تغطية الفحص","جزئية","تجاوز العدد ١٢٨ مجلدًا أو وُجدت روابط لم نفحصها. قد لا تشمل الأرقام كل الإضافات.");
            } else add(INFO,"ملفات الإضافات","غير متاحة","لم يتوفر مجلد الإضافات للفحص. قد يستخدم المدير تنظيمًا مختلفًا.");
            String staged=p.get("staged");
            if(p.pending>0 || (!staged.isEmpty()&&!staged.equals("0")))
                add(INFO,"تغييرات معلّقة",staged.isEmpty()?"إزالة معلّقة":"مجلدات التجهيز "+(staged.equals("128")?"128+":staged),
                        "راجع العمليات المعلّقة في مدير الروت قبل إعادة التشغيل. لا تُعد هذه العلامات عطلًا بمفردها.");
        }
        if(d.free>=0 && d.total>0 && d.free<=d.total) {
            boolean low=d.free<2L*1024*1024*1024;
            add(low?WARN:OK,"مساحة التخزين",Device.storage(d.free),
                    low?"المتاح أقل من ٢ جيبيبايت. حرّر مساحة قبل التحديثات الكبيرة.":"المساحة المتاحة ضمن النطاق المناسب للفحص.");
        } else add(INFO,"مساحة التخزين","غير متاحة","تعذّر قياس المساحة.");
        if(d.lowRam)add(WARN,"الذاكرة","ضغط مرتفع","أبلغ أندرويد عن انخفاض الذاكرة. أعد القياس بعد انتهاء المهام الثقيلة.");
        Collections.sort(findings,(a,b)->Integer.compare(b.severity,a.severity));
        info("الطراز",d.model);info("النظام","Android "+d.android);info("تحديث الأمان",d.patch);
        info("معمارية المعالج",d.arch);info("إصدار النواة",d.kernel);info("مدة التشغيل",d.uptime());
        info("التخزين المتاح من الإجمالي",Device.usage(d.free,d.total));
        info("الذاكرة المتاحة من الإجمالي",Device.usage(d.ramFree,d.ramTotal));
        if(p.status==NOT_RUN) { title="جاهز للفحص";summary="اختبر صلاحية الروت وراجع حالة الإضافات والإقلاع."; }
        else if(!p.granted()) {title="تعذّر تأكيد الروت";summary="راجع نتيجة طلب الصلاحية. لم تُفحص الإضافات."; }
        else {
            title="الروت يعمل";
            if(errors+alerts>0)summary="عدد البنود التي تحتاج إلى مراجعة "+(errors+alerts)+".";
            else if(!p.hasInventory())summary="نجح طلب الصلاحية. تعذّر فحص مجلد الإضافات.";
            else summary="لم تظهر مشكلات في الفحوص المتاحة.";
        }
    }
    String stamp(String format){return new SimpleDateFormat(format,Locale.US).format(new Date(phone.time));}
    String level(){return probe.granted()?"فحص معمّق":probe.status==NOT_RUN?"فحص الجهاز":"فحص جزئي";}
    List<Row> moduleRows(boolean names) {
        ArrayList<Row> rows=new ArrayList<>();
        int i=0;
        for(Probe.Module m:probe.modules){
            i++;
            rows.add(new Row(m.needsReview()?WARN:INFO,
                    names&&!m.id.equals("?")?m.id:"الإضافة "+i,m.state(),m.detail()));
        }
        return rows;
    }
}
