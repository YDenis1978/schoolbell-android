package android.graphics;
public class Shader {
    public enum TileMode{CLAMP}
    public final int[] colors; public final float[] positions;
    Shader(int[] c,float[] p){colors=c.clone();positions=p==null?null:p.clone();if(p!=null){if(c.length!=p.length)throw new AssertionError("Mismatched shader stops");for(int i=1;i<p.length;i++)if(p[i]<p[i-1])throw new AssertionError("Nonmonotonic stops");}}
    public boolean opaque(){for(int c:colors)if(c>>>24!=255)return false;return true;}
    public void setLocalMatrix(Matrix m){}
}
