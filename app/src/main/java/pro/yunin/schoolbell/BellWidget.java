package pro.yunin.schoolbell;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.widget.*;
import android.graphics.*;
import android.os.Bundle;
public class BellWidget extends AppWidgetProvider {
    static final int COMPACT=0,WIDE=1,CLOCK=2;
    int style(){return COMPACT;}
    static void updateAll(Context c){
        AppWidgetManager am=AppWidgetManager.getInstance(c);
        safeUpdate(c,am,am.getAppWidgetIds(new ComponentName(c,BellWidget.class)),COMPACT);
        safeUpdate(c,am,am.getAppWidgetIds(new ComponentName(c,WideBellWidget.class)),WIDE);
        safeUpdate(c,am,am.getAppWidgetIds(new ComponentName(c,ClockBellWidget.class)),CLOCK);
    }
    static void safeUpdate(Context c,AppWidgetManager am,int[] ids,int style){
        try{update(c,am,ids,style);}catch(RuntimeException e){android.util.Log.w("SchoolBell","Widget update failed",e);}
    }
    static void update(Context c,AppWidgetManager am,int[] ids,int style){
        if(ids.length==0)return;
        Repository r=Repository.get(c);Schedule m=r.schedule;Schedule.Status s=m==null?null:m.status(r.now());
        boolean light=r.isLight();int fg=light?0xFF192E47:0xFFFFFFFF,secondary=light?0xFF51667F:0xFFB6DBFF;
        int timer=s!=null&&s.warn()?(light?0xFFB52029:0xFFFF777D):fg;
        String label=s==null?"Загрузка расписания":s.label,time=s==null||!s.active()?"—:—":s.timer();
        RemoteViews v=new RemoteViews(c.getPackageName(),style==WIDE?R.layout.bell_widget_wide:style==CLOCK?R.layout.bell_widget_clock:R.layout.bell_widget);
        v.setInt(R.id.widget_root,"setBackgroundResource",light?R.drawable.widget_bg_light:R.drawable.widget_bg);
        v.setTextViewText(R.id.widget_status,label);v.setTextColor(R.id.widget_status,fg);
        GlassProgress glass=new GlassProgress();glass.colors(r.lessonColor(),r.breakColor());
        Bitmap bitmap;
        if(style==CLOCK){
            bitmap=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(bitmap);glass.ring(canvas,128,128,106,32,s);
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(timer);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));p.setTextSize(51);
            if(p.measureText(time)>162)p.setTextSize(51*162/p.measureText(time));
            Paint.FontMetrics f=p.getFontMetrics();canvas.drawText(time,128,128-(f.ascent+f.descent)/2,p);
            v.setContentDescription(R.id.widget_progress,label+" "+time);
        }else{
            v.setTextViewText(R.id.widget_time,time);v.setTextColor(R.id.widget_time,timer);
            bitmap=Bitmap.createBitmap(480,28,Bitmap.Config.ARGB_8888);
            glass.bar(new Canvas(bitmap),new RectF(1,1,479,27),s);
            if(style==WIDE){
                String detail=s!=null&&s.active()?Schedule.hh(s.slot.start)+" – "+Schedule.hh(s.slot.end):"";
                if(s!=null&&s.next!=null)detail+=(detail.isEmpty()?"":" · ")+"Далее: "+s.next.label();
                v.setTextViewText(R.id.widget_details,detail);v.setTextColor(R.id.widget_details,secondary);
            }
        }
        v.setImageViewBitmap(R.id.widget_progress,bitmap);
        v.setOnClickPendingIntent(R.id.widget_root,PendingIntent.getActivity(c,4,new Intent(c,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        for(int id:ids)am.updateAppWidget(id,v);
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){safeUpdate(c,m,ids,style());}
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle options){safeUpdate(c,m,new int[]{id},style());}
}
