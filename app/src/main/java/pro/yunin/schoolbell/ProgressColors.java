package pro.yunin.schoolbell;

/** Timeline colours shared by bar, ring and widget. No Android dependency. */
final class ProgressColors {
    static final int BLUE=0xFF218FF9, GREEN=0xFF16CF69, RED=0xFFFA1E1E;
    static final String[] NAMES={"По умолчанию","Голубой","Зелёный","Бирюзовый","Фиолетовый","Оранжевый","Розовый"};
    static final int[] OPTIONS={0,BLUE,GREEN,0xFF00BCD4,0xFF9865EE,0xFFFF9800,0xFFE84DAB};
    static int selected(int index,int def){return index>0&&index<OPTIONS.length?OPTIONS[index]:def;}
    static float clamp(float v){return Math.max(0,Math.min(1,v));}
    static float warningStart(long total){return total<=0?1:Math.max(0,1-300f/total);}
    static int base(Schedule.Status s){return base(s,BLUE,GREEN);}
    static int base(Schedule.Status s,int lesson,int rest){return s!=null&&("break".equals(s.kind)||"zero".equals(s.kind))?rest:lesson;}
    static int value(Schedule.Status s,float position){
        return value(s,position,BLUE,GREEN);
    }
    static int value(Schedule.Status s,float position,int lesson,int rest){
        int a=base(s,lesson,rest);if(s==null||!s.active()||!s.warn())return a;
        float start=warningStart(s.total),reached=s.progress(),x=Math.min(clamp(position),reached);
        if(x<=start||start>=1)return a;
        float t=clamp((x-start)/(1-start));t=t*t*(3-2*t);
        return linearMix(a,RED,t);
    }
    static final class Ramp{
        final int[] colors;final float[] positions;
        Ramp(int[] c,float[] p){colors=c;positions=p;}
    }
    static Ramp ramp(Schedule.Status s){
        return ramp(s,BLUE,GREEN);
    }
    static Ramp ramp(Schedule.Status s,int lesson,int rest){
        int base=base(s,lesson,rest);float start=s==null?1:warningStart(s.total),reached=s==null?0:s.progress();
        if(s==null||!s.active()||!s.warn()||reached<=start)return new Ramp(new int[]{base,base},new float[]{0,1});
        // Exact warning boundary: no gradient before the last 300 seconds.
        // Sample only the reached part of that interval, preserving smoothness
        // even for very short or very long lessons.
        int n=(start>0?1:0)+33+(reached<1?1:0);
        int[] cols=new int[n];float[] pos=new float[n];int j=0;
        if(start>0){cols[j]=base;pos[j++]=0;}
        for(int i=0;i<=32;i++){float x=start+(reached-start)*i/32f;pos[j]=x;cols[j++]=value(s,x,lesson,rest);}
        if(reached<1){pos[j]=1;cols[j]=value(s,reached,lesson,rest);}
        return new Ramp(cols,pos);
    }
    private static int channel(int a,int b,float t){return Math.round((float)Math.sqrt((1-t)*a*a+t*b*b));}
    static int linearMix(int a,int b,float t){
        t=clamp(t);
        return 0xFF000000|channel((a>>16)&255,(b>>16)&255,t)<<16|channel((a>>8)&255,(b>>8)&255,t)<<8|channel(a&255,b&255,t);
    }
}
