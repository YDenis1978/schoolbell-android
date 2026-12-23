package pro.yunin.schoolbell;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;

/** Standard Android notifications only; no overlay over the keyguard. */
final class LockNotifications {
    static final String MONITOR="bell_monitor",LOCK="bell_lockscreen";
    static final int MONITOR_ID=42,LOCK_ID=43;
    static NotificationManager manager(Context c){return c.getSystemService(NotificationManager.class);}
    static void ensure(Context c){
        NotificationManager nm=manager(c);
        if(nm.getNotificationChannel(MONITOR)==null){
            NotificationChannel ch=new NotificationChannel(MONITOR,"Школьный звонок — мониторинг",NotificationManager.IMPORTANCE_LOW);
            ch.setSound(null,null);ch.enableVibration(false);nm.createNotificationChannel(ch);
        }
        // Separate, user-controllable channel for the explicitly requested lock-screen status.
        // Do not change any existing channel or overwrite the user's settings.
        if(nm.getNotificationChannel(LOCK)==null){
            NotificationChannel ch=new NotificationChannel(LOCK,"Школьный звонок — экран блокировки",NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("Статус занятия и прогресс, без звука");ch.setSound(null,null);ch.enableVibration(false);ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);nm.createNotificationChannel(ch);
        }
    }
    static boolean allowed(Context c){
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false;
        return manager(c).areNotificationsEnabled();
    }
    static int id(boolean lock){return lock?LOCK_ID:MONITOR_ID;}
    static String channel(boolean lock){return lock?LOCK:MONITOR;}
    static String diagnosis(Context c,boolean monitor,boolean running,boolean lock){
        NotificationManager nm=manager(c);
        if(!allowed(c))return "Уведомления отключены · разрешите их в Android.";
        if(!lock)return "Прогресс на экране блокировки выключен.";
        NotificationChannel ch=nm.getNotificationChannel(LOCK);
        if(ch!=null&&ch.getImportance()==NotificationManager.IMPORTANCE_NONE)return "Канал экрана блокировки отключён в Android.";
        if(!monitor)return "Фоновый режим выключен.";
        if(!running)return "Фоновая служба не запущена · включите фоновый режим повторно.";
        try{for(android.service.notification.StatusBarNotification n:nm.getActiveNotifications())if(n.getId()==LOCK_ID)return "Служба работает · уведомление отправлено Android.";}catch(Exception ignored){}
        return "Служба работает · ожидается уведомление.";
    }
}
