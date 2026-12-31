package dev.majed.rootcheck;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class Art {
    static final int CHIP=1, INFO=2, LAYERS=3, REFRESH=4, COPY=5, GUIDE=6, BACK=7, SHIELD=8, LOCK=9, CHECK=10, EXPORT=11, WAVE=12;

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
                case EXPORT: line(c,12,2,12,15);line(c,7.5f,10.5f,12,15,16.5f,10.5f);line(c,4,15,4,20,20,20,20,15);break;
                case WAVE:line(c,1.5f,12,6,12,9,4,14,20,17,11,22,11);break;
                case CHECK: line(c,4.5f,12,9.5f,17,20,6.5f);break;
            }
            c.restore();
        }
    }

    static final class Emblem extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final int color;
        final boolean ok;
        final Path shield=new Path(), pulse=new Path();
        final RadialGradient glow;
        Emblem(Context c,int tint,boolean good) {
            super(c);color=tint;ok=good;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            glow=new RadialGradient(0,0,64,alpha(tint,85),alpha(tint,0),Shader.TileMode.CLAMP);
            shield.moveTo(0,-33);shield.lineTo(27,-23);shield.lineTo(27,-3);
            shield.cubicTo(27,15,9,28,0,32);shield.cubicTo(-9,28,-27,15,-27,-3);
            shield.lineTo(-27,-23);shield.close();
            if(good){pulse.moveTo(-14,-1);pulse.lineTo(-4,9);pulse.lineTo(15,-11);}
            else {pulse.moveTo(-18,-2);pulse.lineTo(-10,-2);pulse.lineTo(-5,-13);
                pulse.lineTo(4,10);pulse.lineTo(9,-4);pulse.lineTo(18,-4);}
        }
        @Override protected void onDraw(Canvas c) {
            float s=Math.min(getWidth(),getHeight())/132f;
            c.save();c.translate(getWidth()/2f,getHeight()/2f);c.scale(s,s);
            p.setStyle(Paint.Style.FILL);p.setShader(glow);c.drawCircle(0,0,64,p);p.setShader(null);
            p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
            p.setColor(alpha(color,75));p.setStrokeWidth(.9f);c.drawCircle(0,0,48,p);
            for(int i=0;i<60;i++) {
                p.setStrokeWidth(i%5==0?2.6f:1.3f);p.setColor(alpha(color,i%5==0?225:90));
                c.drawLine(0,-54,0,i%5==0?-60:-56,p);c.rotate(6);
            }
            p.setStrokeWidth(2.2f);p.setColor(color);
            c.drawArc(-48,-48,48,48,150,60,false,p);c.drawArc(-48,-48,48,48,-30,60,false,p);
            p.setStyle(Paint.Style.FILL);p.setColor(0xff142040);c.drawPath(shield,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3.4f);p.setColor(color);c.drawPath(shield,p);
            p.setStrokeWidth(4);c.drawPath(pulse,p);c.restore();
        }
    }
}
