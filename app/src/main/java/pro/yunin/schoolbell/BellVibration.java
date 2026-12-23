package pro.yunin.schoolbell;
import android.content.Context;
import android.os.*;
import android.media.AudioAttributes;
/** Normal notification vibration; does not request DND overrides. */
final class BellVibration {
    static boolean available(Context c){try{Vibrator v=c.getSystemService(Vibrator.class);return v!=null&&v.hasVibrator();}catch(RuntimeException e){return false;}}
    static boolean request(Context c,boolean main){
        try{Vibrator v=c.getSystemService(Vibrator.class);if(v==null||!v.hasVibrator())return false;
            VibrationEffect effect=main?VibrationEffect.createWaveform(new long[]{0,250,120,250},-1):VibrationEffect.createOneShot(220,VibrationEffect.DEFAULT_AMPLITUDE);
            v.vibrate(effect,new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build());return true;
        }catch(RuntimeException e){return false;}
    }
    static void stop(Context c){try{Vibrator v=c.getSystemService(Vibrator.class);if(v!=null)v.cancel();}catch(RuntimeException ignored){}}
}
