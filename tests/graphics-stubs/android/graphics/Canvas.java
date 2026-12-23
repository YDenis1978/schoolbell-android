package android.graphics;
import java.util.ArrayList;
public final class Canvas {
    public static final class Call{
        public final String kind;public final int alpha;public final Shader shader;public final Paint.Style style;public final float width,sweep;
        Call(String k,Paint p,float s){kind=k;alpha=p.getAlpha();shader=p.shader;style=p.style;width=p.width;sweep=s;}
    }
    public final ArrayList<Call> calls=new ArrayList<>();
    public void drawRoundRect(RectF r,float x,float y,Paint p){calls.add(new Call("bar",p,0));}
    public void drawOval(RectF r,Paint p){calls.add(new Call("oval",p,360));}
    public void drawArc(RectF r,float start,float sweep,boolean useCenter,Paint p){calls.add(new Call("arc",p,sweep));}
    public void drawCircle(float x,float y,float radius,Paint p){calls.add(new Call("cap",p,0));}
}
