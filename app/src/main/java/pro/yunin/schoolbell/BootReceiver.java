package pro.yunin.schoolbell;
import android.content.*;
public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        android.content.SharedPreferences p=Repository.get(c).prefs;
        // An update must not revive a session that was closed. Clear old alarm tokens.
        if(!BellService.running)BellService.cancelAlarms(c);
        if(i!=null&&MonitoringPolicy.canBoot(p.getBoolean("monitor",false),p.getBoolean(BellService.SUSPENDED,false),p.getBoolean("boot",false),Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()))){
            try{c.startForegroundService(new Intent(c,BellService.class));}catch(RuntimeException ex){android.util.Log.w("SchoolBell","Autostart blocked",ex);}
        }
    }
}
