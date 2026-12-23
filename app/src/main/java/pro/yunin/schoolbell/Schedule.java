package pro.yunin.schoolbell;

import org.json.*;
import java.time.*;
import java.util.*;

final class Schedule {
    static final String API = SchoolProfile.SITE+"api/mobile.php";
    static final String HOST = SchoolProfile.HOST;
    static final String[] KEYS = {"monday","tuesday","wednesday","thursday","friday","saturday","sunday"};
    static final String[] NAMES = {"Понедельник","Вторник","Среда","Четверг","Пятница","Суббота","Воскресенье"};
    final String school, modified;
    final ZoneId zone;
    final long serverMs, revision;
    final Day[] days = new Day[7];
    final Map<String,Sound> sounds = new LinkedHashMap<>();
    static final class Sound {
        final String key, url; final int size;
        Sound(String key,String url,int size){this.key=key;this.url=url;this.size=size;}
    }
    static final class Slot {
        final int number, start, end; final String kind;
        Slot(int number,int start,int end,String kind){this.number=number;this.start=start;this.end=end;this.kind=kind;}
        String label(){return kind.equals("lesson")?number+"-й урок":kind.equals("zero")?"0-й урок":"Перемена";}
        int minutes(){return end-start;}
    }
    static final class Bell {
        final int minute, number; final String type,sound,event,purpose;
        Bell(int minute,int number,String type,String sound,String event,String purpose){this.minute=minute;this.number=number;this.type=type;this.sound=sound;this.event=event;this.purpose=purpose;}
        String id(){return minute+"|"+type+"|"+sound+"|"+number+"|"+event;}
    }
    static final class Day {
        final ArrayList<Slot> slots=new ArrayList<>();
        final ArrayList<Slot> lessons=new ArrayList<>();
        final ArrayList<Bell> bells=new ArrayList<>();
        String name;
        /** The synthetic pre-school interval participates in timing, but not the timetable display. */
        List<Slot> timetableSlots(){
            List<Slot> visible=new ArrayList<>();
            for(Slot slot:slots)if(!"zero".equals(slot.kind))visible.add(slot);
            return visible;
        }
    }
    static final class Status {
        final String kind,label; final Slot slot,next; final long remaining,total;
        Status(String kind,String label,Slot slot,Slot next,long remaining,long total){this.kind=kind;this.label=label;this.slot=slot;this.next=next;this.remaining=remaining;this.total=total;}
        boolean active(){return slot!=null&&remaining>0;}
        boolean warn(){return active()&&remaining<=300;}
        float progress(){return active()?Math.max(0,Math.min(1,1f-(float)remaining/total)):0;}
        String timer(){return active()?String.format(Locale.ROOT,"%02d:%02d",remaining/60,remaining%60):"—:—";}
    }
    static int minute(String s) throws JSONException {
        if(!s.matches("[0-2][0-9]:[0-5][0-9]"))throw new JSONException("Invalid time");
        int h=Integer.parseInt(s.substring(0,2)); if(h>23)throw new JSONException("Invalid hour");
        return h*60+Integer.parseInt(s.substring(3));
    }
    static String hh(int m){return String.format(Locale.ROOT,"%02d:%02d",m/60,m%60);}
    static void req(boolean b,String msg)throws JSONException{if(!b)throw new JSONException(msg);}
    static String safeSound(String url)throws Exception{
        java.net.URI u=new java.net.URI(url);
        req("https".equals(u.getScheme())&&HOST.equalsIgnoreCase(u.getHost())&&u.getUserInfo()==null&&u.getQuery()==null&&u.getFragment()==null&&(u.getPort()==-1||u.getPort()==443)&&u.getPath().matches("/sounds/(start|end|warning)\\.mp3"),"Invalid sound URL");return url;
    }
    Schedule(String raw)throws Exception{
        JSONObject root=new JSONObject(raw); req(root.getJSONObject("api").getString("version").equals("1.0"),"Unsupported API");
        JSONObject sc=root.getJSONObject("school");school=sc.getString("name");zone=ZoneId.of(sc.getJSONObject("timezone").getString("name"));
        serverMs=Math.multiplyExact(root.getJSONObject("server_time").getLong("timestamp"),1000L);
        JSONObject lm=root.getJSONObject("schedule_last_modified");modified=lm.getString("formatted");revision=lm.getLong("timestamp");
        JSONObject files=root.getJSONObject("sounds").getJSONObject("files");
        String[] apiKeys={"main_start","main_end","pre"}, keys={"start","end","warning"};
        for(int i=0;i<keys.length;i++){JSONObject f=files.getJSONObject(apiKeys[i]);int n=f.getInt("size_bytes");req(n>0&&n<=5*1024*1024,"Invalid sound length");sounds.put(keys[i],new Sound(keys[i],safeSound(f.getString("url")),n));}
        JSONObject d=root.getJSONObject("days");
        for(int i=0;i<7;i++){
            JSONObject obj=d.getJSONObject(KEYS[i]);Day day=new Day();day.name=NAMES[i];days[i]=day;
            JSONArray lessons=obj.getJSONArray("lessons"), breaks=obj.getJSONArray("breaks"), bells=obj.getJSONArray("bells");
            req(lessons.length()<=100&&breaks.length()<=100&&bells.length()<=400,"Too many items");
            req(obj.getBoolean("is_school_day")== (lessons.length()>0)&&obj.getInt("lessons_count")==lessons.length(),"Invalid school day");
            for(int j=0;j<lessons.length();j++){JSONObject l=lessons.getJSONObject(j);Slot s=new Slot(l.getInt("number"),minute(l.getString("start")),minute(l.getString("end")),"lesson");req(s.number>0&&s.end>s.start&&s.minutes()==l.getInt("duration_min"),"Invalid lesson");day.lessons.add(s);day.slots.add(s);}
            for(int j=0;j<breaks.length();j++){JSONObject l=breaks.getJSONObject(j);Slot s=new Slot(l.getInt("number"),minute(l.getString("start")),minute(l.getString("end")),l.getBoolean("is_zero_break")?"zero":"break");req(s.end>=s.start&&s.minutes()==l.getInt("duration_min"),"Invalid break");if(s.end>s.start)day.slots.add(s);}
            day.slots.sort(Comparator.comparingInt(s->s.start));
            for(int j=1;j<day.slots.size();j++)req(day.slots.get(j-1).end<=day.slots.get(j).start,"Overlapping timetable");
            req(!day.lessons.isEmpty()||day.slots.isEmpty()&&bells.length()==0,"Empty day with events");
            for(int j=0;j<bells.length();j++){JSONObject b=bells.getJSONObject(j);Bell bell=new Bell(minute(b.getString("time")),b.getInt("lesson_number"),b.getString("type"),b.getString("sound"),b.getString("event"),b.getString("purpose"));Sound sound=sounds.get(bell.sound);
                req(sound!=null&&sound.url.equals(safeSound(b.getString("sound_url"))),"Unexpected sound");
                req((bell.type.equals("main")&&(bell.sound.equals("start")||bell.sound.equals("end")))||(bell.type.equals("pre")&&bell.sound.equals("warning")),"Invalid bell type");
                req(!day.slots.isEmpty()&&bell.minute>=day.slots.get(0).start&&bell.minute<=day.slots.get(day.slots.size()-1).end,"Bell outside school hours");
                day.bells.add(bell);}
            day.bells.sort(Comparator.comparingInt((Bell b)->b.minute).thenComparingInt(b->b.type.equals("main")?0:1));
        }
    }
    ZonedDateTime at(long millis){return Instant.ofEpochMilli(millis).atZone(zone);}
    int dayIndex(long millis){return at(millis).getDayOfWeek().getValue()-1;}
    Status status(long millis){
        ZonedDateTime now=at(millis);Day day=days[dayIndex(millis)];int sec=now.toLocalTime().toSecondOfDay();
        if(day.slots.isEmpty())return new Status("off","Занятий нет",null,null,0,0);
        for(int i=0;i<day.slots.size();i++){Slot s=day.slots.get(i);if(sec<s.start*60)return new Status("waiting","До начала занятий",null,s,0,0);
            if(sec<s.end*60)return new Status(s.kind,s.label(),s,i+1<day.slots.size()?day.slots.get(i+1):null,s.end*60L-sec,s.minutes()*60L);}
        return new Status("done","Уроки закончены",null,null,0,0);
    }
    List<Bell> due(long millis,int grace){
        ZonedDateTime now=at(millis);int sec=now.toLocalTime().toSecondOfDay();List<Bell> result=new ArrayList<>();
        for(Bell b:days[dayIndex(millis)].bells){int age=sec-b.minute*60;if(age>=0&&age<=grace)result.add(b);}return result;
    }
    long nextWake(long millis){
        ZonedDateTime now=at(millis);
        for(int delta=0;delta<8;delta++){LocalDate date=now.toLocalDate().plusDays(delta);Day day=days[date.getDayOfWeek().getValue()-1];
            TreeSet<Integer> times=new TreeSet<>();if(!day.slots.isEmpty())times.add(day.slots.get(0).start);for(Bell b:day.bells)times.add(b.minute);
            for(int t:times){long instant=date.atStartOfDay(zone).plusMinutes(t).toInstant().toEpochMilli();if(instant>millis+500)return instant;}}
        return 0;
    }
}
