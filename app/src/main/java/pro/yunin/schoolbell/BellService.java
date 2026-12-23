package pro.yunin.schoolbell;
import android.app.*;
import android.content.*;
import android.graphics.PixelFormat;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import java.util.*;

public final class BellService extends Service {
    static final String CHANNEL=LockNotifications.MONITOR, STOP="schoolbell.stop", WAKE="schoolbell.wake";
    static volatile boolean running,appVisible,pickerOpen;
    static final String SUSPENDED="monitor_suspended";
    private static BellService activeService;
    private static final int ALARM_REQUEST=3;
    private int foregroundId=0;
    final Handler handler=new Handler(Looper.getMainLooper());
    private Repository repo;
    private PowerManager.WakeLock lock;
    private WindowManager wm;
    private IndicatorView overlay;
    private String overlayKey="";
    private long planned=0,lastScan=-1,lastRevision=Long.MIN_VALUE;
    private String lastScanDay="";
    private boolean exactPlanned;
    private long lastWidget=0,lastNotification=0;
    private String notificationKey="";
    private final Runnable ticker=new Runnable(){public void run(){tick();if(running)handler.postDelayed(this,1000);}};
    @Override public void onCreate(){super.onCreate();repo=Repository.get(this);wm=(WindowManager)getSystemService(WINDOW_SERVICE);
      LockNotifications.ensure(this);
      cancelLegacyAlarm(this);
      PowerManager pm=getSystemService(PowerManager.class);lock=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"SchoolBell:lessons");lock.setReferenceCounted(false);
    }
    private boolean allowed(){return MonitoringPolicy.canStart(repo.prefs.getBoolean("monitor",false),repo.prefs.getBoolean(SUSPENDED,false));}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null&&STOP.equals(intent.getAction())){repo.prefs.edit().putBoolean("monitor",false).commit();shutdown();stopSelf();return START_NOT_STICKY;}
        // Old releases used a foreground-service PendingIntent; reject stale deliveries.
        if(intent==null||WAKE.equals(intent.getAction())||!allowed()){shutdown();stopSelf();return START_NOT_STICKY;}
        try{updateForeground(null,true);}catch(Exception ex){android.util.Log.e("SchoolBell","Foreground start failed",ex);shutdown();stopSelf();return START_NOT_STICKY;}
        activeService=this;running=true;repo.refresh(false);handler.removeCallbacks(ticker);handler.post(ticker);
        return START_NOT_STICKY;
    }
    static void wakeExisting(Context c){
        BellService service=activeService;
        if(service==null||!MonitoringPolicy.canWake(service.repo.prefs.getBoolean("monitor",false),service.repo.prefs.getBoolean(SUSPENDED,false),running)){
            cancelAlarms(c);return;
        }
        // Broadcast and service run in the same main looper. No startService call.
        service.handler.removeCallbacks(service.ticker);service.handler.post(service.ticker);
    }
    static void suspendTask(Context c){
        Repository r=Repository.get(c);
        r.prefs.edit().putBoolean(SUSPENDED,true).commit();
        cancelAlarms(c);
        BellService service=activeService;
        if(service!=null){service.shutdown();service.stopSelf();}
        else{
            c.stopService(new Intent(c,BellService.class));
            BellAudio.get(c).stop();BellVibration.stop(c);
            cancelNotifications(c);
        }
    }
    @Override public void onTaskRemoved(Intent rootIntent){
        // Keep the user's monitor switch, but stop the session until the next open.
        repo.prefs.edit().putBoolean(SUSPENDED,true).commit();shutdown();stopSelf();super.onTaskRemoved(rootIntent);
    }
    private static void cancelNotifications(Context c){
        NotificationManager nm=LockNotifications.manager(c);
        nm.cancel(LockNotifications.MONITOR_ID);nm.cancel(LockNotifications.LOCK_ID);
        nm.cancel(44); // remove any obsolete test notification from earlier versions
    }
    private Notification notification(Schedule.Status s,boolean lockProgress){
        Intent i=new Intent(this,MainActivity.class);PendingIntent open=PendingIntent.getActivity(this,1,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop=new Intent(this,BellService.class).setAction(STOP);PendingIntent pi=PendingIntent.getService(this,2,stop,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Action.Builder stopAction=new Notification.Action.Builder(null,"Остановить",pi);
        if(Build.VERSION.SDK_INT>=31)stopAction.setAuthenticationRequired(true);
        Notification.Builder b=new Notification.Builder(this,LockNotifications.channel(lockProgress)).setSmallIcon(R.drawable.ic_notification).setContentTitle("Школьный звонок").setContentText(s==null?"Ожидание расписания":s.label+(s.active()?" · "+s.timer()+" · "+Math.round(s.progress()*100)+"%":"")).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_PROGRESS).setVisibility(lockProgress?Notification.VISIBILITY_PUBLIC:Notification.VISIBILITY_PRIVATE).setShowWhen(false).addAction(stopAction.build());
        if(Build.VERSION.SDK_INT>=31)b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        int level=NotificationProgress.value(s);
        if(level>=0){
            b.setProgress(NotificationProgress.MAX,level,false);
            b.setColor(ProgressColors.value(s,s.progress(),repo.lessonColor(),repo.breakColor()));
            b.setWhen(System.currentTimeMillis()+s.remaining*1000).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true);
        }
        return b.build();
    }
    private void updateForeground(Schedule.Status s,boolean start){
        boolean lock=repo.prefs.getBoolean("lock_progress",true);
        int target=LockNotifications.id(lock);
        Notification n=notification(s,lock);
        if(start||foregroundId!=target){
            int old=foregroundId;
            startForeground(target,n);foregroundId=target;
            if(old!=0&&old!=target)LockNotifications.manager(this).cancel(old);
        }else LockNotifications.manager(this).notify(target,n);
    }
    private void tick(){
        if(!allowed()){shutdown();stopSelf();return;}
        repo.refresh(false);
        Schedule m=repo.schedule;long now=repo.now();Schedule.Status s=m==null?null:m.status(now);
        // Keep a deliberate wake lock only during instructional time, not overnight.
        boolean active=s!=null&&s.active();
        if(active&&!lock.isHeld())lock.acquire(16*60*60*1000L);else if(!active&&lock.isHeld())lock.release();
        if(m!=null){
            process(m,now);
            scheduleAlarm(m,now);
        }
        updateOverlay(s);
        long elapsed=SystemClock.elapsedRealtime();
        String nk=NotificationProgress.key(s,repo.prefs.getBoolean("lock_progress",true))+"|"+repo.lessonColor()+"|"+repo.breakColor();
        if(!nk.equals(notificationKey)||elapsed-lastNotification>=(active?5000:15000)){
            notificationKey=nk;lastNotification=elapsed;
            try{updateForeground(s,false);}catch(RuntimeException ex){android.util.Log.w("SchoolBell","Notification update failed",ex);}
        }
        if(elapsed-lastWidget>=15000){lastWidget=elapsed;BellWidget.updateAll(this);}
    }
    private void process(Schedule m,long now){
        java.time.ZonedDateTime clock=m.at(now);
        String date=clock.toLocalDate().toString();long sec=clock.toLocalTime().toSecondOfDay();
        List<Schedule.Bell> due=m.due(now,8);ArrayList<Schedule.Bell> late=new ArrayList<>();
        if(date.equals(lastScanDay)&&lastRevision==m.revision&&lastScan>=0&&sec>lastScan+8)
            for(Schedule.Bell b:m.days[m.dayIndex(now)].bells)if(AlertPolicy.late(lastScan,sec,b.minute,8))late.add(b);
        lastScan=sec;lastRevision=m.revision;lastScanDay=date;
        if(due.isEmpty()&&late.isEmpty())return;
        android.content.SharedPreferences pref=repo.prefs;
        Set<String> seen=new HashSet<>(pref.getString("played_day","").equals(date)?pref.getStringSet("played",Collections.emptySet()):Collections.emptySet());
        ArrayList<Schedule.Bell> observed=new ArrayList<>(),missed=new ArrayList<>();
        for(Schedule.Bell b:due)if(seen.add(b.id()))observed.add(b);
        for(Schedule.Bell b:late)if(seen.add(b.id()))missed.add(b);
        if(observed.isEmpty()&&missed.isEmpty())return;
        if(!pref.edit().putString("played_day",date).putStringSet("played",seen).commit())return;
        BellJournal j=BellJournal.get(this);
        for(Schedule.Bell b:missed)j.record(date,b,"Пропущен: служба опоздала");
        ArrayList<Schedule.Bell> vibration=new ArrayList<>();
        for(Schedule.Bell b:observed){
            String skip=AlertPolicy.skip(b,repo.fresh(),pref.getBoolean("sound",false),now,pref.getLong("pause_until",0),pref.getBoolean("pre",true),repo.startAlert(),repo.endAlert());
            if(skip!=null){j.record(date,b,skip);continue;}
            if(repo.alertMode()==AlertPolicy.VIBRATION){vibration.add(b);continue;}
            j.record(date,b,"Ожидание воспроизведения");
            BellAudio.get(this).enqueue(repo.playback(m,b.sound),BellJournal.key(date,b));
        }
        if(!vibration.isEmpty()){
            boolean main=false;for(Schedule.Bell b:vibration)if("main".equals(b.type))main=true;
            boolean requested=BellVibration.request(this,main);
            for(Schedule.Bell b:vibration)j.record(date,b,requested?"Вибрация запрошена":"Вибрация недоступна");
        }
    }
    private static PendingIntent alarmIntent(Context c,int flags){
        return PendingIntent.getBroadcast(c,ALARM_REQUEST,new Intent(c,BellWakeReceiver.class).setAction(WAKE),flags|PendingIntent.FLAG_IMMUTABLE);
    }
    private static void cancelLegacyAlarm(Context c){
        PendingIntent old=PendingIntent.getForegroundService(c,ALARM_REQUEST,new Intent(c,BellService.class).setAction(WAKE),PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);
        if(old!=null){c.getSystemService(AlarmManager.class).cancel(old);old.cancel();}
    }
    static void cancelAlarms(Context c){
        PendingIntent alarm=alarmIntent(c,PendingIntent.FLAG_NO_CREATE);
        if(alarm!=null){c.getSystemService(AlarmManager.class).cancel(alarm);alarm.cancel();}
        cancelLegacyAlarm(c);
    }
    private void scheduleAlarm(Schedule m,long now){
        long next=m.nextWake(now);AlarmManager am=getSystemService(AlarmManager.class);
        boolean exact=Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms();
        long target=next==0?0:System.currentTimeMillis()+next-now;
        if(Math.abs(target-planned)<3000&&exact==exactPlanned)return;
        PendingIntent alarm=alarmIntent(this,PendingIntent.FLAG_UPDATE_CURRENT);am.cancel(alarm);planned=target;exactPlanned=exact;
        if(target==0)return;
        try{if(exact)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,target,alarm);else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,target,alarm);}catch(SecurityException ex){planned=0;}
    }
    private void updateOverlay(Schedule.Status s){
        if(appVisible||pickerOpen||s==null||!s.active()||!repo.prefs.getBoolean("overlay",false)||!Settings.canDrawOverlays(this)||getSystemService(KeyguardManager.class).isKeyguardLocked()){removeOverlay();return;}
        int style=repo.indicatorStyle();boolean light=repo.isLight(),ring=style==IndicatorLayout.CLOCK;
        int scale=repo.prefs.getInt("scale",100),anchor=repo.prefs.getInt("anchor",1);
        String key=style+"|"+light+"|"+scale+"|"+anchor;
        if(!key.equals(overlayKey)){removeOverlay();overlayKey=key;}
        if(overlay==null){
            try{float d=getResources().getDisplayMetrics().density;int width=(int)((ring?164:235)*d*scale/100),height=(int)((ring?174:155)*d*scale/100);
                width=Math.min(width,getResources().getDisplayMetrics().widthPixels-24);height=Math.min(height,getResources().getDisplayMetrics().heightPixels-80);
                WindowManager.LayoutParams p=new WindowManager.LayoutParams(width,height,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
                p.gravity=(anchor<2?Gravity.TOP:Gravity.BOTTOM)|(anchor%2==0?Gravity.LEFT:Gravity.RIGHT);p.x=(int)(12*d);p.y=(int)(44*d);p.alpha=.79f;
                overlay=new IndicatorView(this);overlay.update(s,style,light);wm.addView(overlay,p);
            }catch(RuntimeException e){overlay=null;}
        }else overlay.update(s,style,light);
    }
    private void removeOverlay(){if(overlay!=null){try{wm.removeView(overlay);}catch(Exception ignored){}overlay=null;}}
    private void shutdown(){
        if(activeService==this)activeService=null;
        running=false;handler.removeCallbacks(ticker);cancelAlarms(this);
        planned=0;removeOverlay();
        if(lock!=null&&lock.isHeld())lock.release();
        BellAudio.get(this).stop();BellVibration.stop(this);
        stopForeground(STOP_FOREGROUND_REMOVE);cancelNotifications(this);foregroundId=0;
    }
    @Override public void onDestroy(){shutdown();super.onDestroy();}
    @Override public IBinder onBind(Intent intent){return null;}
}
