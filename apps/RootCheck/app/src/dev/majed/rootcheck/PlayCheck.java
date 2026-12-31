package dev.majed.rootcheck;

import android.content.Context;
import android.content.pm.*;
import java.util.*;

/** Package availability alone never implies a Play Integrity verdict. */
final class PlayCheck {
    static final String STORE="com.android.vending", SERVICES="com.google.android.gms";
    final String store,services;
    PlayCheck(String a,String b){store=a;services=b;}
    static PlayCheck read(Context c) {
        return new PlayCheck(status(c,STORE),status(c,SERVICES));
    }
    private static String status(Context c,String id) {
        try {
            PackageInfo info=c.getPackageManager().getPackageInfo(id,PackageManager.MATCH_DISABLED_COMPONENTS);
            if(info.applicationInfo==null)return "غير معروف";
            if(!info.applicationInfo.enabled)return "معطّل";
            return "مفعّل";
        }catch(PackageManager.NameNotFoundException|RuntimeException e){return "غير متاح";}
    }
    boolean available(){return store.equals("مفعّل")&&services.equals("مفعّل");}
    List<Review.Row> rows(){
        List<Review.Row> list=new ArrayList<>();
        list.add(new Review.Row(Review.INFO,"متجر Google Play",store,""));
        list.add(new Review.Row(Review.INFO,"خدمات Google Play",services,""));
        list.add(new Review.Row(Review.INFO,"Play Integrity","النتيجة لدى Google",
            available()?"تأكدنا من تفعيل المتجر والخدمات فقط. استخدم اختبار Google Play الرسمي لعرض النتيجة.":
            "تعذّر تأكيد جاهزية المتجر والخدمات. تحقّق من توفرهما وتفعيلهما وتحديثهما من المصدر الرسمي."));
        return list;
    }
}
