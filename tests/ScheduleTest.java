package pro.yunin.schoolbell;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.json.*;

public class ScheduleTest {
    static int checks=0;
    static void check(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
    static long at(Schedule s,String date,String clock){return LocalDateTime.parse(date+"T"+clock).atZone(s.zone).toInstant().toEpochMilli();}
    public static void main(String[] args)throws Exception{
        String raw=Files.readString(Path.of(args[0]));
        Schedule s=new Schedule(raw);
        check(s.days.length==7,"seven days");check(s.zone.getId().equals("Asia/Irkutsk"),"school timezone");
        check(s.days[0].lessons.isEmpty(),"Monday no lessons");
        int[] counts={0,12,12,14,12,0,0};
        for(int i=0;i<7;i++){check(s.days[i].lessons.size()==counts[i],"lesson count "+i);check(s.days[i].bells.size()==4*counts[i],"bell count "+i);}
        // The timetable omits only synthetic zero intervals, without changing the model.
        for(Schedule.Day day:s.days){
            List<Schedule.Slot> original=new ArrayList<>(day.slots);
            List<Schedule.Slot> expected=new ArrayList<>();
            for(Schedule.Slot slot:original)if(!"zero".equals(slot.kind))expected.add(slot);
            List<Schedule.Slot> visible=day.timetableSlots();
            check(visible.equals(expected),"timetable visible lesson/break order");
            check(day.slots.equals(original),"timetable must not mutate timing");
            check(visible.containsAll(day.lessons),"all lessons retained");
            check(visible.isEmpty()==day.lessons.isEmpty(),"empty days retained");
        }
        String tue="2026-12-22",th="2026-12-24";
        check(!s.status(at(s,tue,"07:44:59")).active(),"before opening");
        Schedule.Status zero=s.status(at(s,tue,"07:45:00"));check(zero.kind.equals("zero")&&zero.remaining==900&&zero.progress()==0,"zero lesson");
        check(s.status(at(s,tue,"07:55:00")).warn(),"zero warning");
        check(s.status(at(s,tue,"08:00:00")).remaining==2400,"40 min lesson");
        check(s.status(at(s,th,"08:00:00")).remaining==1800,"30 min lesson");
        check(s.status(at(s,tue,"08:40:00")).kind.equals("break"),"break start");
        check(!s.status(at(s,tue,"18:45:00")).active(),"end day");
        check(!s.status(at(s,"2026-12-20","08:00:00")).active(),"Sunday");
        List<Schedule.Bell> b=s.due(at(s,tue,"18:00:00"),8);
        check(b.size()==2&&b.get(0).type.equals("main")&&b.get(1).type.equals("pre"),"simultaneous main and pre");
        check(s.due(at(s,tue,"18:00:09"),8).isEmpty(),"no late playback");
        check(s.due(at(s,tue,"07:45:00"),8).isEmpty(),"no zero start bell");
        check(s.due(at(s,tue,"07:55:00"),8).get(0).sound.equals("warning"),"first warning");
        check(s.nextWake(at(s,"2026-12-20","18:00:00"))==at(s,tue,"07:45:00"),"next school day");
        check(s.nextWake(at(s,tue,"08:00:00"))==at(s,tue,"08:35:00"),"next warning");
        for(int i=0;i<7;i++){String date=LocalDate.of(2026,12,21).plusDays(i).toString();for(Schedule.Slot slot:s.days[i].slots){
            Schedule.Status st=s.status(at(s,date,Schedule.hh(slot.start)+":00"));check(st.slot==slot&&st.timer().equals(String.format(Locale.ROOT,"%02d:00",slot.minutes())),"slot begin "+date+" "+slot.label());
            check(s.status(at(s,date,Schedule.hh(slot.end)+":00")-1000).remaining==1,"slot end");}}
        try{new Schedule(raw.replace("https://bell10.yunin.pro/sounds/start.mp3","https://evil.invalid/sounds/start.mp3"));throw new AssertionError("foreign URLs accepted");}catch(JSONException expected){checks++;}
        try{new Schedule(raw.replace("\"version\": \"1.0\"","\"version\": \"9.0\""));throw new AssertionError("unsupported schema accepted");}catch(JSONException expected){checks++;}
        System.out.println("PASS: "+checks+" checks against actual mobile.php response");
    }
}
