package dev.majed.fusecheck;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import static dev.majed.fusecheck.Art.*;

public final class MainActivity extends Activity {
    static final int MATCH=-1, WRAP=-2;
    static final int BG=0xFF090F19, PANEL=0xFF111D2B, EDGE=0xFF263646, LIGHT=0xFFF4F8FD,
            GRAY=0xFFA7B9C9, SECOND=0xFFD6E1EB, TEAL=0xFF61E5CE, INK=0xFF032620,
            ICE=0xFF94CCFF, GOLD=0xFFFFC071, PINK=0xFFFF96A3;
    static final String BRAND="Knox Warranty Bit";
    private LinearLayout body;
    private ScrollView scroll;
    private boolean supported, compact, big;
    private int width;
    private ScanSession session;
    private Dialog dialog;
    private String model;
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Window w=getWindow();
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);
        if(Build.VERSION.SDK_INT>=30) w.setDecorFitsSystemWindows(false);
        supported="samsung".equalsIgnoreCase(Build.MANUFACTURER) || "samsung".equalsIgnoreCase(Build.BRAND);
        model=Build.MODEL==null ? "Galaxy" : Build.MODEL.replaceAll("[^a-zA-Z0-9_./+ -]","").trim();
        if (model.isEmpty()) model="Galaxy";
        if (model.length()>34) model=model.substring(0,34);
        float fontScale=getResources().getConfiguration().fontScale;
        width=Math.min(558,getResources().getConfiguration().screenWidthDp);
        compact=width<365 || fontScale>1.08f; big=fontScale>1.28f || width<320;
        scroll=new ScrollView(this);
        scroll.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        if (Build.VERSION.SDK_INT>=30) {
            scroll.setOnApplyWindowInsetsListener((view, in) -> {
                Insets safe=in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(safe.left,safe.top,safe.right,safe.bottom);
                return in;
            });
        }
        body=box(false);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int pad=compact ? 14:20;
        body.setPadding(dp(pad),dp(12),dp(pad),dp(22));
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(
                width<558 ? MATCH:dp(558),WRAP,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        scroll.addView(body,p);
        setContentView(scroll);
        session=(ScanSession)getLastNonConfigurationInstance();
        if (session==null) session=new ScanSession();
        session.attach(this);
        if (supported && !session.running && session.last==null) session.scan(false);
        else render();
    }
    @Override public Object onRetainNonConfigurationInstance() { return session; }
    @Override protected void onDestroy() {
        if(dialog!=null) dialog.dismiss();
        session.detach(!isChangingConfigurations());
        super.onDestroy();
    }
    int dp(float n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    LinearLayout box(boolean horizontal) {
        LinearLayout v=new LinearLayout(this);
        v.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        v.setOrientation(horizontal ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        v.setGravity(horizontal ? Gravity.CENTER_VERTICAL|Gravity.RIGHT : Gravity.RIGHT);
        v.setBaselineAligned(false);
        return v;
    }
    void put(LinearLayout parent, View v, int w, int h, float weight, int top) {
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(w,h,weight);
        params.topMargin=dp(top);
        parent.addView(v,params);
    }
    void add(LinearLayout parent, View v,int top){ put(parent,v,MATCH,WRAP,0,top); }
    void flex(LinearLayout parent, View v) { put(parent,v,0,WRAP,1,0); }
    void gap(LinearLayout parent,int size) { put(parent,new View(this),dp(size),1,0,0); }
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    TextView label(String content,float size,int color,boolean bold) {
        TextView t=new TextView(this);
        t.setText(content);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP,size);
        t.setTextColor(color);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
        t.setIncludeFontPadding(true);
        return t;
    }
    TextView latin(String content,float size,int color) {
        TextView t=label(content,size,color,false);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        t.setTextDirection(View.TEXT_DIRECTION_LTR);
        t.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        return t;
    }
    GradientDrawable rounded(int color,int radius,int stroke) {
        GradientDrawable d=new GradientDrawable();
        d.setColor(color);d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(1),stroke);
        return d;
    }
    void actionable(View v,int color,int radius,int stroke,String description,View.OnClickListener click) {
        GradientDrawable bg=rounded(color,radius,stroke);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(color==TEAL?0x2500282E:0x295CE5CD),bg,rounded(Color.WHITE,radius,0)));
        v.setContentDescription(description);v.setFocusable(true);
        v.setOnClickListener(click);
    }
    void glyph(LinearLayout p,int type,int color,int size){put(p,new Icon(this,type,color),dp(size),dp(size),0,0);}
    void divider(LinearLayout parent,int top){
        View v=new View(this);v.setBackgroundColor(EDGE);put(parent,v,MATCH,dp(1),0,top);
    }
    LinearLayout action(String title,int type,boolean primary,View.OnClickListener click) {
        int fg=primary ? INK : LIGHT;
        LinearLayout v=box(true);v.setGravity(Gravity.CENTER);
        v.setMinimumHeight(dp(54));
        actionable(v,primary?TEAL:PANEL,17,primary?0:EDGE,title,click);
        int inset=compact ? 7:11;
        pad(v,inset,9);
        if (type!=0) {glyph(v,type,fg,20);gap(v,7);}
        TextView txt=label(title,15,fg,true);txt.setGravity(Gravity.CENTER);
        put(v,txt,WRAP,WRAP,0,0);
        if (session.running) { v.setEnabled(false);v.setAlpha(.50f); }
        return v;
    }

    static int bitColor(Fuse.Bit state) {
        if (state==Fuse.Bit.ZERO) return TEAL;
        if (state==Fuse.Bit.ONE) return GOLD;
        if (state==Fuse.Bit.CONFLICT||state==Fuse.Bit.INVALID) return PINK;
        return ICE;
    }
    private void header() {
        LinearLayout row=box(true);
        glyph(row,CHIP,TEAL,34);gap(row,12);
        LinearLayout titles=box(false);
        TextView name=label("فاحص الفيوز",23,LIGHT,true); name.setAccessibilityHeading(true);
        add(titles,name,0);
        TextView sub=latin(BRAND,13,GRAY);sub.setLetterSpacing(.045f);
        add(titles,sub,0);flex(row,titles);
        LinearLayout info=box(true);info.setGravity(Gravity.CENTER);glyph(info,INFO,SECOND,23);
        actionable(info,PANEL,24,EDGE,"عن الفحص والخصوصية",v->showInfo());
        put(row,info,dp(48),dp(48),0,0);
        add(body,row,2);
    }
    private void hero(Fuse s) {
        boolean busy=session.running;
        Fuse.Bit bit=s==null ? Fuse.Bit.NONE : s.overall;
        int accent=busy ? TEAL:bitColor(bit);
        String shown= busy ? "…" :bit.known()?bit.hex() : bit==Fuse.Bit.CONFLICT?"!":"?";
        String title=!supported ? "جهاز غير مدعوم" : busy ? (session.deep?"فحص معمّق":"جارٍ الفحص") : Labels.title(bit);
        String explanation=!supported ? "هذا الفحص مخصّص لأجهزة سامسونج جالكسي." :
                busy ? (session.deep?"في انتظار صلاحية الروت وقراءة بيانات الإقلاع…":"نقرأ القيمة المتاحة في أندرويد…") :
                Labels.explain(s);
        LinearLayout panel=box(false);
        GradientDrawable field=new GradientDrawable(GradientDrawable.Orientation.BL_TR,
                new int[]{mix(0xFF101D2B,accent,10),0xFF111F2F,0xFF142538});
        field.setCornerRadius(dp(25));field.setStroke(dp(1),mix(EDGE,accent,22));
        panel.setBackground(field);
        int edge=compact ? 14:18;
        panel.setPadding(dp(edge),dp(14),dp(edge),dp(12));
        LinearLayout row=box(!big);
        LinearLayout col=box(false);
        add(col,label("قراءة النظام",13,GRAY,false),0);
        TextView verdict=label(title,compact?21:23,accent,true);
        verdict.setContentDescription(title+(shown.startsWith("0x") ? " "+shown : ""));
        verdict.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(col,verdict,1);
        TextView desc=label(explanation,14,SECOND,false);
        desc.setLineSpacing(dp(1),1f);
        add(col,desc,3);
        if(big){add(row,col,0);row.setGravity(Gravity.CENTER_HORIZONTAL);}
        else flex(row,col);
        int sz=big?116:compact?103:126;
        if(!big)gap(row,6);
        if(busy) {
            FrameLayout center=new FrameLayout(this);
            ProgressBar progress=new ProgressBar(this);
            progress.setIndeterminateTintList(ColorStateList.valueOf(accent));
            center.addView(progress,new FrameLayout.LayoutParams(dp(46),dp(46),Gravity.CENTER));
            put(row,center,dp(sz),dp(sz),0,0);
        } else put(row,new Sensor(this,shown,accent),dp(sz),dp(sz),0,0);
        add(panel,row,0);
        divider(panel,10);
        LinearLayout bottom=box(true);
        TextView device=latin(model+"  ·  Android "+Build.VERSION.RELEASE,12.5f,GRAY);
        device.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        flex(bottom,device);gap(bottom,4);
        if(s!=null && !busy) {
            boolean root=s.root.access==Fuse.Access.SUCCESS;
            TextView stamp=label((root?"معمّق":"عادي")+"  ·  \u200e"+Labels.time(s),12.5f,SECOND,false);
            stamp.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
            put(bottom,stamp,big?0:WRAP,WRAP,big?1:0,0);
        }
        add(panel,bottom,11);
        add(body,panel,18);
    }
    private int mix(int a,int b,int percent) {
        int q=100-percent;
        return Color.rgb((Color.red(a)*q+Color.red(b)*percent)/100,
                (Color.green(a)*q+Color.green(b)*percent)/100,(Color.blue(a)*q+Color.blue(b)*percent)/100);
    }
    private void buttons() {
        LinearLayout row=box(!big);
        LinearLayout deep=action("فحص معمّق بالروت",LAYERS,true,v->askRoot());
        deep.setFilterTouchesWhenObscured(true);
        LinearLayout simple=action("فحص عادي",compact&&!big?0:REFRESH,false,v->start(false));
        if(big) {add(row,deep,0);add(row,simple,9);}
        else {put(row,deep,0,WRAP,1.62f,0);gap(row,10);put(row,simple,0,WRAP,1,0);}
        add(body,row,13);
    }

    private TextView cell(String text,int tint,boolean mono) {
        TextView v=label(text,mono ? 15:12.5f,tint,mono);
        if(mono) {
            v.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);
            v.setTextDirection(View.TEXT_DIRECTION_LTR);
        }
        v.setGravity(Gravity.CENTER);
        return v;
    }
    private void resultCell(LinearLayout row,Fuse.Batch batch,int i,String mode) {
        boolean skipped=(i>1 && mode.equals("عادي")) || batch.access==Fuse.Access.SKIPPED;
        Fuse.Bit bit=batch.get(i);
        String text=skipped ? "—": Labels.value(bit);
        TextView v=cell(text,bit==Fuse.Bit.NONE ? GRAY:bitColor(bit),!skipped && bit.known());
        v.setContentDescription(Labels.ROWS[i]+"، "+mode+"، "+(skipped ? "لم يُفحص" :text));
        put(row,v,0,WRAP,1,0);
    }
    private void details(Fuse s) {
        LinearLayout card=box(false);card.setBackground(rounded(PANEL,22,EDGE));
        int margin=compact?13:17;
        card.setPadding(dp(margin),dp(4),dp(margin),dp(15));
        LinearLayout head=box(true);
        TextView title=label("تفاصيل الفحص",17,LIGHT,true);title.setAccessibilityHeading(true);flex(head,title);
        LinearLayout copy=box(true);copy.setGravity(Gravity.CENTER);
        glyph(copy,COPY,TEAL,17);gap(copy,6);
        put(copy,label("نسخ",14,TEAL,true),WRAP,WRAP,0,0);
        copy.setMinimumHeight(dp(48));pad(copy,6,2);
        actionable(copy,Color.TRANSPARENT,14,0,"نسخ تقرير الفحص",v->copy(s));
        put(head,copy,WRAP,WRAP,0,0);
        add(card,head,0);divider(card,0);

        LinearLayout auth=box(true);auth.setMinimumHeight(dp(44));
        flex(auth,label("صلاحية الروت",14.5f,SECOND,false));
        Fuse.Access a=s.root.access;
        int tint=a==Fuse.Access.SUCCESS ? TEAL : a==Fuse.Access.SKIPPED ? GRAY : GOLD;
        TextView access=label(Labels.access(a),13,tint,true);
        access.setBackground(rounded(alpha(tint,23),10,0));pad(access,9,3);
        put(auth,access,big?0:WRAP,WRAP,big?1:0,0);
        add(card,auth,2);
        LinearLayout labels=box(true);
        put(labels,label("المصدر",12.5f,GRAY,false),0,WRAP,1.55f,0);
        put(labels,cell("عادي",GRAY,false),0,WRAP,1,0);
        put(labels,cell("روت",GRAY,false),0,WRAP,1,0);
        add(card,labels,5);
        int n=a==Fuse.Access.SUCCESS ? 4:2;
        for(int i=0;i<n;i++) {
            LinearLayout row=box(true);row.setMinimumHeight(dp(34));
            put(row,label(Labels.ROWS[i],14,SECOND,false),0,WRAP,1.55f,0);
            resultCell(row,s.basic,i,"عادي");
            resultCell(row,s.root,i,"روت");
            add(card,row,i==0?4:0);
        }
        divider(card,7);
        add(card,label(Labels.note(s),13,GRAY,false),10);
        add(body,card,15);
    }
    private void guideCard() {
        LinearLayout panel=box(true);
        actionable(panel,PANEL,20,EDGE,"دليل التحقّق اليدوي من وضع التنزيل",v->showGuide());
        pad(panel,15,14);
        glyph(panel,GUIDE,ICE,25);gap(panel,11);
        LinearLayout lines=box(false);
        add(lines,label("التحقّق اليدوي",15.5f,LIGHT,true),0);
        add(lines,label("قراءة الفيوز من شاشة وضع التنزيل",13,GRAY,false),2);
        flex(panel,lines);
        gap(panel,6);glyph(panel,BACK,GRAY,18);
        add(body,panel,13);
    }
    void render() {
        body.removeAllViews();
        header();
        Fuse current=session.running?null:session.last;
        hero(current);
        if(supported) {
            buttons();
            if(current!=null) details(current);
            guideCard();
            TextView s=label("هذه قراءة برمجية حتى مع الروت. للتأكيد، راجع وضع التنزيل.",13,GRAY,false);
            s.setGravity(Gravity.CENTER);add(body,s,13);
        }
        LinearLayout foot=box(true);foot.setGravity(Gravity.CENTER);
        glyph(foot,LOCK,GRAY,14);gap(foot,6);
        put(foot,label("فحص محلي   ·   للقراءة فقط",12,GRAY,false),WRAP,WRAP,0,0);
        add(body,foot,11);
    }
    private void start(boolean deep) {
        if (!supported || session.running) return;
        scroll.scrollTo(0,0);
        session.scan(deep);
    }
    private void copy(Fuse s) {
        ClipboardManager mgr=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
        try {
            ClipData clip=ClipData.newPlainText(BRAND,Labels.report(s,model,Build.VERSION.RELEASE));
            mgr.setPrimaryClip(clip);
            if(Build.VERSION.SDK_INT<33) Toast.makeText(this,"نُسخ التقرير",Toast.LENGTH_SHORT).show();
        } catch (RuntimeException e) {
            Toast.makeText(this,"تعذّر نسخ التقرير",Toast.LENGTH_SHORT).show();
        }
    }

    private LinearLayout sheet(String title,int headerIcon) {
        if (dialog!=null) dialog.dismiss();
        dialog=new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);
        ScrollView host=new ScrollView(this);
        host.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        host.setBackground(rounded(PANEL,25,EDGE));
        host.setClipToOutline(true);
        LinearLayout content=box(false);
        pad(content,compact ? 17:22,21);
        LinearLayout heading=box(true);
        glyph(heading,headerIcon,TEAL,24);gap(heading,10);
        TextView label=label(title,19,LIGHT,true);label.setAccessibilityHeading(true);
        flex(heading,label);add(content,heading,0);
        divider(content,13);
        host.addView(content,new FrameLayout.LayoutParams(MATCH,WRAP));
        dialog.setContentView(host);
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        return content;
    }
    private void display(LinearLayout content,boolean request) {
        final Dialog current=dialog;
        if (request) {
            LinearLayout okay=action("طلب صلاحية الروت",SHIELD,true,v->{
                current.dismiss();
                start(true);
            });
            okay.setEnabled(true);
            okay.setFilterTouchesWhenObscured(true);
            add(content,okay,20);
        }
        LinearLayout close=action(request ? "إلغاء":"إغلاق",0,!request,v->current.dismiss());
        close.setEnabled(true);close.setAlpha(1f);
        add(content,close,request ? 9:20);
        current.show();
        Window w=current.getWindow();
        int span=Math.min(dp(475),scroll.getWidth()-scroll.getPaddingRight()-scroll.getPaddingLeft()-dp(30));
        w.setLayout(span>0 ? span:MATCH,WindowManager.LayoutParams.WRAP_CONTENT);
        w.setDimAmount(.70f);
    }
    private void paragraph(LinearLayout card,String text,int color) {
        TextView v=label(text,14.5f,color,false);v.setLineSpacing(dp(3),1f);
        add(card,v,13);
    }
    private void askRoot() {
        if(session.running || !supported) return;
        LinearLayout card=sheet("الفحص المعمّق",SHIELD);
        paragraph(card,"سيطلب التطبيق صلاحية الروت لقراءة قيمة الفيوز من بيانات الإقلاع ومقارنتها بالفحص العادي. لن يغيّر أي إعداد.",SECOND);
        paragraph(card,"الروت يمنح التطبيق صلاحيات واسعة. اختر السماح لمرة واحدة من مدير الروت إن توفر هذا الخيار.",GOLD);
        paragraph(card,"قد تختلف قراءة أندرويد عن حالة الفيوز الفعلية حتى مع الروت.",GRAY);
        display(card,true);
    }
    private void showInfo() {
        LinearLayout card=sheet("عن الفحص",INFO);
        paragraph(card,"يتيح فيوز Knox لسامسونج تسجيل تشغيل نظام غير معتمد. يشير الصفر إلى القيمة الأصلية، والواحد إلى تغيّر الفيوز.",SECOND);
        paragraph(card,"يقرأ التطبيق ما يعرضه أندرويد. قد تكون القراءات ناقصة أو مختلفة عن حالة الجهاز، ولا تثبت أهلية خدمات الدفع.",GRAY);
        paragraph(card,"تعني الشرطة أن هذا المصدر لم يُفحص. وتعني «غير متاح» أن الفحص لم يحصل على قيمة من هذا المصدر.",SECOND);
        paragraph(card,"لا يطلب التطبيق إذن الإنترنت، ولا يحفظ سجلًا للفحوص. زر النسخ يضع الموديل وإصدار أندرويد ووقت الفحص والنتائج فقط في الحافظة.",GRAY);
        add(card,latin("Fuse Check   /   1.0.0",13,TEAL),18);
        display(card,false);
    }
    private void step(LinearLayout parent,String n,String text) {
        LinearLayout row=box(true); row.setGravity(Gravity.TOP|Gravity.RIGHT);
        TextView index=label(n,14,TEAL,true);index.setGravity(Gravity.CENTER);
        index.setBackground(rounded(alpha(TEAL,25),15,0));
        put(row,index,dp(30),dp(30),0,0);gap(row,10);
        TextView v=label(text,14.5f,SECOND,false);v.setLineSpacing(dp(2),1f);flex(row,v);
        add(parent,row,15);
    }
    private void showGuide() {
        LinearLayout card=sheet("التحقّق اليدوي",GUIDE);
        paragraph(card,"لأجهزة جالكسي الحديثة مثل S25 Ultra. راجع هذه الخطوات قبل إيقاف الهاتف.",GRAY);
        step(card,"١","وصّل طرف كابل USB بكمبيوتر يعمل، ثم أطفئ الهاتف واتركه مفصولًا عن الكابل.");
        step(card,"٢","اضغط زرّي رفع الصوت وخفضه معًا، ووصّل الكابل بالهاتف مع استمرار الضغط.");
        step(card,"٣","عند ظهور التحذير اترك الزرّين. إذا كانت المتابعة بضغطة قصيرة على رفع الصوت، اضغطه مرة واحدة فقط.");
        paragraph(card,"تجنّب الضغط المطوّل على رفع الصوت أو اختيار فتح محمّل الإقلاع. لا تثبّت أي ملفات.",GOLD);
        step(card,"٤","اقرأ سطر \u2066WARRANTY VOID\u2069 في وضع التنزيل. تعني \u20660x0\u2069 القيمة الأصلية، وتعني \u20660x1\u2069 أن الفيوز تغيّر.");
        step(card,"٥","افصل الكابل، ثم اضغط الزر الجانبي مع خفض الصوت لأكثر من ٧ ثوانٍ لإعادة التشغيل.");
        paragraph(card,"قد تختلف الشاشة حسب الإصدار. إذا اختلفت الخيارات، اتبع تعليمات الخروج الظاهرة على جهازك.",GRAY);
        add(card,latin("Samsung Knox  ·  Platform for Enterprise FAQ",11.5f,GRAY),12);
        display(card,false);
    }
}
