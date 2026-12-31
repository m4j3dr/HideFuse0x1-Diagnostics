package dev.majed.fusecheck;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class Labels {
    static final String[] ROWS={"خاصية الإقلاع","خاصية التوافق","إعدادات الإقلاع","سطر الإقلاع"};
    static String time(Fuse s) {
        return new SimpleDateFormat("HH:mm",Locale.US).format(new Date(s.checkedAt));
    }
    static String value(Fuse.Bit bit) {
        switch (bit) {
            case ZERO: case ONE: return bit.hex();
            case INVALID: return "غير مفهومة";
            case CONFLICT: return "تعارض";
            default: return "غير متاح";
        }
    }
    static String title(Fuse.Bit bit) {
        switch (bit) {
            case ZERO: return "لم يتغيّر";
            case ONE: return "تغيّر الفيوز";
            case CONFLICT: return "تعارض القراءات";
            default: return "غير معروف";
        }
    }
    static String explain(Fuse s) {
        switch (s.overall) {
            case ZERO: return "تشير قراءة النظام إلى أن الفيوز على قيمته الأصلية.";
            case ONE: return "يشير النظام إلى أن الفيوز تغيّر من الصفر إلى الواحد.";
            case CONFLICT: return "ظهرت قيمتان مختلفتان. راجع شاشة وضع التنزيل للتأكد.";
            case INVALID: return "ظهرت قيمة غير متوقعة. راجع وضع التنزيل للتأكد.";
            default: return s.root.access==Fuse.Access.SUCCESS ?
                    "لم تظهر قيمة حتى مع الروت. تحقّق من وضع التنزيل." :
                    "لم يُظهر النظام قيمة الفيوز. يمكنك التحقّق يدويًا.";
        }
    }
    static String access(Fuse.Access state) {
        switch(state) {
            case SKIPPED: return "لم تُطلب";
            case SUCCESS: return "مُنحت للفحص";
            case NO_TOOL: return "غير متاحة";
            case DENIED: return "لم تُمنح";
            case TIMED_OUT: return "انتهت المهلة";
            default: return "تعذّر التحقّق";
        }
    }
    static String note(Fuse s) {
        switch(s.root.access) {
            case NO_TOOL: return "تعذّر تشغيل أداة الروت. المعروض نتيجة الفحص العادي فقط.";
            case DENIED: return "لم يكتمل طلب الروت. راجع الإذن في مدير الروت. تظهر القراءة العادية فقط.";
            case TIMED_OUT: return "لم يصل ردّ الروت في الوقت المحدد. تظهر القراءة العادية فقط.";
            case ERROR: return "تعذّرت قراءة استجابة الروت. تظهر القراءة العادية فقط.";
            case SUCCESS:
                if (s.root.validCount()==0) return "مُنحت الصلاحية، لكن لم نحصل على قيمة واضحة من الروت.";
                if (s.basic.access!=Fuse.Access.SUCCESS) return "تعذّر الفحص العادي. تظهر قراءات الروت فقط.";
                if (s.overall==Fuse.Bit.CONFLICT) return "لا يمكن حسم النتيجة عند تعارض القيم.";
                if (s.overall==Fuse.Bit.INVALID) return "لا يمكن اعتماد نتيجة تتضمّن قيمة غير مفهومة.";
                return s.valid>1 ? "القراءات المتاحة متطابقة، وقد تأتي من المصدر نفسه." :
                        "توفرّت قراءة واحدة فقط، ولا يمكن مقارنتها.";
            default: return s.basic.access!=Fuse.Access.SUCCESS ? "تعذّر إتمام الفحص العادي. يمكنك إعادة المحاولة." :
                    "يضيف فحص الروت قراءة بيانات الإقلاع المتاحة.";
        }
    }
    static String report(Fuse s, String model, String android) {
        StringBuilder b=new StringBuilder("Knox Warranty Bit  ·  ");
        b.append(model).append("  ·  Android ").append(android);
        b.append("\nوقت الفحص ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.US).format(new Date(s.checkedAt)));
        b.append("\nقراءة النظام – ").append(title(s.overall));
        if (s.overall.known()) b.append(" (").append(s.overall.hex()).append(")");
        b.append("\nصلاحية الروت – ").append(access(s.root.access));
        for(int i=0;i<4;i++) {
            if (i>=2 && s.root.access!=Fuse.Access.SUCCESS) continue;
            b.append("\n").append(ROWS[i]);
            if(i<2) b.append("  |  عادي ").append(value(s.basic.get(i)));
            if(s.root.access==Fuse.Access.SUCCESS) b.append("  |  روت ").append(value(s.root.get(i)));
        }
        b.append("\n").append(note(s));
        return b.append("\nهذه قراءة برمجية. للتأكيد راجع WARRANTY VOID في وضع التنزيل.").toString();
    }
}
