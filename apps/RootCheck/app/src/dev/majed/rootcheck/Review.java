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
    static final String ANALYSIS="تعارضات الإضافات", KNOX="فحص الفيوز", PLAY="جاهزية Google Play";
    final Probe probe;
    final Conflict analysis;
    final Fuse fuse;
    final PlayCheck play;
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
        this(d,p,new Fuse(new Fuse.Bit[]{Fuse.Bit.NONE,Fuse.Bit.NONE},p),
                new PlayCheck("غير معروف","غير معروف"),null);
    }
    Review(Device d,Probe p,Fuse knox,PlayCheck services,Conflict.Log log) {
        probe=p;phone=d;fuse=knox;play=services;
        analysis=new Conflict(p,log);
        switch(p.status) {
            case GRANTED:
                add(OK,"صلاحية الروت","UID 0",p.get("euid").equals("0") ?
                        "تطابقت هوية الأمر مع هوية العملية الفعلية." :
                        "نُفّذ أمر الروت بنجاح. تعذّر التحقق من مصدر ثانٍ لهوية العملية.");
                break;
            case UNAVAILABLE:
                add(FAIL,"أداة الروت",p.code,
                        "لم يجد التطبيق أمر su. تأكّد من السماح لفاحص الروت في المدير. إذا كنت تستخدم KernelSU، راجع خيار توافق SU أو أمر SU التقليدي إن وُجد.");
                break;
            case BLOCKED:
                add(FAIL,"بدء تشغيل الأداة",p.code,
                        "مُنع تشغيل su قبل استلام ردّ من مدير الروت. راجع صلاحية فاحص الروت في المدير، ثم أوقف التطبيق إجباريًا وافتحه من جديد.");
                break;
            case START_ERROR:
                add(FAIL,"بدء تشغيل الأداة",p.code,
                        "تعذّر بدء العملية. أغلق فاحص الروت وافتحه من جديد. إذا تكرّر الخطأ، أرسل رمز التشخيص.");
                break;
            case NONROOT:
                add(FAIL,"هوية العملية",p.code,
                        "عملت الأداة بهوية مختلفة عن الروت. راجع إعداد هوية المستخدم في ملف صلاحيات التطبيق داخل المدير.");
                break;
            case DECLINED:
                add(FAIL,"طلب الصلاحية",p.code,
                        "ورد ردّ بمنع الوصول. راجع قرار الإذن لفاحص الروت في سجل المدير قبل إعادة الفحص.");
                break;
            case EXITED:
                add(FAIL,"خروج الأداة",p.code,
                        "انتهت عملية su قبل تأكيد هوية الروت. راجع سجل المدير وقت الفحص لمعرفة سبب التوقف.");
                break;
            case TIMEOUT:
                add(WARN,"مهلة طلب الإذن",p.code,
                        "لم تصل نتيجة التحقق خلال ٤٥ ثانية. راجع نافذة طلب الإذن أو سجلّ المدير، ثم أعد الفحص.");
                break;
            case INVALID:case ERROR:
                add(WARN,"استجابة الفحص",p.code,
                        "لم تصل هوية صالحة للتحقق. أعد الفحص بعد اكتمال تشغيل الهاتف. إذا تكرّر الخطأ، أرسل رمز التشخيص.");
                break;
            default:add(INFO,"الوصول إلى الروت","لم يُختبر","ابدأ الفحص المعمّق للتحقق من الصلاحية والإضافات وحالة الإقلاع.");
        }
        if(p.incomplete()) {
            add(WARN,"الفحص الإضافي",p.code,
                    p.code.equals("SCAN-TIME")?"تأكّدت صلاحية الروت، ثم انتهت المهلة أثناء الفحص. أعد المحاولة بعد اكتمال الإقلاع.":
                    "تأكّدت صلاحية الروت ولم تصل قائمة مكتملة. جرّب استعادة فحص الإضافات.");
        } else if(p.granted()) {
            if(p.extraFailed())add(WARN,"القراءة المعمّقة",p.get("extra"),
                    p.get("extra").equals("EXTRA-RECORD")?"استُبعدت بيانات إضافية غير مكتملة. يعرض التقرير النتائج التي أمكن التحقق منها فقط.":
                    "توقف التحليل الإضافي بعد قراءة القائمة. أعد الفحص المعمّق لاستكمال المقارنة.");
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
                boolean attention=!analysis.issues.isEmpty()||analysis.partial;
                if(p.basicOnly())add(INFO,ANALYSIS,"لم تُجرَ المقارنة","اقتصر فحص الإضافات على القائمة وحالة التفعيل وملفات التعريف.");
                else add(attention?WARN:active==0?INFO:OK,ANALYSIS,analysis.issues.isEmpty()?analysis.partial?"فحص جزئي":active==0?"لا عناصر":"لا تداخل ظاهر":
                    "للمراجعة "+analysis.issues.size(),analysis.summary());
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
        if(fuse.warn())add(WARN,KNOX,Fuse.label(fuse.result),fuse.description());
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
        if(p.status==NOT_RUN) { title="جاهز للفحص";summary="اختر الفحص المعمّق لمقارنة الإضافات وقراءات الفيوز."; }
        else if(p.status==UNAVAILABLE) {title="أداة su غير متاحة";summary="إذا منحت الإذن للتو، أوقف فاحص الروت إجباريًا ثم افتحه من جديد."; }
        else if(p.status==BLOCKED) {title="مُنع تشغيل الأداة";summary="توقّف الفحص قبل التحقق من الصلاحية."; }
        else if(p.status==DECLINED) {title="رُفض الوصول";summary="توقّف الفحص دون تكرار طلب الإذن."; }
        else if(p.status==TIMEOUT) {title="انتهت المهلة";summary="لم نتلقَّ نتيجة التحقق من صلاحية الروت."; }
        else if(p.status==NONROOT) {title="الهوية ليست روت";summary="عمل أمر الفحص دون هوية الروت. لم تُفحص الإضافات."; }
        else if(p.incomplete()) {title="الروت يعمل";summary="تأكّدت الصلاحية، لكن فحص الإضافات لم يكتمل."; }
        else if(!p.granted()) {title="تعذّر تأكيد الروت";summary="راجع نتيجة طلب الصلاحية. لم تُفحص الإضافات."; }
        else {
            title="الروت يعمل";
            if(p.basicOnly()&&p.hasInventory())summary="قراءة مبسّطة. عدد الإضافات "+p.modules.size()+"، منها "+p.disabled+" معطّلة.";
            else if(p.extraFailed()&&p.hasInventory())summary="قُرئت "+p.modules.size()+" إضافة. التحليل الإضافي غير مكتمل.";
            else if(!analysis.issues.isEmpty())summary="راجع تبويب التعارضات. عدد النتائج "+analysis.issues.size()+".";
            else if(errors+alerts>0)summary="عدد البنود التي تحتاج إلى مراجعة "+(errors+alerts)+".";
            else if(!p.hasInventory())summary="نجح طلب الصلاحية. تعذّر فحص مجلد الإضافات.";
            else summary="لم تظهر مشكلات في الفحوص المتاحة.";
        }
    }
    String stamp(String format){return new SimpleDateFormat(format,Locale.US).format(new Date(phone.time));}
    String level(){
        if(probe.basicOnly())return "فحص مبسّط";
        if(probe.status==NOT_RUN)return "فحص الجهاز";
        return probe.hasInventory()&&!analysis.partial?"فحص معمّق":"فحص جزئي";
    }
    List<Row> moduleRows(boolean names) {
        ArrayList<Row> rows=new ArrayList<>();
        int i=0;
        for(Probe.Module m:probe.modules){
            i++;
            int issues=analysis.involvement[i-1];
            String note=issues>0?" نتائج مرتبطة بها في تبويب التعارضات "+issues+".":"";
            if(!probe.basicOnly()&&m.enabled()&&!m.scope.equals("ok"))note+=" لم يكتمل فحص جميع ملفاتها.";
            rows.add(new Row(issues>0||m.needsReview()?WARN:INFO,
                    names&&!m.id.equals("?")?m.id:"الإضافة "+i,m.state(),m.detail()+note));
        }
        return rows;
    }
}
