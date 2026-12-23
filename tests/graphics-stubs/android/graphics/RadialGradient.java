package android.graphics;
public final class RadialGradient extends Shader{
    public RadialGradient(float a,float b,float r,int[] colors,float[] p,TileMode mode){super(colors,p);if(r<=0)throw new AssertionError();}
}
