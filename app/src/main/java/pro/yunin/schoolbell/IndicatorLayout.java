package pro.yunin.schoolbell;

/** Display-independent proportions; keep the two shapes and both themes in sync. */
final class IndicatorLayout {
    static final int BAR=0,CLOCK=1;
    static int style(int value){return value==CLOCK?CLOCK:BAR;}
    static int fromAppearance(int legacy){return legacy==4||legacy==5?CLOCK:BAR;}
    static int fromLegacyShape(int legacy){return legacy==2?CLOCK:BAR;}
    final float width,height,left,top,barHeight,diameter;
    IndicatorLayout(float w,float h,int style){
        w=Math.max(0,w);h=Math.max(0,h);boolean ring=style(style)==CLOCK;
        width=Math.min(w,ring?h*1.04f:h*1.55f);
        height=Math.min(h,width*(ring?1.06f:1.04f));
        left=(w-width)/2;top=(h-height)/2;
        barHeight=Math.min(height*.38f,width*.35f);
        diameter=Math.min(width*.94f,height*.80f);
    }
}
