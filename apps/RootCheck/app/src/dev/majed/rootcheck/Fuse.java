package dev.majed.rootcheck;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.io.*;

/** A snapshot of software-reported values, never a hardware attestation. */
final class Fuse {
    enum Bit {
        NONE, ZERO, ONE, INVALID, CONFLICT;

        static Bit parse(String text) {
            if (text == null) return NONE;
            String s = text.trim().toLowerCase(Locale.ROOT);
            if (s.isEmpty()) return NONE;
            if (s.length() > 16) return INVALID;
            if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
                s = s.substring(1, s.length()-1);
            }
            if (s.matches("(?:0x)?0+")) return ZERO;
            if (s.matches("(?:0x)?0*1")) return ONE;
            return INVALID;
        }
        boolean known() { return this == ZERO || this == ONE; }
        String hex() { return this == ZERO ? "0x0" : this == ONE ? "0x1" : "—"; }
    }

    static final class Evidence {
        boolean zero, one, malformed;
        void add(Bit b) {
            zero |= b == Bit.ZERO || b == Bit.CONFLICT;
            one  |= b == Bit.ONE  || b == Bit.CONFLICT;
            malformed |= b == Bit.INVALID;
        }
        Bit conclusion() {
            if (zero && one) return Bit.CONFLICT;
            if (malformed) return Bit.INVALID;
            if (zero) return Bit.ZERO;
            if (one) return Bit.ONE;
            return Bit.NONE;
        }
    }

    private static Bit property(String key) throws InterruptedException {
        Process p=null;
        try {
            p=new ProcessBuilder("/system/bin/getprop",key).start();
            p.getOutputStream().close();
            if(!p.waitFor(900,TimeUnit.MILLISECONDS)||p.exitValue()!=0)return Bit.NONE;
            return Bit.parse(Probe.bounded(p.getInputStream(),128));
        } catch(IOException|SecurityException ex){return Bit.NONE;}
        finally {
            if(p!=null){
                if(p.isAlive())p.destroyForcibly();
                try{p.getInputStream().close();p.getErrorStream().close();}catch(IOException ignored){}
            }
        }
    }
    static Bit[] basic() throws InterruptedException {
        return new Bit[]{property("ro.boot.warranty_bit"),property("ro.warranty_bit")};
    }
    static boolean field(String key){return key.length()==5&&key.startsWith("knox")&&key.charAt(4)>='A'&&key.charAt(4)<='D';}
    static boolean accept(Map<String,String> data,String key,String value){
        if(!value.matches("[xX0-9]{1,16}|invalid"))return false;
        Evidence e=new Evidence();
        if(data.containsKey(key))e.add(Bit.valueOf(data.get(key)));
        e.add(Bit.parse(value));data.put(key,e.conclusion().name());return true;
    }
    final Bit[] values=new Bit[6];
    final Bit result;
    final boolean deep;
    final int count;
    Fuse(Bit[] basic,Probe p){
        values[0]=basic[0];values[1]=basic[1];deep=p.granted()&&p.get("extended").equals("1");
        for(int i=0;i<4;i++){
            String x=p.get("knox"+(char)('A'+i));
            values[i+2]=deep&&!x.isEmpty()?Bit.valueOf(x):Bit.NONE;
        }
        Evidence e=new Evidence();int n=0;
        for(Bit b:values){e.add(b);if(b.known())n++;}
        result=e.conclusion();count=n;
    }
    static String label(Bit bit){
        switch(bit) {
            case INVALID:return "صيغة غير معروفة";
            case CONFLICT:return "قراءات متعارضة";
            case NONE:return "غير متاح";
            default:return bit.hex();
        }
    }
    String description(){
        switch(result){
            case CONFLICT:return "ظهرت القيمتان 0x0 و0x1. لا يمكن الجزم بحالة الفيوز من هذه القراءات.";
            case INVALID:return "وصلت قيمة غير صالحة. لا يمكن تحديد حالة المؤشر بدقة.";
            case ZERO:return "تشير القراءات المتاحة إلى أن مؤشر الضمان لم يتغيّر. لا تؤكد هذه النتيجة سلامة الفيوز المادي.";
            case ONE:return "تشير القراءات المتاحة إلى تفعيل مؤشر ضمان Knox. تحقّق لدى سامسونج قبل اتخاذ قرار صيانة.";
            default:return deep?"لم يعرض النظام قيمة قابلة للقراءة. قد لا يدعم الجهاز مؤشر Knox.":"لم تتوفر قراءة عادية. قد يوفر الفحص المعمّق قراءات إضافية على أجهزة سامسونج.";
        }
    }
    boolean warn(){return result==Bit.CONFLICT||result==Bit.INVALID||result==Bit.ONE;}
    List<Review.Row> rows(){
        List<Review.Row> rows=new ArrayList<>();
        rows.add(new Review.Row(warn()?Review.WARN:Review.INFO,"مؤشر ضمان Knox",label(result),description()));
        String[] title={"قراءة الإقلاع العادية","قراءة النظام العادية","قراءة الإقلاع بالروت","قراءة النظام بالروت","إعدادات بدء التشغيل","معاملات بدء التشغيل"};
        for(int i=0;i<(deep?6:2);i++)
            rows.add(new Review.Row(Review.INFO,title[i],label(values[i]),""));
        rows.add(new Review.Row(Review.INFO,"القراءات الصالحة",count+" / "+(deep?6:2),
                "تعرض الأداة ما يبلّغ عنه النظام. قد تتكرر القراءة نفسها بصلاحيات مختلفة. للتأكد من الحالة الفعلية، راجع دعم سامسونج."));
        return rows;
    }
}
