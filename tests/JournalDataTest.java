package pro.yunin.schoolbell;
import org.json.*;
public final class JournalDataTest {
    static int checks;
    static void ok(boolean b){checks++;if(!b)throw new AssertionError("Check "+checks);}
    public static void main(String[] args)throws Exception{
        JSONArray a=JournalData.parse("broken");ok(a.length()==0);
        ok(JournalData.display(a).contains("Пока нет записей"));
        for(int i=0;i<200;i++){
            a=JournalData.put(a,"id"+i,"Звонок "+i,"В очереди");
            ok(a.length()==Math.min(i+1,JournalData.LIMIT));
        }
        ok(JournalData.title(a,"id49")==null);ok(JournalData.title(a,"id50").equals("Звонок 50"));
        a=JournalData.put(a,"id150","Звонок 150","Воспроизведение завершено");
        ok(a.length()==150);ok(a.getJSONObject(0).getString("id").equals("id150"));
        int count=0;for(int i=0;i<a.length();i++)if(a.getJSONObject(i).getString("id").equals("id150"))count++;
        ok(count==1);ok(JournalData.display(a).startsWith("Звонок 150\nВоспроизведение завершено"));
        ok(JournalData.parse(a.toString()).length()==150);ok(JournalData.title(a,"unknown")==null);
        System.out.println("JournalDataTest: "+checks+" checks passed");
    }
}
