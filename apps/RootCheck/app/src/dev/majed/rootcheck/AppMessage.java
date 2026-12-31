package dev.majed.rootcheck;

import java.util.Locale;

/** Interpret only the message the user typed. Never inspect a third-party app. */
enum AppMessage {
    ROOT("الرسالة تذكر الروت",
            "إذا كان التطبيق يشترط نظامًا غير معدّل، استخدم جهازًا مدعومًا أو راجع دعم التطبيق. لا يحدد النص وحده سبب الرفض التقني."),
    CERT("اعتماد الجهاز",
            "راجع حالة اعتماد الجهاز في متجر Play ضمن الإعدادات ثم «لمحة». اتبع إرشادات Google إذا ظهر أن الجهاز غير معتمد."),
    SERVICES("خدمات Google Play",
            "تأكد من تفعيل خدمات Google Play وتحديثها من المصدر الرسمي، ثم افتح التطبيق مرة أخرى."),
    STORE("متجر Google Play",
            "تحقق من تفعيل المتجر. افتح إعداداته ثم «لمحة» وابحث عن تحديث للمتجر."),
    NETWORK("مشكلة اتصال",
            "تحقّق من اتصال الإنترنت ثم أعد المحاولة. خطأ الاتصال وحده لا يكفي لربط المشكلة بالروت."),
    RETRY("تعذّر التحقق مؤقتًا",
            "انتظر قليلًا قبل المحاولة مرة أخرى. إذا استمرت الرسالة فشارك رمز الخطأ مع دعم التطبيق."),
    INTEGRITY("الرسالة تذكر التحقق من السلامة",
            "استخدم اختبار Play Integrity الرسمي من متجر Play. قد يطبّق كل تطبيق شروطًا إضافية، ولا تكفي الرسالة لتحديد نتيجة الاختبار."),
    UNKNOWN("السبب غير واضح",
            "لا تشير الرسالة بوضوح إلى سبب محدد. تأكد من تحديث التطبيق من مصدره الرسمي ثم راجع دعمه برمز الخطأ.");

    final String title, advice;
    AppMessage(String title,String advice){this.title=title;this.advice=advice;}
    private static boolean any(String text,String... fragments){
        for(String fragment:fragments)if(text.contains(fragment))return true;
        return false;
    }
    static AppMessage interpret(String input){
        if(input==null||input.length()>1000)return UNKNOWN;
        String s=input.toLowerCase(Locale.ROOT).replaceAll("[\\u0640\\u064b-\\u065f\\u200e\\u200f\\u2066-\\u2069]","")
                .replaceAll("[أإآ]","ا").replaceAll("[\\s_]+"," ").trim();
        if(any(s,"network error","connection failed","خطا في الشبكة","خطا في الاتصال","تعذر الاتصال","لا يوجد اتصال"))return NETWORK;
        if(any(s,"too many requests","google server unavailable","طلبات كثيرة جدا"))return RETRY;
        if(any(s,"play services version outdated","play services not found","google play services","خدمات google play","خدمات جوجل بلاي"))return SERVICES;
        if(any(s,"play store version outdated","play store not found","تعذر العثور على متجر","متجر google play قديم"))return STORE;
        if(any(s,"not certified","isn't certified","غير معتمد","شهادة اعتماد الجهاز"))return CERT;
        if(any(s,"not rooted","no root detected","root not detected","root access required","لم يتم اكتشاف الروت","لم يتم الكشف عن الروت","لا يوجد روت","يتطلب الروت","لم يتم رصد الروت","غير مروت","لم يكتشف الروت"))return UNKNOWN;
        if(any(s,"root detected","root access detected","root has been detected","rooted device","device is rooted","rooted phone",
                "device has been rooted","root was detected","rooted android","root detection","لا يعمل مع الروت","كشف الروت","الكشف عن الروت","اكتشاف الروت","اكتشاف روت","وجود الروت","رصد الروت","صلاحيات الروت","جهاز مروت","جهازك مروت","اجهزة مروتة","الاجهزة المروتة","جهاز معدل بالروت"))return ROOT;
        if(any(s,"play integrity","device integrity","safetynet","سلامة الجهاز","تكامل الجهاز","التحقق من السلامة"))return INTEGRITY;
        return UNKNOWN;
    }
}
