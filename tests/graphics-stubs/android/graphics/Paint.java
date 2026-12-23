package android.graphics;
/** Test double: deliberately preserves alpha across setShader, like Android. */
public final class Paint {
    public static final int ANTI_ALIAS_FLAG=1,DITHER_FLAG=4;
    public enum Style{FILL,STROKE}
    public enum Cap{BUTT,ROUND}
    private int alpha=255;
    public Shader shader; public Style style=Style.FILL; public Cap cap=Cap.BUTT; public float width;
    public Paint(int flags){}
    public void setShader(Shader s){shader=s;}
    public void setColor(int c){alpha=c>>>24;}
    public void setAlpha(int a){alpha=a;}
    public int getAlpha(){return alpha;}
    public void setStyle(Style s){style=s;}
    public void setStrokeWidth(float w){width=w;}
    public void setStrokeCap(Cap c){cap=c;}
}
