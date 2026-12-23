package pro.yunin.schoolbell;

/** All three facts refer to the current interval, never the remaining time. */
final class HomeDetails {
    final String duration,start,end;
    HomeDetails(Schedule.Slot slot){
        duration=slot==null?"—":slot.minutes()+" мин";
        start=slot==null?"—":Schedule.hh(slot.start);
        end=slot==null?"—":Schedule.hh(slot.end);
    }
}
