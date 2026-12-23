package pro.yunin.schoolbell;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Both shapes use a single opaque material, common typography and shared theme. */
final class IndicatorView extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG);
    private final GlassProgress glass=new GlassProgress();
    private Schedule.Status s;
    private boolean light;
    private int style;
    IndicatorView(Context c){super(c);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
    void update(Schedule.Status status,int style,boolean light){s=status;this.style=IndicatorLayout.style(style);this.light=light;setContentDescription(status==null?"Загрузка расписания":status.label+(status.active()?" "+status.timer():""));invalidate();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);Repository repository=Repository.get(getContext());glass.colors(repository.lessonColor(),repository.breakColor());float w=getWidth(),h=getHeight();if(w<5||h<5)return;
        int bg=light?0xFFF2F6FC:0xFF132238,fg=light?0xFF172E48:0xFFF2F7FC;
        IndicatorLayout l=new IndicatorLayout(w,h,style);
        float cw=l.width,ch=l.height,left=l.left,top=l.top,cx=w/2;
        float rad=Math.min(cw,ch)*.06f;
        p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(bg);c.drawRoundRect(left,top,left+cw,top+ch,rad,rad,p);
        String label=s==null?"Загрузка расписания":s.label;
        if(s==null||!s.active()){
            drawText(c,label,cx,h/2,Math.min(ch*.19f,cw*.080f),fg,false,cw*.90f);
            return;
        }
        int timer=s.warn()?(light?0xFFB52029:0xFFFF777D):fg;
        if(style==IndicatorLayout.CLOCK){
            float diameter=l.diameter;
            float cy=top+ch*.445f,tube=diameter*.145f,r=diameter/2-tube/2;
            glass.ring(c,cx,cy,r,tube,s);
            float inner=diameter-2*tube;
            drawText(c,s.timer(),cx,cy,diameter*.23f,timer,true,inner*.83f);
            drawText(c,label,cx,top+ch*.92f,Math.min(ch*.095f,cw*.085f),fg,false,cw*.90f);
        }else{
            // Portrait bar now extends to roughly 35% of its card width
            // (nearly three times the old 20% of a much shorter card).
            RectF bar=new RectF(left+cw*.045f,top+ch*.075f,left+cw*.955f,top+ch*.075f+l.barHeight);
            glass.bar(c,bar,s);
            drawText(c,s.timer(),cx,top+ch*.65f,Math.min(ch*.28f,cw*.23f),timer,true,cw*.91f);
            drawText(c,label,cx,top+ch*.89f,Math.min(ch*.13f,cw*.085f),fg,false,cw*.91f);
        }
    }
    private void drawText(Canvas c,String text,float x,float y,float size,int color,boolean mono,float max){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setTypeface(Typeface.create(mono?"sans-serif-condensed":"sans-serif-medium",Typeface.BOLD));p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);if(p.measureText(text)>max)p.setTextSize(size*max/p.measureText(text));p.setColor(color);p.setShadowLayer(Math.max(1,size*.035f),1,2,light?0x506D7780:0xC0000000);Paint.FontMetrics fm=p.getFontMetrics();c.drawText(text,x,y-(fm.ascent+fm.descent)/2,p);p.clearShadowLayer();}
}
