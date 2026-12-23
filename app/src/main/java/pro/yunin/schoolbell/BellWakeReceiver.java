package pro.yunin.schoolbell;
import android.content.*;
/** Wake an existing service only. An alarm can never start a new monitoring session. */
public final class BellWakeReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        if(i!=null&&BellService.WAKE.equals(i.getAction()))BellService.wakeExisting(c);
    }
}
