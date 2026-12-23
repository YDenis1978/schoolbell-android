package pro.yunin.schoolbell;
public final class ProgressColorsTest {
    static int checks;
    static void ok(boolean b){checks++;if(!b)throw new AssertionError("Check "+checks);}
    static Schedule.Status status(String kind,long total,long remaining){
        return new Schedule.Status(kind,kind,new Schedule.Slot(1,0,(int)(total/60),kind),null,remaining,total);
    }
    static int ch(int rgb,int shift){return rgb>>shift&255;}
    static void ramp(Schedule.Status s){
        ProgressColors.Ramp ramp=ProgressColors.ramp(s);ok(ramp.positions.length==ramp.colors.length);
        ok(ramp.positions[0]==0&&ramp.positions[ramp.positions.length-1]==1);
        for(int i=1;i<ramp.positions.length;i++)ok(ramp.positions[i]>=ramp.positions[i-1]);
        for(int i=0;i<ramp.positions.length;i++)if(ramp.positions[i]<=ProgressColors.warningStart(s.total))ok(ramp.colors[i]==ProgressColors.base(s));
        if(s.warn()&&s.progress()>ProgressColors.warningStart(s.total))ok(ramp.colors[ramp.colors.length-1]==ProgressColors.value(s,s.progress()));
    }
    public static void main(String[] args){
        for(String kind:new String[]{"lesson","break","zero"})for(long total:new long[]{120,300,600,1800,2400,7200}){
            float start=ProgressColors.warningStart(total);
            int base=ProgressColors.base(status(kind,total,total));
            for(long remain:new long[]{total,Math.min(301,total),Math.min(300,total),Math.min(299,total),Math.min(180,total),Math.min(60,total),1}){
                Schedule.Status s=status(kind,total,remain);float reached=s.progress();
                ok(ProgressColors.value(s,0)==base);
                ok(ProgressColors.value(s,start)==base);
                if(remain>=300)ok(ProgressColors.value(s,reached)==base);
                if(remain<Math.min(300,total)&&reached>start){int c=ProgressColors.value(s,reached);ok(ch(c,16)>=ch(base,16));ok(ch(c,8)<=ch(base,8));ok(ch(c,0)<=ch(base,0));}
                ok(ProgressColors.value(s,1)==ProgressColors.value(s,reached));
                ramp(s);
            }
        }
        Schedule.Status s=status("break",600,135);
        ok(ProgressColors.warningStart(600)==.5f);ok(ProgressColors.value(s,.49f)==ProgressColors.GREEN);ok(ProgressColors.value(s,.60f)!=ProgressColors.GREEN);
        ok(ProgressColors.warningStart(2400)==.875f);ok(ProgressColors.warningStart(120)==0);ok(ProgressColors.warningStart(0)==1);
        for(int legacy=0;legacy<6;legacy++)ok(IndicatorLayout.fromAppearance(legacy)==(legacy>=4?IndicatorLayout.CLOCK:IndicatorLayout.BAR));
        for(int shape=0;shape<3;shape++)ok(IndicatorLayout.fromLegacyShape(shape)==(shape==2?IndicatorLayout.CLOCK:IndicatorLayout.BAR));
        ok(IndicatorLayout.style(-1)==IndicatorLayout.BAR);ok(IndicatorLayout.style(999)==IndicatorLayout.BAR);
        for(float width:new float[]{240,288,328,400,600,1080})for(float height:new float[]{320,450,640,920}){
            IndicatorLayout bar=new IndicatorLayout(width,height,IndicatorLayout.BAR);
            IndicatorLayout ring=new IndicatorLayout(width,height,IndicatorLayout.CLOCK);
            ok(bar.width<=width&&bar.height<=height&&bar.left>=0&&bar.top>=0);
            ok(ring.width<=width&&ring.height<=height&&ring.left>=0&&ring.top>=0);
            ok(bar.barHeight>=bar.height*.30f&&bar.barHeight<=bar.height*.38f+.001f);
            ok(ring.diameter<=ring.width&&ring.diameter<=ring.height);
        }
        Schedule.Status active=status("lesson",2400,1200);
        ok(NotificationProgress.value(active)==500);
        ok(NotificationProgress.value(status("break",600,135))==775);
        ok(NotificationProgress.value(null)==-1);
        ok(NotificationProgress.value(new Schedule.Status("off","Занятий нет",null,null,0,0))==-1);
        ok(!NotificationProgress.key(active,true).equals(NotificationProgress.key(active,false)));
        ok(!NotificationProgress.key(active,true).equals(NotificationProgress.key(status("break",600,135),true)));
        // No HSV dark-blue detour: each channel moves monotonically toward red.
        for(int base:new int[]{ProgressColors.BLUE,ProgressColors.GREEN}){
            int last=base;
            for(int i=1;i<=100;i++){int v=ProgressColors.linearMix(base,ProgressColors.RED,i/100f);ok(ch(v,16)>=ch(last,16));ok(ch(v,8)<=ch(last,8));ok(ch(v,0)<=ch(last,0));last=v;}
            ok(last==ProgressColors.RED);
        }
        ok(ProgressColors.NAMES.length==ProgressColors.OPTIONS.length);
        ok(ProgressColors.selected(0,ProgressColors.GREEN)==ProgressColors.GREEN);
        ok(ProgressColors.selected(999,ProgressColors.BLUE)==ProgressColors.BLUE);
        for(int i=1;i<ProgressColors.OPTIONS.length;i++)for(String kind:new String[]{"lesson","break","zero"}){
            int color=ProgressColors.OPTIONS[i];ok(ProgressColors.selected(i,0)==color);
            int lesson=kind.equals("lesson")?color:ProgressColors.BLUE,rest=kind.equals("lesson")?ProgressColors.GREEN:color;
            Schedule.Status custom=status(kind,600,135);
            ok(ProgressColors.base(custom,lesson,rest)==color);
            ok(ProgressColors.value(custom,.5f,lesson,rest)==color);
            ProgressColors.Ramp customRamp=ProgressColors.ramp(custom,lesson,rest);
            ok(customRamp.colors[0]==color);
            ok(customRamp.colors[customRamp.colors.length-1]==ProgressColors.value(custom,custom.progress(),lesson,rest));
            for(int c:customRamp.colors)ok((c>>>24)==255);
        }
        System.out.println("ProgressColorsTest: "+checks+" checks passed");
    }
}
