package pro.yunin.schoolbell;

import android.graphics.*;

/** One opaque glass material for both indicators, the home bar and the widget. */
final class GlassProgress {
    private static final int[] TRACK={0xFFA8ACB1,0xFF777D85,0xFF666C74,0xFF858A92};
    private int lesson=ProgressColors.BLUE,rest=ProgressColors.GREEN;
    void colors(int a,int b){lesson=a;rest=b;}
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG);
    // A Paint retains its alpha even after setShader. Reset both colour and
    // alpha before EACH shader, including after translucent highlights/rims.
    // Previously the rim/shade of one frame made the next frame nearly
    // transparent; only the separately drawn round end caps stayed opaque.
    private void shader(Shader s){p.setShader(null);p.setColor(0xFFFFFFFF);p.setAlpha(255);p.setShader(s);}
    private void solid(int c){p.setShader(null);p.setColor(c);}
    private void finish(){p.setShader(null);p.setAlpha(255);p.setStyle(Paint.Style.FILL);}
    void bar(Canvas c,RectF rect,Schedule.Status s){
        float w=rect.width(),h=rect.height();if(w<=0||h<=0)return;
        float radius=Math.min(w/2,h*.22f);
        p.setStyle(Paint.Style.FILL);
        shader(new LinearGradient(0,rect.top,0,rect.bottom,TRACK,new float[]{0,.32f,.78f,1},Shader.TileMode.CLAMP));
        c.drawRoundRect(rect,radius,radius,p);
        float progress=s==null?0:s.progress();
        if(progress>0){
            RectF fill=new RectF(rect.left,rect.top,rect.left+w*progress,rect.bottom);
            float rr=Math.min(radius,fill.width()/2);ProgressColors.Ramp ramp=ProgressColors.ramp(s,lesson,rest);
            shader(new LinearGradient(rect.left,0,rect.right,0,ramp.colors,ramp.positions,Shader.TileMode.CLAMP));
            c.drawRoundRect(fill,rr,rr,p);
            // These semitransparent highlights composite onto the already solid
            // fill. The resulting material itself is opaque.
            shader(new LinearGradient(0,rect.top,0,rect.bottom,new int[]{0x62FFFFFF,0x35FFFFFF,0x08FFFFFF,0x00000000,0x21000000},new float[]{0,.16f,.32f,.62f,1},Shader.TileMode.CLAMP));
            c.drawRoundRect(fill,rr,rr,p);
        }
        // Neutral rim only; the unfilled area never gets a red outline.
        float inset=Math.max(.5f,h*.018f);RectF rim=new RectF(rect);rim.inset(inset,inset);
        if(rim.width()>0&&rim.height()>0){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(inset);solid(0x56F8FCFF);c.drawRoundRect(rim,Math.max(0,radius-inset),Math.max(0,radius-inset),p);}
        finish();
    }
    void ring(Canvas c,float cx,float cy,float radius,float tube,Schedule.Status s){
        if(radius<=tube/2||tube<=0)return;
        RectF oval=new RectF(cx-radius,cy-radius,cx+radius,cy+radius);
        float outer=radius+tube/2,inner=(radius-tube/2)/outer,mid=inner+(1-inner)*.58f;
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(tube);p.setStrokeCap(Paint.Cap.BUTT);
        shader(new RadialGradient(cx,cy,outer,new int[]{TRACK[2],TRACK[2],TRACK[0],TRACK[1]},new float[]{0,inner,mid,1},Shader.TileMode.CLAMP));
        c.drawOval(oval,p);
        float progress=s==null?0:s.progress();
        if(progress>0){
            ProgressColors.Ramp ramp=ProgressColors.ramp(s,lesson,rest);
            SweepGradient gradient=new SweepGradient(cx,cy,ramp.colors,ramp.positions);Matrix matrix=new Matrix();matrix.setRotate(-90,cx,cy);gradient.setLocalMatrix(matrix);
            // Full-width, solid arc. The caps use exact endpoint colours,
            // so no seam appears at 12 o'clock or at the moving endpoint.
            shader(gradient);c.drawArc(oval,-90,360*progress,false,p);
            if(progress<.99999f){
                double a=progress*Math.PI*2;float ex=cx+(float)Math.sin(a)*radius,ey=cy-(float)Math.cos(a)*radius;
                p.setStyle(Paint.Style.FILL);solid(ProgressColors.base(s,lesson,rest));c.drawCircle(cx,cy-radius,tube/2,p);
                solid(ProgressColors.value(s,progress,lesson,rest));c.drawCircle(ex,ey,tube/2,p);
            }
            // One continuous rounded highlight over the whole arc and caps,
            // not isolated translucent dots. Same glass as the bar.
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(tube);p.setStrokeCap(Paint.Cap.ROUND);
            float shine=inner+(1-inner)*.80f,shade=inner+(1-inner)*.28f;
            shader(new RadialGradient(cx,cy,outer,new int[]{0x24000000,0x24000000,0x00000000,0x52FFFFFF,0x10FFFFFF},new float[]{0,inner,shade,shine,1},Shader.TileMode.CLAMP));
            c.drawArc(oval,-90,360*progress,false,p);
        }
        finish();
    }
}
