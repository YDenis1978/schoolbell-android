package pro.yunin.schoolbell;
import android.content.Context;
import android.graphics.*;
import android.view.View;

final class ProgressTrackView extends View {
    private final GlassProgress glass=new GlassProgress();
    private Schedule.Status status;
    ProgressTrackView(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    void update(Schedule.Status s){status=s;invalidate();}
    @Override protected void onDraw(Canvas c){super.onDraw(c);Repository r=Repository.get(getContext());glass.colors(r.lessonColor(),r.breakColor());float margin=getResources().getDisplayMetrics().density;glass.bar(c,new RectF(margin,margin,getWidth()-margin,getHeight()-margin),status);}
}
