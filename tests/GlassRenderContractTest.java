package pro.yunin.schoolbell;
import android.graphics.*;

/** Tests actual renderer calls against Paint state doubles. This is not a GPU/device screenshot test. */
public final class GlassRenderContractTest {
    static int checks;
    static void ok(boolean b){checks++;if(!b)throw new AssertionError("Check "+checks);}
    static Schedule.Status s(String kind,long length,long remaining){return new Schedule.Status(kind,kind,new Schedule.Slot(1,0,(int)(length/60),kind),null,remaining,length);}
    static void opaque(Canvas.Call c,String type){ok(c.kind.equals(type));ok(c.shader!=null&&c.shader.opaque());ok(c.alpha==255);}
    public static void main(String[] args){
        GlassProgress renderer=new GlassProgress();
        for(String kind:new String[]{"lesson","break","zero"})for(long remaining:new long[]{2399,1200,300,150,1}){
            Schedule.Status s=s(kind,2400,remaining);
            // Multiple repeated frames with the same reused Paint, as in the actual activity.
            for(int frame=0;frame<4;frame++){
                Canvas c=new Canvas();renderer.bar(c,new RectF(0,0,320,112),s);
                opaque(c.calls.get(0),"bar");opaque(c.calls.get(1),"bar");
                ok(c.calls.get(1).style==Paint.Style.FILL);
                ok(!c.calls.get(2).shader.opaque());ok(c.calls.get(2).alpha==255);
                c=new Canvas();renderer.ring(c,150,150,100,36,s);
                opaque(c.calls.get(0),"oval");opaque(c.calls.get(1),"arc");
                ok(c.calls.get(1).shader instanceof SweepGradient);ok(c.calls.get(1).style==Paint.Style.STROKE);
                ok(c.calls.get(1).width==36);ok(Math.abs(c.calls.get(1).sweep-360*s.progress())<.001f);
                for(Canvas.Call call:c.calls)if(call.kind.equals("cap"))ok(call.alpha==255);
            }
        }
        Canvas c=new Canvas();renderer.ring(c,150,150,100,36,null);opaque(c.calls.get(0),"oval");ok(c.calls.size()==1);
        c=new Canvas();renderer.bar(c,new RectF(0,0,320,112),null);opaque(c.calls.get(0),"bar");
        for(int i=1;i<ProgressColors.OPTIONS.length;i++){
            int custom=ProgressColors.OPTIONS[i];renderer.colors(custom,custom);
            for(String kind:new String[]{"lesson","break","zero"}){
                Schedule.Status slot=s(kind,600,135);
                Canvas bar=new Canvas();renderer.bar(bar,new RectF(0,0,320,112),slot);
                opaque(bar.calls.get(1),"bar");ok(bar.calls.get(1).shader.colors[0]==custom);
                Canvas ring=new Canvas();renderer.ring(ring,150,150,100,36,slot);
                opaque(ring.calls.get(1),"arc");ok(ring.calls.get(1).shader.colors[0]==custom);
                ok(ring.calls.get(1).shader.colors[ring.calls.get(1).shader.colors.length-1]==ProgressColors.value(slot,slot.progress(),custom,custom));
            }
        }
        System.out.println("GlassRenderContractTest: "+checks+" checks passed");
    }
}
