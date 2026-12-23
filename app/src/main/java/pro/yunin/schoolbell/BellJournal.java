package pro.yunin.schoolbell;
import android.content.*;
import org.json.*;
/** Local, bounded journal. Never uploads records. All callers run on the main looper. */
final class BellJournal {
    private static BellJournal instance;
    static synchronized BellJournal get(Context c){if(instance==null)instance=new BellJournal(c.getApplicationContext());return instance;}
    private final SharedPreferences prefs;
    private BellJournal(Context c){prefs=c.getSharedPreferences("bell_journal",Context.MODE_PRIVATE);}
    private JSONArray read(){return JournalData.parse(prefs.getString("entries","[]"));}
    static String key(String day,Schedule.Bell b){return day+"|"+b.id();}
    synchronized void record(String day,Schedule.Bell b,String result){
        String label="warning".equals(b.sound)?"Предварительный":"start".equals(b.sound)?"Начало урока":"Окончание урока";
        String desc=day+"  "+Schedule.hh(b.minute)+" · "+label+(b.number>0?" "+b.number:"");
        put(key(day,b),desc,result);
    }
    synchronized void update(String id,String result){
        String title=JournalData.title(read(),id);if(title!=null)put(id,title,result);
    }
    private void put(String id,String title,String result){
        try{prefs.edit().putString("entries",JournalData.put(read(),id,title,result).toString()).apply();}
        catch(JSONException ignored){}
    }
    synchronized String display(){return JournalData.display(read());}
    synchronized void clear(){prefs.edit().remove("entries").apply();}
}
