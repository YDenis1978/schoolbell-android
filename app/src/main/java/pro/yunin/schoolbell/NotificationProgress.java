package pro.yunin.schoolbell;

/** Progress values for a conventional Android notification, independent of OS skin. */
final class NotificationProgress {
    static final int MAX=1000;
    static int value(Schedule.Status s){return s==null||!s.active()?-1:Math.max(0,Math.min(MAX,Math.round(s.progress()*MAX)));}
    static String key(Schedule.Status s,boolean lock){
        return (s==null?"loading":s.kind+"|"+s.label+"|"+(s.slot==null?"":s.slot.start+"|"+s.slot.end))+"|"+lock;
    }
}
