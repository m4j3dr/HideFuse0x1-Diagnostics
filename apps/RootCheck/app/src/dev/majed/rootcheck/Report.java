package dev.majed.rootcheck;

import android.graphics.*;
import android.text.*;
import java.io.*;
import java.util.*;
import static dev.majed.rootcheck.Review.*;

final class Report {
    final Review review;
    final boolean names;
    final String date,privacy,headline;
    final List<Group> groups=new ArrayList<>();
    static final class Group {
        final String label;
        final List<Row> rows;
        Group(String n,List<Row> r){label=n;rows=r;}
    }
    Report(Review data,boolean withIds) {
        review=data;
        names=withIds&&!data.probe.modules.isEmpty();
        privacy=names?"يتضمّن التقرير معرّفات الإضافات":"معرّفات الإضافات مخفية";
        date=data.stamp("yyyy-MM-dd  HH:mm");
        headline=data.probe.status==Probe.Status.NOT_RUN?PLAIN:data.title+"  ·  "+data.summary;
        groups.add(new Group(MAIN,data.findings));
        if(data.probe.hasInventory()&&!data.probe.basicOnly())groups.add(new Group(ANALYSIS,data.analysis.reportRows(names)));
        groups.add(new Group(KNOX,data.fuse.rows()));
        groups.add(new Group(PLAY,data.play.rows()));
        groups.add(new Group(SYSTEM,data.device));
        if(!data.probe.modules.isEmpty())groups.add(new Group(MODULES,data.moduleRows(names)));
    }
    static boolean latin(String s){return s.matches("[ -~]+");}
    static String isolate(String s){return latin(s)?"\u2066"+s+"\u2069":s;}
    String text() {
        StringBuilder t=new StringBuilder("فاحص الروت  |  Root Check "+MainActivity.VERSION+"\n");
        t.append(date).append("  |  ").append(review.level()).append("\n");
        t.append(headline).append("\n").append(privacy).append("\n");
        for(Group g:groups) {
            t.append("\n").append(g.label).append("\n");
            for(Row r:g.rows){
                if(!g.label.equals(SYSTEM))t.append("[").append(r.tag()).append("] ");
                t.append(isolate(r.name)).append("  —  ").append(isolate(r.value)).append('\n');
                if(!r.text.isEmpty())t.append(r.text).append("\n");
            }
        }
        if(review.probe.hasInventory())t.append('\n').append(CAUTION).append('\n');
        return t.append("\nيشمل الفحص ما أمكن قراءته وقت الطلب فقط. لا تُغيّر الأداة إعدادات النظام.").toString();
    }
    String fileName(boolean pdf) {
        return "RootCheck-"+review.stamp("yyyyMMdd-HHmmss")+(pdf?".pdf":".txt");
    }
    void save(OutputStream out,boolean pdf) throws IOException {
        if(!pdf) {
            out.write(text().getBytes("UTF-8"));
        } else {
            // Lay out Arabic once and stream the same page images on all devices.
            RasterPdf.render(this,out);
        }
        out.flush();
    }

    static final class Paginator {
        static final int NAVY=0xFF152448, GRAY=0xFF485675, ACCENT=0xFF394DB4, EDGE=0xFFD4DBE9;
        static final int[] TONES={0xFF077068,0xFF576791,0xFF975003,0xFFAD283F};
        final Report r;
        private int group=0,pos=0;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Paginator(Report report){r=report;}
        boolean more(){return group<r.groups.size();}
        static StaticLayout layout(String t,int w,float size,int color,boolean bold) {
            TextPaint font=new TextPaint(Paint.ANTI_ALIAS_FLAG);
            font.setTextSize(size);
            font.setColor(color);
            font.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
            return StaticLayout.Builder.obtain(t,0,t.length(),font,w)
                    .setTextDirection(latin(t)?TextDirectionHeuristics.LTR:TextDirectionHeuristics.RTL)
                    .setAlignment(latin(t)?Layout.Alignment.ALIGN_OPPOSITE:Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
                    .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
                    .setLineSpacing(1.5f,1f).build();
        }
        void at(Canvas c,StaticLayout text,float x,float y){
            c.save();c.translate(x,y);text.draw(c);c.restore();
        }
        void en(Canvas c,String text,float x,float y,float size,int color) {
            p.setTextSize(size);p.setColor(color);p.setTypeface(Typeface.create("sans-serif-medium",0));
            c.drawText(text,x,y,p);
        }
        void draw(Canvas c,int number) {
            c.drawColor(Color.WHITE);
            p.setColor(NAVY);c.drawRect(0,0,595,79,p);
            p.setColor(0xFF5CE5C7);c.drawRect(554,21,558,58,p);
            at(c,layout("تقرير فحص الروت",280,18,Color.WHITE,true),260,13);
            at(c,layout(r.review.level(),280,10.5f,0xFFBECDF3,false),260,44);
            en(c,"ROOT CHECK    /    "+MainActivity.VERSION,36,33,13,Color.WHITE);
            en(c,r.date,36,54,10,0xFFBECDF3);
            int y=94;
            if(number==1) {
                StaticLayout summary=layout(r.headline,485,13,NAVY,true);
                p.setColor(0xFFEEF2FE);
                c.drawRoundRect(36,y,559,y+summary.getHeight()+22,9,9,p);
                at(c,summary,55,y+10);y+=summary.getHeight()+35;
            }
            boolean fresh=true;
            while(more()){
                Group section=r.groups.get(group);
                if(section.rows.isEmpty()){group++;pos=0;continue;}
                Row row=section.rows.get(pos);
                boolean heading=pos==0||fresh;
                boolean metrics=section.label.equals(SYSTEM);
                StaticLayout caption=layout(row.name,metrics?223:285,11.5f,NAVY,true);
                StaticLayout value=layout(row.value,metrics?260:198,11.3f,metrics?GRAY:TONES[row.severity],true);
                StaticLayout detail=row.text.isEmpty()?null:layout(row.text,491,10.5f,GRAY,false);
                int labels=Math.max(caption.getHeight(),value.getHeight());
                int height=labels+15+(detail==null?0:detail.getHeight()+3);
                if(!fresh && y+height+(heading?34:0)>775)break;
                if(heading){
                    String title=section.label+(pos!=0?"   ·   تابع":"");
                    at(c,layout(title,506,14,ACCENT,true),51,y+3);
                    y+=32;
                }
                if(!metrics){
                    p.setColor(TONES[row.severity]);c.drawRoundRect(554,y+9,558,y+height-7,2,2,p);
                }
                at(c,caption,metrics?322:260,y+6);
                at(c,value,42,y+6);
                if(detail!=null)at(c,detail,54,y+8+labels);
                y+=height;
                p.setColor(EDGE);p.setStrokeWidth(.6f);c.drawLine(36,y,559,y,p);
                fresh=false;pos++;
                if(pos==section.rows.size()){group++;pos=0;y+=7;}
            }
            p.setColor(0xFFF0F3FB);c.drawRect(0,788,595,842,p);
            at(c,layout(r.privacy,407,10,ACCENT,true),151,795);
            at(c,layout(r.review.probe.hasInventory()?CAUTION:"يعرض التقرير البيانات المتاحة وقت الفحص فقط.",452,9,GRAY,false),106,813);
            en(c,String.format(Locale.US,"%02d",number),36,820,13,NAVY);
        }
    }
}
