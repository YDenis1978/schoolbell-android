package pro.yunin.schoolbell;
import java.time.*;
/** Pure alert policy. A pause never changes the underlying enabled flag. */
final class AlertPolicy {
    static final int SOUND=0,VIBRATION=1;
    static final int THIRTY=0,EVENT_END=1,TOMORROW=2;
    static int mode(int raw){return raw==VIBRATION?VIBRATION:SOUND;}
    static boolean paused(long now,long until){return until>now;}
    static long until(long now,Schedule.Status status,ZoneId zone,int choice){
        if(choice==THIRTY)return now+1800000L;
        if(choice==EVENT_END)return status!=null&&status.active()?Math.floorDiv(now,1000L)*1000L+status.remaining*1000L:0;
        if(choice==TOMORROW)return Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        return 0;
    }
    static String skip(Schedule.Bell b,boolean fresh,boolean enabled,long now,long until,boolean pre,boolean start,boolean end){
        if(!fresh)return "Пропущен: устаревшее расписание";
        if(!enabled)return "Оповещения выключены";
        if(paused(now,until))return "Пауза оповещений";
        if(("warning".equals(b.sound)&&!pre)||("start".equals(b.sound)&&!start)||("end".equals(b.sound)&&!end))return "Этот тип звонка отключён";
        return null;
    }
    static boolean late(long lastSec,long currentSec,int minute,int grace){
        long t=minute*60L;
        return lastSec>=0&&lastSec<t&&currentSec-t>grace;
    }
}
