package pro.yunin.schoolbell;
import java.time.*;
import java.util.*;
public final class AlertPolicyTest {
    static int checks;
    static void ok(boolean b){checks++;if(!b)throw new AssertionError("Check "+checks);}
    public static void main(String[] args){
        ZoneId zone=ZoneId.of("Asia/Irkutsk");
        long now=ZonedDateTime.of(2026,12,22,10,5,0,456000000,zone).toInstant().toEpochMilli();
        Schedule.Status active=new Schedule.Status("lesson","lesson",new Schedule.Slot(1,600,640,"lesson"),null,2100,2400);
        ok(AlertPolicy.until(now,active,zone,AlertPolicy.THIRTY)==now+1800000);
        long end=AlertPolicy.until(now,active,zone,AlertPolicy.EVENT_END);
        ok(end==Instant.ofEpochMilli(now).atZone(zone).withHour(10).withMinute(40).withSecond(0).withNano(0).toInstant().toEpochMilli());
        ok(AlertPolicy.paused(end-1,end));ok(!AlertPolicy.paused(end,end));ok(!AlertPolicy.paused(end+1,end));
        ok(AlertPolicy.until(now,null,zone,AlertPolicy.EVENT_END)==0);
        ok(AlertPolicy.until(now,active,zone,AlertPolicy.TOMORROW)==LocalDate.of(2026,12,23).atStartOfDay(zone).toInstant().toEpochMilli());
        ok(AlertPolicy.until(now,active,zone,99)==0);
        ok(AlertPolicy.mode(-1)==AlertPolicy.SOUND);ok(AlertPolicy.mode(1)==AlertPolicy.VIBRATION);
        for(String kind:new String[]{"start","end","warning"}){
            Schedule.Bell b=new Schedule.Bell(600,1,kind.equals("warning")?"pre":"main",kind,"","");
            ok(AlertPolicy.skip(b,true,true,now,0,true,true,true)==null);
            ok(AlertPolicy.skip(b,false,true,now,0,true,true,true)!=null);
            ok(AlertPolicy.skip(b,true,false,now,0,true,true,true)!=null);
            ok(AlertPolicy.skip(b,true,true,now,now+1,true,true,true)!=null);
            ok(AlertPolicy.skip(b,true,true,now,now,true,true,true)==null);
            for(int flags=0;flags<8;flags++){
                boolean pre=(flags&1)!=0,start=(flags&2)!=0,finish=(flags&4)!=0;
                boolean enabled=kind.equals("warning")?pre:kind.equals("start")?start:finish;
                ok((AlertPolicy.skip(b,true,true,now,0,pre,start,finish)==null)==enabled);
            }
        }
        ok(!AlertPolicy.late(-1,36100,600,8));ok(!AlertPolicy.late(35999,36008,600,8));
        ok(AlertPolicy.late(35999,36009,600,8));ok(!AlertPolicy.late(36000,36009,600,8));ok(!AlertPolicy.late(36010,36009,600,8));
        System.out.println("AlertPolicyTest: "+checks+" checks passed");
    }
}
