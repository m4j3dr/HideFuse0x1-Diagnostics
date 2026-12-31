package dev.majed.rootcheck;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.net.Uri;
import android.widget.CheckBox;
import android.widget.EditText;
import java.util.List;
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

import static dev.majed.rootcheck.Art.*;

public final class MainActivity extends Activity {
    static final int MATCH=-1, WRAP=-2;
    static final int BG=0xFF090E1D, PANEL=0xFF131C2F, EDGE=0xFF28364C, LIGHT=0xFFF4F8FD,
            GRAY=0xFFA7B9C9, SECOND=0xFFD6E1EB, TEAL=0xFFA2B5FF, INK=0xFF111C46,
            ICE=0xFF94CCFF, GOLD=0xFFFFC071, PINK=0xFFFF96A3;
    static final String BRAND="Root Check", VERSION="1.1.1";
    private LinearLayout body;
    private ScrollView scroll;
    private boolean compact, big;
    private int width;
    private ScanSession session;
    private Dialog dialog;
    static final int MINT=0xFF63E7CA;
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Window w=getWindow();
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);
        if(Build.VERSION.SDK_INT>=30) w.setDecorFitsSystemWindows(false);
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
        if (session==null) session=new ScanSession(this);
        session.attach(this);
        if (!session.running && session.last==null) session.scan(false);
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
        if (session.running || session.saving) { v.setEnabled(false);v.setAlpha(.50f); }
        return v;
    }

    private void header() {
        LinearLayout row=box(true);
        glyph(row,WAVE,MINT,36);gap(row,12);
        LinearLayout titles=box(false);
        TextView name=label("فاحص الروت",23,LIGHT,true); name.setAccessibilityHeading(true);
        add(titles,name,0);
        TextView sub=latin(BRAND+"  ·  "+VERSION,13,GRAY);sub.setLetterSpacing(.045f);
        add(titles,sub,0);flex(row,titles);
        LinearLayout info=box(true);info.setGravity(Gravity.CENTER);glyph(info,INFO,SECOND,23);
        actionable(info,PANEL,24,EDGE,"عن الفحص والخصوصية",v->showInfo());
        put(row,info,dp(48),dp(48),0,0);
        add(body,row,2);
    }
    private int mix(int a,int b,int percent) {
        int q=100-percent;
        return Color.rgb((Color.red(a)*q+Color.red(b)*percent)/100,
                (Color.green(a)*q+Color.green(b)*percent)/100,(Color.blue(a)*q+Color.blue(b)*percent)/100);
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
        display(content,request,false);
    }
    private void display(LinearLayout content,boolean request,boolean basic) {
        final Dialog current=dialog;
        if (request) {
            LinearLayout okay=action(basic?"بدء الاستعادة بالروت":"طلب صلاحية الروت",SHIELD,true,v->{
                current.dismiss();
                scroll.scrollTo(0,0);session.scan(true,basic);
            });
            okay.setEnabled(true);
            okay.setFilterTouchesWhenObscured(true);
            add(content,okay,20);
        }
        LinearLayout close=action(request ? "إلغاء":"إغلاق",0,!request,v->current.dismiss());
        close.setEnabled(true);close.setAlpha(1f);
        add(content,close,request ? 9:20);
        showDialogWindow(current);
    }
    private void showDialogWindow(Dialog current){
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
    static int color(int severity){
        return severity==Review.OK?MINT:severity==Review.WARN?GOLD:severity==Review.FAIL?PINK:ICE;
    }
    void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void showInfo(){
        LinearLayout v=sheet("عن الفحص والخصوصية",INFO);
        paragraph(v,"تتحقق الأداة من صلاحية الروت لهذا التطبيق فقط. نجاح الطلب لا يضمن حصول تطبيق آخر على الصلاحية.",SECOND);
        paragraph(v,"يفحص التطبيق حتى ١٢٨ مجلدًا في الموقع المعتاد لإضافات ماجيسك وكيرنل إس يو. يقارن مسارات الملفات والإعدادات وتعريفات الخدمات دون تشغيل ملفات الإضافات. ولا يقرأ سجلًا إلا إذا اخترت ملفًا بنفسك.",GRAY);
        paragraph(v,"يعتمد التنبيه الذاتي للمساحة على حد تقريبي يبلغ ٢ جيبيبايت. يعتمد تنبيه الذاكرة على الحالة التي يبلّغ عنها أندرويد.",GRAY);
        paragraph(v,"لا يطلب التطبيق إذن الإنترنت، ولا يحفظ سجلًا للفحص. اختر مجلدًا محليًا لحفظ التقرير على هاتفك فقط.",MINT);
        add(v,latin(BRAND+"    ·    "+VERSION,13,TEAL),15);
        display(v,false);
    }
    private void askRoot(){
        if(session.running||session.saving)return;
        LinearLayout card=sheet("الإذن بالفحص المعمّق",SHIELD);
        paragraph(card,"سيطلب فاحص الروت صلاحية المدير للتحقق من الهوية الفعلية وحالة الحماية والإقلاع، ومؤشر ضمان Knox. سيقارن ملفات الإضافات ومساراتها وقيم الإعدادات وتعريفات الخدمات محليًا.",SECOND);
        paragraph(card,"هذه صلاحية واسعة. اختر السماح لمرة واحدة إن كان مدير الروت يتيح ذلك.",GOLD);
        paragraph(card,"الفحص للقراءة فقط. لن يعطّل الإضافات أو يغيّر إعدادات النظام.",MINT);
        display(card,true);
    }
    private void start(boolean deep){
        scroll.scrollTo(0,0);session.scan(deep);
    }
    private void recovery(LinearLayout group){
        LinearLayout retry=action("استعادة فحص الإضافات",REFRESH,false,t->{
            if(session.running||session.saving)return;
            LinearLayout v=sheet("استعادة فحص الإضافات",REFRESH);
            paragraph(v,"سنعيد قراءة قائمة الإضافات وملفات تعريفها بالروت بالطريقة المبسّطة. يفيد هذا الخيار إذا تعذّر عرض القائمة في الفحص المعمّق.",SECOND);
            paragraph(v,"ستحل النتيجة الجديدة محل الفحص الحالي. احفظ التقرير أولًا إذا أردت الاحتفاظ به.",GOLD);
            paragraph(v,"للقراءة فقط. لن تتغير الإضافات أو إعدادات الهاتف. تتطلب مقارنة التعارضات فحصًا معمّقًا.",MINT);
            display(v,true,true);
        });
        retry.setFilterTouchesWhenObscured(true);
        add(group,retry,10);
    }
    private void hero(Review data){
        boolean busy=session.running||data==null;
        boolean grant=!busy&&data.probe.granted();
        int accent=busy||data.probe.status==Probe.Status.NOT_RUN ? TEAL : !grant?GOLD: MINT;
        String title=busy?(session.importing?"تحديث الأدلة":session.deep?"جارٍ فحص الروت":"جارٍ التحضير"):data.title;
        String desc=busy?(session.importing?"تجري مطابقة أخطاء التشغيل مع الإضافات.":session.deep?"تابع طلب الإذن في مدير الروت. المهلة ٤٥ ثانية.":"نقرأ بيانات جهازك الأساسية."):data.summary;
        LinearLayout panel=box(false);
        GradientDrawable field=new GradientDrawable(GradientDrawable.Orientation.BL_TR,
                new int[]{mix(0xFF101831,accent,13),0xFF15203C,0xFF192745});
        field.setCornerRadius(dp(25));field.setStroke(dp(1),mix(EDGE,accent,25));
        panel.setBackground(field);pad(panel,compact?14:18,14);
        LinearLayout row=box(!big);
        LinearLayout lines=box(false);
        add(lines,label(busy?"الفحص":data.level(),13,SECOND,false),1);
        TextView status=label(title,compact?20:23,accent,true);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(lines,status,1);
        TextView explanation=label(desc,14,SECOND,false);
        explanation.setLineSpacing(dp(1),1);add(lines,explanation,3);
        if(big){add(row,lines,0);row.setGravity(Gravity.CENTER_HORIZONTAL);}
        else {flex(row,lines);gap(row,6);}
        int sz=big?99:compact?96:117;
        if(busy) {
            FrameLayout center=new FrameLayout(this);ProgressBar ring=new ProgressBar(this);
            ring.setIndeterminateTintList(ColorStateList.valueOf(accent));
            center.addView(ring,new FrameLayout.LayoutParams(dp(42),dp(42),Gravity.CENTER));
            put(row,center,dp(sz),dp(sz),0,0);
        } else put(row,new Emblem(this,accent,grant),dp(sz),dp(sz),0,0);
        add(panel,row,0);
        if (!busy){
            divider(panel,10);
            LinearLayout foot=box(true);
            flex(foot,latin(data.phone.model+"   ·   Android "+data.phone.android,12.5f,SECOND));
            gap(foot,8);put(foot,latin(data.stamp("HH:mm"),13,GRAY),WRAP,WRAP,0,0);
            add(panel,foot,10);
        }
        add(body,panel,15);
    }
    private void buttons() {
        LinearLayout row=box(!big);
        String title=session.last!=null&&session.last.probe.status!=Probe.Status.NOT_RUN ? "إعادة فحص الروت":"فحص معمّق بالروت";
        LinearLayout deep=action(title,WAVE,true,v->askRoot());
        deep.setFilterTouchesWhenObscured(true);
        LinearLayout save=action(session.saving?"جارٍ الحفظ":"التقرير",EXPORT,false,v->exportSheet());
        if(big){add(row,deep,0);add(row,save,9);}
        else {put(row,deep,0,WRAP,1.68f,0);gap(row,10);put(row,save,0,WRAP,1,0);}
        add(body,row,13);
    }
    private static final int OPEN_LOG=804;
    private void switchTab(int tab) {
        session.tab=tab;session.page=0;session.filter=-1;session.showAll=false;
        render();scroll.scrollTo(0,0);
    }
    private LinearLayout quick(String name,String status,int icon,int tone,View.OnClickListener listener){
        LinearLayout tile=box(true);pad(tile,compact?9:13,10);tile.setMinimumHeight(dp(67));
        actionable(tile,PANEL,16,EDGE,name,listener);
        glyph(tile,icon,tone,21);gap(tile,7);
        LinearLayout content=box(false);
        add(content,label(name,compact?12.5f:13.5f,LIGHT,true),0);
        TextView result=Report.latin(status)?latin(status,13,tone):label(status,12.5f,tone,false);
        add(content,result,2);flex(tile,content);
        return tile;
    }
    private void quickChecks(Review r){
        LinearLayout group=box(!big);
        LinearLayout fuse=quick("فحص الفيوز",Fuse.label(r.fuse.result),CHIP,r.fuse.warn()?GOLD:ICE,v->showFuse());
        LinearLayout play=quick("سلامة Google Play","التحقق الرسمي",SHIELD,TEAL,v->showPlay());
        if(big){add(group,fuse,0);add(group,play,7);}
        else {
            put(group,fuse,0,WRAP,1,0);gap(group,9);put(group,play,0,WRAP,1,0);
        }
        add(body,group,10);
    }
    private void showFuse(){
        if(session.running||session.last==null)return;
        Fuse fuse=session.last.fuse;
        LinearLayout v=sheet("فحص الفيوز  ·  Knox",CHIP);
        int i=0;
        for(Review.Row r:fuse.rows()){
            if(i++>0)divider(v,9);
            field(v,r,true,false);
        }
        if(!fuse.deep)add(v,action("تحقق معمّق بالروت",WAVE,true,t->{dialog.dismiss();askRoot();}),15);
        add(v,action("دليل سامسونج",INFO,false,t->openGuide("https://docs.samsungknox.com/admin/fundamentals/kbas/kba-360039680233/")),10);
        display(v,false);
    }
    private void openGuide(String url){
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));}
        catch(RuntimeException e){message("لم يتوفر متصفح لفتح الدليل.");}
    }
    private void showPlay(){
        LinearLayout v=sheet("سلامة Google Play",SHIELD);
        for(Review.Row r:PlayCheck.read(this).rows()){field(v,r,true,false);divider(v,8);}
        paragraph(v,"أوقفت Google خدمة SafetyNet Attestation. يمكنك الاطلاع على نتيجة Play Integrity من المتجر نفسه.",SECOND);
        paragraph(v,"١. من صورة الحساب افتح الإعدادات، ثم «لمحة». اضغط على إصدار متجر Play سبع مرات لإظهار خيارات المطوّر في المتجر.",GRAY);
        paragraph(v,"٢. ارجع إلى إعدادات المتجر، ثم «عام» ثم «خيارات المطوّر». اختر «التحقق من السلامة» ضمن Play Integrity.",GRAY);
        paragraph(v,"تظهر النتيجة في المتجر. لا يقرأها فاحص الروت ولا يتنبّأ بقرار تطبيق آخر.",MINT);
        add(v,action("فتح متجر Play",SHIELD,true,t->{
            try {
                Intent launch=getPackageManager().getLaunchIntentForPackage(PlayCheck.STORE);
                if(launch==null){message("تأكد من تثبيت متجر Play وتفعيله.");return;}
                startActivity(launch);
            }catch(RuntimeException e){message("تعذّر فتح المتجر. افتحه من قائمة التطبيقات.");}
        }),13);
        add(v,action("دليل التحقق من Google",INFO,false,t->openGuide("https://developer.android.com/google/play/integrity/additional-tools")),9);
        display(v,false);
    }
    private void diagnoseApp(){
        LinearLayout v=sheet("تشخيص رسالة رفض تطبيق",GUIDE);
        paragraph(v,"أدخل نص الخطأ كما ظهر بالعربية أو الإنجليزية، واحذف أي بيانات شخصية. يُحلَّل النص هنا دون روت أو قراءة التطبيقات الأخرى.",SECOND);
        EditText input=new EditText(this);
        input.setHint("نص الرسالة أو رمز الخطأ");
        input.setContentDescription("نص رسالة الرفض");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|
                android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setMinLines(3);input.setMaxLines(5);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setSaveEnabled(false);input.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_RTL);
        input.setTextSize(15);input.setTextColor(LIGHT);input.setHintTextColor(GRAY);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1000)});
        input.setGravity(Gravity.START|Gravity.TOP);input.setBackground(rounded(BG,14,EDGE));pad(input,12,12);
        add(v,input,15);
        paragraph(v,"لا يُحفظ النص ولا يُضاف إلى التقرير.",MINT);
        add(v,action("تحليل الرسالة",GUIDE,true,t->{
            String s=input.getText().toString().trim();
            if(s.isEmpty()){input.setError("أدخل رسالة الخطأ أولًا");return;}
            AppMessage result=AppMessage.interpret(s);
            input.getText().clear();
            showAdvice(result);
        }),12);
        dialog.setOnDismissListener(d->input.getText().clear());
        display(v,false);
    }
    private void showAdvice(AppMessage result){
        LinearLayout v=sheet(result.title,INFO);
        paragraph(v,result.advice,SECOND);
        paragraph(v,"هذا تفسير لنص الرسالة فقط. لم يُفحص التطبيق الذي أصدرها.",GRAY);
        PlayCheck play=PlayCheck.read(this);
        divider(v,13);
        for(Review.Row r:play.rows())if(!r.name.equals("Play Integrity"))field(v,r,false,false);
        if(result==AppMessage.SERVICES||!play.services.equals("مفعّل"))
            add(v,action("إعدادات خدمات Play",INFO,false,t->openPlaySettings(PlayCheck.SERVICES)),11);
        if(result==AppMessage.STORE||!play.store.equals("مفعّل"))
            add(v,action("إعدادات متجر Play",INFO,false,t->openPlaySettings(PlayCheck.STORE)),11);
        if(result==AppMessage.CERT)
            add(v,action("دليل اعتماد الجهاز",GUIDE,false,t->openGuide("https://support.google.com/googleplay/answer/7165974?hl=ar")),11);
        add(v,action("التحقق الرسمي من السلامة",SHIELD,true,t->showPlay()),13);
        add(v,action("تحليل رسالة أخرى",REFRESH,false,t->diagnoseApp()),9);
        display(v,false);
    }
    private void openPlaySettings(String id){
        try{
            startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package",id,null)));
        }catch(RuntimeException e){message("تعذّر فتح الإعدادات. تحقق من توفر التطبيق في إعدادات الهاتف.");}
    }
    private void chooseLog(){
        if(session.running||session.saving)return;
        LinearLayout v=sheet("تحليل سجل التشغيل",GUIDE);
        paragraph(v,"اختر ملفًا نصيًا من سجل مدير الروت أو الإقلاع بحجم أقصاه ١ ميبيبايت. استخدم سجلًا من وقت ظهور العطل.",SECOND);
        paragraph(v,"نبحث عن رسائل خطأ تذكر مسار سكربت لإضافة مفعّلة. قد يكون الخطأ قديمًا أو مرتبطًا بمتطلب مفقود.",GRAY);
        paragraph(v,"التحليل محلي دون روت. لا يُحفظ نص الملف. تُمسح نتائج السجل عند إعادة الفحص أو إغلاق التطبيق.",MINT);
        add(v,action("اختيار ملف نصي",GUIDE,true,t->{
            Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);pick.setType("*/*");
            try {startActivityForResult(pick,OPEN_LOG);dialog.dismiss();}
            catch(RuntimeException e){message("تعذّر فتح منتقي الملفات.");}
        }),14);
        display(v,false);
    }
    private void showConflicts(Review r){
        Conflict c=r.analysis;
        LinearLayout intro=card(10);
        add(intro,label("أدلة التعارض",17,LIGHT,true),0);
        if(r.probe.basicOnly()){
            paragraph(intro,"يعرض وضع الاستعادة قائمة الإضافات وملفات التعريف فقط. ابدأ فحصًا معمّقًا لمقارنة الملفات والإعدادات والخدمات.",SECOND);
            add(intro,action("بدء المقارنة بالروت",LAYERS,true,t->askRoot()),11);return;
        }
        if(!r.probe.hasInventory()){
            paragraph(intro,r.probe.granted()?"لم تتوفر بيانات كافية للمقارنة. أعد الفحص بعد اكتمال الإقلاع.":"ابدأ الفحص المعمّق لقراءة تعريفات الإضافات ومقارنة الملفات والإعدادات والخدمات.",SECOND);
            add(intro,action("بدء المقارنة بالروت",LAYERS,true,t->askRoot()),11);return;
        }
        List<Conflict.Issue> selected=c.forModule(session.filter);
        if(session.filter>=0) {
            paragraph(intro,"نتائج "+c.owner(session.filter,true),MINT);
            add(intro,action("عرض كل النتائج",LAYERS,false,t->switchTab(3)),10);
        }else{
            LinearLayout counts=box(true);
            badge(counts,"من السجل",c.logged,PINK);gap(counts,6);
            badge(counts,"قرائن قوية",c.strong,GOLD);gap(counts,6);
            badge(counts,"تداخل محتمل",c.potential,ICE);add(intro,counts,11);
            if(!c.issues.isEmpty())paragraph(intro,c.priority(true),MINT);
            paragraph(intro,c.issues.isEmpty()?c.summary():Conflict.CAVEAT,SECOND);
            paragraph(intro,c.coverage(),c.partial?GOLD:GRAY);
            if(c.issues.isEmpty())paragraph(intro,"قد تظهر مشكلات أخرى أثناء التشغيل. إذا تكرّر العطل، اختر سجلًا من وقت ظهوره.",SECOND);
            if(c.log==null) {
                add(intro,action("تحليل سجل اختياري",GUIDE,false,t->chooseLog()),11);
            }else{
                paragraph(intro,c.log.lines==0?"لم نرصد سطر خطأ يطابق مسار سكربت معروف. قد يكون تنسيق السجل مختلفًا.":"عدد الأسطر المطابقة في سجلك "+c.log.lines+". راجع توقيت السجل قبل ربط الخطأ بالعطل.",ICE);
                add(intro,action("إزالة نتائج السجل",REFRESH,false,t->session.evidence(null)),11);
            }
        }
        int total=selected.size(),from=session.page*8,to=Math.min(total,from+8);
        if(total==0)return;
        for(int index=from;index<to;index++){
            Conflict.Issue x=selected.get(index);
            LinearLayout group=card(10);
            int tone=x.kind.log()?PINK:x.kind.rank()==1?GOLD:ICE;
            TextView tag=label(x.kind.category,12.5f,tone,true);
            tag.setBackground(rounded(alpha(tone,25),9,0));pad(tag,9,3);put(group,tag,WRAP,WRAP,0,0);
            add(group,label(x.kind.label,16,LIGHT,true),7);
            add(group,label(x.participants(true,5),14.5f,MINT,true),4);
            paragraph(group,x.detail(),SECOND);
            if(!x.samples.isEmpty()){
                TextView sample=latin(x.samples.get(0),12,ICE);sample.setTextIsSelectable(true);
                add(group,sample,5);
            }
            divider(group,10);
            add(group,label("الإجراء المقترح",13,TEAL,true),8);
            add(group,label(x.kind.advice,14,SECOND,false),3);
            if(x.owners.size()>5||x.samples.size()>1)
                add(group,action("تفاصيل التداخل",LAYERS,false,t->{
                    LinearLayout dialogView=sheet(x.kind.label,LAYERS);
                    paragraph(dialogView,x.participants(true,128),MINT);
                    if(!x.samples.isEmpty())paragraph(dialogView,"أمثلة من المسارات أو التعريفات المشتركة",GRAY);
                    for(String s:x.samples)add(dialogView,latin(s,13,LIGHT),5);
                    paragraph(dialogView,x.kind.advice,TEAL);display(dialogView,false);
                }),10);
        }
        if(total>8){
            LinearLayout pages=box(true);
            if(to<total)flex(pages,action("التالية",0,false,t->{session.page++;render();scroll.scrollTo(0,0);}));
            TextView pos=latin((session.page+1)+" / "+((total+7)/8),14,GRAY);
            pos.setGravity(Gravity.CENTER);flex(pages,pos);
            if(from>0)flex(pages,action("السابقة",0,false,t->{session.page--;render();scroll.scrollTo(0,0);}));
            add(body,pages,10);
        }
        LinearLayout tip=card(10);
        add(tip,label("كيف تتأكد من السبب؟",16,LIGHT,true),0);
        paragraph(tip,Conflict.ACTION,SECOND);
    }

    private void tabs(){
        LinearLayout container=box(true);container.setBackground(rounded(PANEL,17,EDGE));pad(container,4,4);
        String[] names={"النتائج","التعارضات","الإضافات","الجهاز"};
        int[] positions={0,3,1,2};
        for(int n=0;n<names.length;n++){
            final int tab=positions[n];
            boolean selected=session.tab==tab;
            TextView option=label(names[n],compact?12:13,selected?LIGHT:GRAY,selected);
            option.setGravity(Gravity.CENTER);option.setMinimumHeight(dp(48));option.setSelected(selected);
            actionable(option,selected?0xFF2C3E6F:Color.TRANSPARENT,13,0,names[n],v->{
                if(session.tab==tab)return;
                switchTab(tab);
            });
            put(container,option,0,WRAP,tab==3?1.24f:tab==2?.88f:1,0);
        }
        add(body,container,16);
    }
    LinearLayout card(int top){
        LinearLayout v=box(false);v.setBackground(rounded(PANEL,20,EDGE));
        pad(v,compact?14:17,13);add(body,v,top);return v;
    }
    void field(LinearLayout group,Review.Row item,boolean detail,boolean module){
        boolean wrap=big||module||item.name.length()+item.value.length()>32;
        LinearLayout head=box(!wrap);
        int tint=detail?color(item.severity):TEAL;
        TextView key=Report.latin(item.name)?latin(item.name,15,LIGHT):label(item.name,15,LIGHT,true);
        TextView val=Report.latin(item.value)?latin(item.value,13,tint):label(item.value,13,tint,true);
        if(detail){val.setBackground(rounded(alpha(tint,21),10,0));pad(val,9,3);}
        if(wrap){add(head,key,0);put(head,val,WRAP,WRAP,0,4);}
        else{flex(head,key);gap(head,9);put(head,val,WRAP,WRAP,0,0);}
        add(group,head,1);
        if(!item.text.isEmpty()){
            TextView description=label(item.text,13.8f,SECOND,false);description.setLineSpacing(dp(2),1);
            add(group,description,5);
        }
    }
    private void openAppInfo() {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package",getPackageName(),null)));
        } catch(RuntimeException unavailable) {
            message("افتح إعدادات الهاتف ثم التطبيقات ثم فاحص الروت.");
        }
    }
    private void showRows(Review r) {
        int tab=session.tab;
        if(tab==0){
            add(body,action("تشخيص رسالة رفض تطبيق",GUIDE,false,t->diagnoseApp()),10);
            if(r.probe.granted()){
                LinearLayout totals=box(true);
                int n=0;for(Review.Row row:r.findings)if(row.severity==Review.OK)n++;
                badge(totals,"سليم",n,MINT);gap(totals,8);
                badge(totals,"تنبيهات",r.alerts,GOLD);gap(totals,8);
                badge(totals,"مشكلات",r.errors,PINK);add(body,totals,11);
            }
            for(Review.Row item:r.findings) {
                LinearLayout group=card(10);
                field(group,item,true,false);
                if(item.name.equals(Review.ANALYSIS)){
                    if(r.probe.basicOnly())add(group,action("بدء المقارنة بالروت",LAYERS,false,v->askRoot()),10);
                    else add(group,action("عرض الأدلة والحلول",LAYERS,false,v->switchTab(3)),10);
                }
                if(r.probe.incomplete()&&item.value.equals(r.probe.code))recovery(group);
                if(r.probe.extraFailed()&&item.value.equals(r.probe.get("extra")))
                    add(group,action("عرض قائمة الإضافات",LAYERS,false,v->switchTab(1)),10);
                if(item.name.equals(Review.KNOX))
                    add(group,action("عرض القراءات",CHIP,false,v->showFuse()),10);
                if((r.probe.status==Probe.Status.UNAVAILABLE||r.probe.status==Probe.Status.BLOCKED)
                        &&item.value.equals(r.probe.code)){
                    add(group,action("فتح معلومات التطبيق",INFO,false,v->openAppInfo()),10);
                }
            }
        } else if(tab==3){
            showConflicts(r);
        } else if(tab==1) {
            LinearLayout intro=card(10);
            if(!r.probe.hasInventory()) {
                add(intro,label("بيانات الإضافات غير متاحة",16,LIGHT,true),1);
                paragraph(intro,r.probe.incomplete()?"تأكّدت صلاحية الروت. جرّب القراءة المبسّطة لاستعادة القائمة.":r.probe.granted()?"تعذّرت قراءة مجلد الإضافات. راجع مدير الروت لمعرفة ما هو مثبت.":"يمكنك قراءة القائمة بالروت أو بدء فحص معمّق لمقارنة الإضافات.",GRAY);
                recovery(intro);
                return;
            }
            add(intro,label("الإضافات المفحوصة  ·  "+r.probe.modules.size(),16,LIGHT,true),1);
            int active=r.probe.modules.size()-r.probe.disabled-r.probe.pending;
            String states="مفعّلة "+active+"   ·   معطّلة "+r.probe.disabled;
            if(r.probe.pending>0)states+="   ·   بانتظار الإزالة "+r.probe.pending;
            add(intro,label(states,14,MINT,false),6);
            paragraph(intro,Review.CAUTION,GRAY);
            if(r.probe.get("inventory").equals("partial"))
                paragraph(intro,"الفحص جزئي بسبب حدّ المجلدات أو وجود روابط.",GOLD);
            if(r.probe.basicOnly()){
                paragraph(intro,"وضع الاستعادة يعرض القائمة دون مقارنة التعارضات.",ICE);
                add(intro,action("بدء المقارنة بالروت",LAYERS,false,t->askRoot()),10);
            }else recovery(intro);
            List<Review.Row> modules=r.moduleRows(true);
            int limit=session.showAll ? modules.size() : Math.min(20,modules.size());
            for(int i=0;i<limit;i++){
                final int index=i;
                LinearLayout item=card(10);field(item,modules.get(i),true,true);
                if(r.analysis.involvement[i]>0)add(item,action("أدلة هذه الإضافة",LAYERS,false,t->{
                    session.filter=index;session.page=0;session.tab=3;render();scroll.scrollTo(0,0);
                }),9);
            }
            if(limit<modules.size())add(body,action("عرض جميع الإضافات",LAYERS,false,v->{
                session.showAll=true; render();}),11);
        } else {
            LinearLayout device=card(12);
            int n=0;
            for(Review.Row row:r.device) {
                if(n++!=0){divider(device,12);put(device,new View(this),1,dp(10),0,0);}
                field(device,row,false,false);
            }
            add(body,action("تحديث بيانات الجهاز دون روت",REFRESH,false,v->start(false)),10);
        }
    }
    private void badge(LinearLayout parent,String name,int number,int tint) {
        LinearLayout tile=box(false);tile.setBackground(rounded(alpha(tint,20),15,0));pad(tile,3,6);
        TextView count=label(Integer.toString(number),19,tint,true);count.setGravity(Gravity.CENTER);
        TextView desc=label(name,12.5f,SECOND,false);desc.setGravity(Gravity.CENTER);
        add(tile,count,0);add(tile,desc,0);put(parent,tile,0,WRAP,1,0);
    }
    void render(){
        body.removeAllViews();header();hero(session.last);
        if(!session.running&&session.last!=null){
            buttons();quickChecks(session.last);tabs();showRows(session.last);
        }
        LinearLayout footer=box(true);footer.setGravity(Gravity.CENTER);
        glyph(footer,LOCK,GRAY,14);gap(footer,6);
        put(footer,label("فحص محلي   ·   للقراءة فقط",12.5f,GRAY,false),WRAP,WRAP,0,0);
        add(body,footer,19);
    }
    private static final int CREATE=803;
    private void exportSheet(){
        if(session.last==null || session.saving || session.running)return;
        final Review data=session.last;
        LinearLayout v=sheet("تصدير التقرير",EXPORT);
        paragraph(v,data.level()+"   ·   \u2066"+data.stamp("yyyy-MM-dd  HH:mm")+"\u2069",SECOND);
        if(data.probe.incomplete())paragraph(v,"تأكّدت صلاحية الروت. يتضمّن التقرير رمز توقّف الفحص الإضافي.",GOLD);
        else if(!data.probe.granted())paragraph(v,"لم يكتمل فحص الروت. سيحتوي التقرير على المعلومات المتاحة فقط.",GOLD);
        paragraph(v,"يشمل التقرير نتائج الفيوز والتعارضات والتوصيات. لا يتضمّن نص السجل أو قيم الإعدادات أو مسارات الملفات.",GRAY);
        final CheckBox checkbox=new CheckBox(this);
        checkbox.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        checkbox.setTextDirection(View.TEXT_DIRECTION_RTL);
        checkbox.setText("تضمين معرّفات الإضافات");
        checkbox.setContentDescription("تضمين معرّفات الإضافات");
        checkbox.setTextColor(LIGHT);checkbox.setChecked(false);
        checkbox.setTextSize(15);checkbox.setMinimumHeight(dp(48));
        if(!data.probe.modules.isEmpty())add(v,checkbox,10);
        LinearLayout pdf=action("حفظ بصيغة PDF",EXPORT,true,t->choose(new Report(data,checkbox.isChecked()),true));
        add(v,pdf,12);
        add(v,action("حفظ بصيغة TXT",EXPORT,false,t->choose(new Report(data,checkbox.isChecked()),false)),9);
        add(v,action("نسخ نص التقرير",COPY,false,t->{
            String text=new Report(data,checkbox.isChecked()).text();
            try{
                ClipData clip=ClipData.newPlainText("Root Check",text);
                android.os.PersistableBundle attrs=new android.os.PersistableBundle();
                attrs.putBoolean("android.content.extra.IS_SENSITIVE",true);
                clip.getDescription().setExtras(attrs);
                ((ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(clip);
                if(Build.VERSION.SDK_INT<33)message("نُسخ التقرير");
                dialog.dismiss();
            }catch(RuntimeException e){message("تعذّر النسخ. جرّب حفظ التقرير النصي.");}
        }),9);
        TextView cancel=label("إلغاء",15,GRAY,true);cancel.setGravity(Gravity.CENTER);cancel.setMinimumHeight(dp(48));
        actionable(cancel,Color.TRANSPARENT,14,0,"إلغاء",t->dialog.dismiss());add(v,cancel,5);
        showDialogWindow(dialog);
    }
    private void choose(Report report,boolean pdf) {
        if(session.pending!=null||session.saving)return;
        Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        save.addCategory(Intent.CATEGORY_OPENABLE);
        save.setType(pdf?"application/pdf":"text/plain");
        save.putExtra(Intent.EXTRA_TITLE,report.fileName(pdf));
        try {
            session.pending=report;session.wantsPdf=pdf;
            startActivityForResult(save,CREATE);
            dialog.dismiss();
        }catch(RuntimeException e){session.pending=null;message("لم يتوفر تطبيق لحفظ الملفات. يمكنك نسخ النص.");}
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==OPEN_LOG){
            Uri log=data==null?null:data.getData();
            if(result==RESULT_OK&&log!=null&&"content".equals(log.getScheme()))session.evidence(log);
            return;
        }
        if(code!=CREATE)return;
        Report requested=session.pending;
        session.pending=null;
        if(result!=RESULT_OK)return;
        Uri dest=data==null?null:data.getData();
        if(requested==null||dest==null||!"content".equals(dest.getScheme())){
            message("لم يُحفظ التقرير. أعد اختيار الملف من زر التقرير.");return;
        }
        session.export(dest,requested,session.wantsPdf);
    }
}
