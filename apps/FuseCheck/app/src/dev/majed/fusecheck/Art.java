package dev.majed.fusecheck;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class Art {
    static final int CHIP=1, INFO=2, LAYERS=3, REFRESH=4, COPY=5, GUIDE=6, BACK=7, SHIELD=8, LOCK=9, CHECK=10;

    static int alpha(int color, int opacity) {
        return (color & 0xFFFFFF) | (opacity << 24);
    }
    static final class Icon extends View {
        final int kind, color;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        Icon(Context c, int glyph, int tint) {
            super(c);
            kind = glyph; color = tint;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(tint); paint.setStrokeWidth(1.7f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }
        void line(Canvas c, float... pts) {
            path.reset(); path.moveTo(pts[0],pts[1]);
            for (int n=2;n<pts.length;n+=2) path.lineTo(pts[n],pts[n+1]);
            c.drawPath(path,paint);
        }
        @Override protected void onDraw(Canvas c) {
            c.save(); c.scale(getWidth()/24f,getHeight()/24f);
            switch(kind) {
                case CHIP:
                    c.drawRoundRect(4.5f,4.5f,19.5f,19.5f,3,3,paint);
                    for (int i=8;i<18;i+=4) {
                        c.drawLine(i,1.7f,i,4.5f,paint); c.drawLine(i,19.5f,i,22.3f,paint);
                        c.drawLine(1.7f,i,4.5f,i,paint); c.drawLine(19.5f,i,22.3f,i,paint);
                    }
                    paint.setStrokeWidth(1.4f);
                    line(c,7.4f,12.2f,9.5f,12.2f,11,8.7f,13,15.3f,14.5f,11.8f,16.6f,11.8f);
                    paint.setStrokeWidth(1.7f); break;
                case INFO:
                    c.drawCircle(12,12,9.3f,paint);
                    c.drawPoint(12,7.6f,paint);line(c,12,11,12,16.5f); break;
                case LAYERS:
                    line(c,2,7.4f,12,2.8f,22,7.4f,12,12,2,7.4f);
                    line(c,2,12,12,16.6f,22,12);line(c,2,16.6f,12,21.2f,22,16.6f); break;
                case REFRESH:
                    c.drawArc(4,4,20,20,-40,292,false,paint);
                    line(c,20,2.6f,20,8,14.6f,8); break;
                case COPY:
                    c.drawRoundRect(8,8,21,21,2.6f,2.6f,paint);
                    path.reset();path.moveTo(4.6f,16);path.quadTo(2.8f,16,2.8f,13.6f);
                    path.lineTo(2.8f,5.4f);path.quadTo(2.8f,2.8f,5.4f,2.8f);
                    path.lineTo(13.4f,2.8f);path.quadTo(16,2.8f,16,5);
                    c.drawPath(path,paint);break;
                case GUIDE:
                    c.drawRoundRect(5.4f,2,18.6f,22,2.8f,2.8f,paint);
                    line(c,10.5f,18.9f,13.5f,18.9f);line(c,12,6,12,14);
                    line(c,9,11,12,14,15,11);break;
                case BACK: line(c,14.5f,5.5f,8,12,14.5f,18.5f);break;
                case SHIELD:
                    path.reset(); path.moveTo(12,2);path.lineTo(20,5);path.lineTo(20,11);
                    path.quadTo(20,18,12,22);path.quadTo(4,18,4,11);path.lineTo(4,5);path.close();
                    c.drawPath(path,paint);line(c,8.5f,11.5f,11,14,15.8f,9.3f);break;
                case LOCK:
                    c.drawRoundRect(5,10,19,21,2.2f,2.2f,paint);
                    c.drawArc(7.5f,2,16.5f,11,180,180,false,paint);
                    line(c,7.5f,6.5f,7.5f,10);line(c,16.5f,6.5f,16.5f,10);line(c,12,14.5f,12,16.8f);break;
                case CHECK: line(c,4.5f,12,9.5f,17,20,6.5f);break;
            }
            c.restore();
        }
    }

    // A chip with a fixed numeric display. The outer ticks are decorative and do not
    // imply that there is a numerical confidence score.
    static final class Sensor extends View {
        final int accent;
        final String value;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RadialGradient glow;
        final LinearGradient surface;
        Sensor(Context c, String reading, int color) {
            super(c);
            accent=color;
            value=reading;
            glow = new RadialGradient(0,0,73,new int[]{alpha(accent,72),alpha(accent,21),alpha(accent,0)},
                    new float[]{0f,.57f,1f},Shader.TileMode.CLAMP);
            surface = new LinearGradient(-30,-30,25,30,0xFF1C3343,0xFF091522,Shader.TileMode.CLAMP);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas c) {
            c.save();
            c.translate(getWidth()/2f,getHeight()/2f);
            float scale=Math.min(getWidth(),getHeight())/142f;
            c.scale(scale,scale);
            p.setStyle(Paint.Style.FILL);p.setShader(glow);c.drawCircle(0,0,71,p);p.setShader(null);
            p.setStrokeCap(Paint.Cap.ROUND);p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(0.7f);p.setColor(alpha(accent,72));c.drawCircle(0,0,55,p);
            for(int i=0;i<64;i++) {
                boolean big=i%8==0;
                p.setStrokeWidth(big ? 2.2f:1.35f);
                p.setColor(alpha(accent,big ? 220:85));
                c.drawLine(0,-61,0,big?-66:-63,p);c.rotate(360f/64f);
            }
            p.setColor(alpha(accent,215));p.setStrokeWidth(1.7f);
            for (int i=0;i<4;i++) {
                c.drawArc(-55,-55,55,55,-13,26,false,p);
                c.rotate(90);
            }
            for (int side=0;side<4;side++) {
                for(int i=-2;i<3;i++){
                    p.setStrokeWidth(2.7f);
                    p.setColor(alpha(accent,200));
                    c.drawLine(i*10,-36,i*10,-41,p);
                    p.setStrokeWidth(1);p.setColor(alpha(accent,95));
                    c.drawLine(i*10,-42,i*11,-46+Math.abs(i),p);
                }
                c.rotate(90);
            }
            p.setStyle(Paint.Style.FILL);p.setShader(surface);
            c.drawRoundRect(-35,-35,35,35,10,10,p);p.setShader(null);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.1f);p.setColor(accent);
            c.drawRoundRect(-35,-35,35,35,10,10,p);
            p.setStrokeWidth(1);p.setColor(alpha(accent,78));
            c.drawRoundRect(-30,-30,30,30,6.5f,6.5f,p);
            p.setStyle(Paint.Style.FILL); p.setColor(accent); c.drawCircle(-23,-23,1.7f,p);
            p.setTypeface(Typeface.create(Typeface.MONOSPACE,Typeface.BOLD));
            p.setTextSize(value.length()==1?32:25);
            p.setTextAlign(Paint.Align.CENTER);c.drawText(value,0,-(p.ascent()+p.descent())/2f,p);
            c.restore();
        }
    }
}
